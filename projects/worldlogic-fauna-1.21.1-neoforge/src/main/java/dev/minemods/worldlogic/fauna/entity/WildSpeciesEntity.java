package dev.minemods.worldlogic.fauna.entity;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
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
    public WildSpeciesEntity(EntityType<? extends WildSpeciesEntity> type, Level level, FaunaSpecies.Profile profile) {
        super(type, level);
        if (profile.response() == FaunaSpecies.Response.AVOID) {
            goalSelector.addGoal(1,new PanicGoal(this,1.35));
            goalSelector.addGoal(2,new AvoidEntityGoal<>(this,Player.class,8f,1.0,1.35));
        } else {
            goalSelector.addGoal(2,new MeleeAttackGoal(this,1.15,false));
            targetSelector.addGoal(1,new HurtByTargetGoal(this));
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
            .add(Attributes.FOLLOW_RANGE,profile.followRange());
    }
    public boolean acceptsFood(ItemStack stack) {
        return profile().food().contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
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
