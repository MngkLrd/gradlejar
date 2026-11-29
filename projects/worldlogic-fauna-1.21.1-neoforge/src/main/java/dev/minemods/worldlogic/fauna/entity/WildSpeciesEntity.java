package dev.minemods.worldlogic.fauna.entity;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.nbt.CompoundTag;
import dev.minemods.worldlogic.api.WorldLogicFauna;
import dev.minemods.worldlogic.fauna.api.FaunaEcologyPresets;
import dev.minemods.worldlogic.fauna.integration.CoreFaunaBridge;
import net.minecraft.server.level.ServerLevel;
import dev.minemods.worldlogic.fauna.FaunaMod;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;

/** Only intrinsic movement and defensive behavior; Core will own ecology and lifecycle. */
public final class WildSpeciesEntity extends PathfinderMob {
    private static final EntityDataAccessor<Byte> STAGE=SynchedEntityData.defineId(WildSpeciesEntity.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> SEX=SynchedEntityData.defineId(WildSpeciesEntity.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> POSE=SynchedEntityData.defineId(WildSpeciesEntity.class,EntityDataSerializers.BYTE);
    public WildSpeciesEntity(EntityType<? extends WildSpeciesEntity> type, Level level, FaunaSpecies.Profile profile) {
        super(type, level);
        if (profile.response() == FaunaSpecies.Response.AVOID) {
            // Core EscapeGoal has priority 1 and owns fear, perception and threat memory.
            // Vanilla panic at lower priority covers direct injury/fire even outside Core ecology worlds.
            goalSelector.addGoal(2,new PanicGoal(this,1.35));
        } else {
            goalSelector.addGoal(2,new MeleeAttackGoal(this,1.15,false) {
                @Override public boolean canUse(){return !WildSpeciesEntity.this.isBaby() && super.canUse();}
                @Override public boolean canContinueToUse(){return !WildSpeciesEntity.this.isBaby() && super.canContinueToUse();}
            });
            targetSelector.addGoal(1,new HurtByTargetGoal(this) {
                @Override public boolean canUse(){return !WildSpeciesEntity.this.isBaby() && super.canUse();}
            });
        }
    }
    public FaunaSpecies.Profile profile() {
        return FaunaSpecies.find(BuiltInRegistries.ENTITY_TYPE.getKey(getType()).toString()).orElseThrow();
    }
    public static AttributeSupplier.Builder attributes(FaunaSpecies.Profile profile) {
        return PathfinderMob.createMobAttributes()
            .add(Attributes.MAX_HEALTH,profile.health())
            .add(Attributes.MOVEMENT_SPEED,profile.speed())
            .add(Attributes.ATTACK_DAMAGE,profile.attack())
            .add(Attributes.FOLLOW_RANGE,profile.followRange())
            .add(Attributes.SCALE,1.0);
    }
    public boolean acceptsFood(ItemStack stack) {
        return profile().food().contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);builder.define(STAGE,(byte)1);
        builder.define(SEX,(byte)0);builder.define(POSE,(byte)0);
    }
    /** Presentation only; Core remains the only source of age and lifecycle progression. */
    @Override public boolean isBaby(){return entityData.get(STAGE)==0;}
    // Vanilla SCALE is the single size multiplier; never apply a second baby scale.
    @Override public float getAgeScale(){return 1.0f;}
    // Sex and pose are derived network presentation bytes, never saved as another authority.
    public boolean isMale(){return entityData.get(SEX)==2;}
    public boolean hasAntlers(){return profile()==FaunaSpecies.RED_DEER&&!isBaby()&&isMale();}
    public boolean restingPose(){return entityData.get(POSE)==1;}
    public boolean foragingPose(){return entityData.get(POSE)==2;}
    public boolean rivalPose(){return entityData.get(POSE)==3;}
    public boolean guardPose(){return entityData.get(POSE)==4;}
    public void applyCoreSex(WorldLogicFauna.Sex sex){
        if(level().isClientSide)throw new IllegalStateException("Server presentation only");
        entityData.set(SEX,(byte)(sex==WorldLogicFauna.Sex.MALE?2:1));
    }
    public void applyCoreMode(WorldLogicFauna.Mode mode){
        if(level().isClientSide)throw new IllegalStateException("Server presentation only");
        boolean stationary=onGround()&&getNavigation().isDone()&&getTarget()==null&&!isInWater()&&!isOnFire();
        byte pose=stationary?(byte)(mode==WorldLogicFauna.Mode.REST?1:mode==WorldLogicFauna.Mode.FORAGE?2:mode==WorldLogicFauna.Mode.RIVAL?3:mode==WorldLogicFauna.Mode.GUARD?4:0):0;
        entityData.set(POSE,pose);
    }
    @Override public void tick(){
        super.tick();
        if(!level().isClientSide&&isAlive()){
            // Spread snapshot queries over entity IDs; sex is immutable after initial Core migration.
            if(tickCount==1||Math.floorMod(tickCount+getId(),10)==0)
                CoreFaunaBridge.syncPresentation(this,entityData.get(SEX)==0||Math.floorMod(tickCount+getId(),200)==0);
        }
    }
    public boolean isOld(){return entityData.get(STAGE)==2;}
    public WildSpeciesEntity createOffspring(ServerLevel level){
        return FaunaMod.types().get(profile()).get().create(level);
    }
    public void applyCoreStage(WorldLogicFauna.LifeStage stage){
        if(level().isClientSide)throw new IllegalStateException("Server lifecycle only");
        byte value=switch(stage){case JUVENILE->0;case ADULT->1;case OLD->2;};
        applyPresentation(value);
    }
    private void applyPresentation(byte value){
        entityData.set(STAGE,value);
        getAttribute(Attributes.SCALE).setBaseValue(value==0?.55:1);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(profile().speed()*(value==2?.72:value==0?.85:1));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(value==0?0:profile().attack()*(value==2?.80:1));
        if(value==0){setTarget(null);getNavigation().stop();}
        refreshDimensions();
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);tag.putByte("FaunaPresentationStage",entityData.get(STAGE));
    }
    @Override public void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);
        if(tag.contains("FaunaPresentationStage")){
            byte value=tag.getByte("FaunaPresentationStage");
            if(value>=0&&value<=2)applyPresentation(value);
        }
    }
    @Override public void setTarget(LivingEntity target){super.setTarget(isBaby()?null:target);}
    @Override public boolean doHurtTarget(Entity target){return !isBaby()&&super.doHurtTarget(target);}
    @Override protected boolean shouldDropLoot(){return !isBaby() && super.shouldDropLoot();}
    public static boolean canSpawn(EntityType<WildSpeciesEntity> type,LevelAccessor level,MobSpawnType reason,BlockPos pos,RandomSource random){
        if(reason!=MobSpawnType.NATURAL&&reason!=MobSpawnType.CHUNK_GENERATION)return true;
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        var preset=FaunaEcologyPresets.find(id).orElse(null);
        var biome=level.getBiome(pos).unwrapKey().map(k->k.location().toString()).orElse("");
        return preset!=null&&biome.startsWith("worldlogic:")&&preset.biomes().contains(biome)
            &&level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)
            &&level.getFluidState(pos).isEmpty()&&level.getRawBrightness(pos,0)>8;
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(5,new RandomStrollGoal(this,0.8));
        goalSelector.addGoal(6,new LookAtPlayerGoal(this,Player.class,6f));
        goalSelector.addGoal(7,new RandomLookAroundGoal(this));
    }
    @Override protected SoundEvent getAmbientSound(){
        return switch(profile().path()){
            case "brown_bear" -> SoundEvents.POLAR_BEAR_AMBIENT;
            case "wild_boar" -> SoundEvents.PIG_AMBIENT;
            case "lynx" -> SoundEvents.CAT_AMBIENT;
            default -> null;
        };
    }
    @Override protected SoundEvent getHurtSound(DamageSource source){
        return switch(profile().path()){
            case "brown_bear" -> SoundEvents.POLAR_BEAR_HURT;
            case "wild_boar" -> SoundEvents.PIG_HURT;
            case "lynx" -> SoundEvents.CAT_HURT;
            case "red_squirrel" -> SoundEvents.RABBIT_HURT;
            default -> SoundEvents.GOAT_HURT;
        };
    }
    @Override protected SoundEvent getDeathSound(){
        return switch(profile().path()){
            case "brown_bear" -> SoundEvents.POLAR_BEAR_DEATH;
            case "wild_boar" -> SoundEvents.PIG_DEATH;
            case "lynx" -> SoundEvents.CAT_DEATH;
            case "red_squirrel" -> SoundEvents.RABBIT_DEATH;
            default -> SoundEvents.GOAT_DEATH;
        };
    }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
}
