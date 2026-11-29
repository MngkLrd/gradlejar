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
import dev.minemods.worldlogic.fauna.animation.FaunaAnimationBridge;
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
    public WildSpeciesEntity(EntityType<? extends WildSpeciesEntity> type, Level level, FaunaSpecies.Profile profile) {
        super(type, level);
        if (profile.response() == FaunaSpecies.Response.AVOID) {
            // Core EscapeGoal has priority 1 and owns fear, perception and threat memory.
            // Vanilla panic at lower priority covers direct injury/fire even outside Core ecology worlds.
            goalSelector.addGoal(2,new PanicGoal(this,1.35));
        } else {
            // Young defensive species cannot fight. Fall back to injury/fire panic below Core escape.
            goalSelector.addGoal(2,new PanicGoal(this,1.35) {
                @Override public boolean canUse(){return WildSpeciesEntity.this.isBaby() && super.canUse();}
                @Override public boolean canContinueToUse(){return WildSpeciesEntity.this.isBaby() && super.canContinueToUse();}
            });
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
        builder.define(SEX,(byte)0);
    }
    /** Presentation only; Core remains the only source of age and lifecycle progression. */
    @Override public boolean isBaby(){return entityData.get(STAGE)==0;}
    // Vanilla SCALE is the single size multiplier; never apply a second baby scale.
    @Override public float getAgeScale(){return 1.0f;}
    // Sex is a derived network presentation byte, never saved as another authority.
    public boolean isMale(){return entityData.get(SEX)==2;}
    public boolean hasAntlers(){return !isBaby()&&(profile()==FaunaSpecies.REINDEER||((profile()==FaunaSpecies.RED_DEER||profile()==FaunaSpecies.MOOSE||profile()==FaunaSpecies.SAIGA)&&isMale()));}
    public void applyCoreSex(WorldLogicFauna.Sex sex){
        if(level().isClientSide)throw new IllegalStateException("Server presentation only");
        entityData.set(SEX,(byte)(sex==WorldLogicFauna.Sex.MALE?2:1));
    }
    @Override public void tick(){
        super.tick();
        if(!level().isClientSide&&isAlive()&&(tickCount==1||entityData.get(SEX)==0||Math.floorMod(tickCount+getId(),200)==0))
            CoreFaunaBridge.syncSex(this);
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
        if(value==0||profile().attack()<=0){setTarget(null);getNavigation().stop();}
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
    @Override public void setTarget(LivingEntity target){
        if(target!=null&&(target==this||!target.isAlive()||target.level()!=level()||isBaby()||profile().attack()<=0))target=null;
        super.setTarget(target);
    }
    @Override public boolean doHurtTarget(Entity target){
        if(isBaby()||profile().attack()<=0||target==this||!target.isAlive()||target.level()!=level())return false;
        boolean accepted=super.doHurtTarget(target);
        if(accepted)FaunaAnimationBridge.acceptedHit(this);
        return accepted;
    }
    @Override protected boolean shouldDropLoot(){return !isBaby() && super.shouldDropLoot();}
    public static boolean canSpawn(EntityType<WildSpeciesEntity> type,LevelAccessor level,MobSpawnType reason,BlockPos pos,RandomSource random){
        if(reason!=MobSpawnType.NATURAL&&reason!=MobSpawnType.CHUNK_GENERATION)return true;
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        var preset=FaunaEcologyPresets.find(id).orElse(null);
        var biome=level.getBiome(pos).unwrapKey().map(k->k.location().toString()).orElse("");
        return preset!=null&&preset.biomes().contains(biome)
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
            case "brown_bear", "wolverine" -> SoundEvents.POLAR_BEAR_AMBIENT;
            case "badger" -> SoundEvents.FOX_AMBIENT;
            case "musk_ox" -> SoundEvents.COW_AMBIENT;
            // Interim non-cow placeholder; replace with the licensed Connochaetes call in the audio pass.
            case "wildebeest" -> SoundEvents.GOAT_AMBIENT;
            case "spotted_hyena" -> SoundEvents.WOLF_AMBIENT;
            case "moose", "european_bison", "reindeer" -> SoundEvents.COW_AMBIENT;
            case "saiga" -> SoundEvents.GOAT_AMBIENT;
            // Fox vocalizations are a closer temporary canid placeholder than wolf howling.
            case "african_wild_dog" -> SoundEvents.FOX_AMBIENT;
            case "wild_boar" -> SoundEvents.PIG_AMBIENT;
            case "lynx", "snow_leopard" -> SoundEvents.CAT_AMBIENT;
            default -> null;
        };
    }
    @Override protected SoundEvent getHurtSound(DamageSource source){
        return switch(profile().path()){
            case "brown_bear", "wolverine" -> SoundEvents.POLAR_BEAR_HURT;
            case "badger" -> SoundEvents.FOX_HURT;
            case "musk_ox" -> SoundEvents.COW_HURT;
            case "wildebeest" -> SoundEvents.GOAT_HURT;
            case "spotted_hyena" -> SoundEvents.WOLF_HURT;
            case "moose", "european_bison", "reindeer" -> SoundEvents.COW_HURT;
            case "saiga" -> SoundEvents.GOAT_HURT;
            case "african_wild_dog" -> SoundEvents.FOX_HURT;
            case "wild_boar" -> SoundEvents.PIG_HURT;
            case "lynx", "snow_leopard" -> SoundEvents.CAT_HURT;
            case "red_squirrel", "lemming" -> SoundEvents.RABBIT_HURT;
            default -> SoundEvents.GOAT_HURT;
        };
    }
    @Override protected SoundEvent getDeathSound(){
        return switch(profile().path()){
            case "brown_bear", "wolverine" -> SoundEvents.POLAR_BEAR_DEATH;
            case "badger" -> SoundEvents.FOX_DEATH;
            case "musk_ox" -> SoundEvents.COW_DEATH;
            case "wildebeest" -> SoundEvents.GOAT_DEATH;
            case "spotted_hyena" -> SoundEvents.WOLF_DEATH;
            case "moose", "european_bison", "reindeer" -> SoundEvents.COW_DEATH;
            case "saiga" -> SoundEvents.GOAT_DEATH;
            case "african_wild_dog" -> SoundEvents.FOX_DEATH;
            case "wild_boar" -> SoundEvents.PIG_DEATH;
            case "lynx", "snow_leopard" -> SoundEvents.CAT_DEATH;
            case "red_squirrel", "lemming" -> SoundEvents.RABBIT_DEATH;
            default -> SoundEvents.GOAT_DEATH;
        };
    }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
}
