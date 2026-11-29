package dev.minemods.worldlogic.fauna.entity;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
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
public final class WildSpeciesEntity extends Animal {
    public WildSpeciesEntity(EntityType<? extends WildSpeciesEntity> type, Level level, FaunaSpecies.Profile profile) {
        super(type, level);
        if (profile.response() == FaunaSpecies.Response.AVOID) {
            goalSelector.addGoal(1,new PanicGoal(this,1.35));
            goalSelector.addGoal(2,new AvoidEntityGoal<>(this,Player.class,8f,1.0,1.35,other -> !other.isShiftKeyDown()));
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
        return Animal.createMobAttributes()
            .add(Attributes.MAX_HEALTH,profile.health())
            .add(Attributes.MOVEMENT_SPEED,profile.speed())
            .add(Attributes.ATTACK_DAMAGE,profile.attack())
            .add(Attributes.FOLLOW_RANGE,profile.followRange());
    }
    public boolean acceptsFood(ItemStack stack) {
        return profile().food().contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
    // Feeding and spontaneous reproduction belong to Core, not vanilla love-mode.
    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public boolean canFallInLove() { return false; }
    // Factory only: never spawns the result, writes pregnancy or starts a breeding goal.
    @Override public WildSpeciesEntity getBreedOffspring(ServerLevel level, AgeableMob partner) {
        if (partner == null || partner.getType() != getType()) return null;
        return FaunaMod.types().get(profile()).get().create(level);
    }
    @Override public float getAgeScale(){return isBaby() ? .55f : 1f;}
    @Override protected boolean shouldDropLoot(){return !isBaby() && super.shouldDropLoot();}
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
