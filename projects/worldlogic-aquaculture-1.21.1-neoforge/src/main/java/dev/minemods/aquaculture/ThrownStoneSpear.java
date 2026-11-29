package dev.minemods.aquaculture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
public final class ThrownStoneSpear extends ThrowableItemProjectile {
 private boolean recoverable;
 public ThrownStoneSpear(EntityType<? extends ThrownStoneSpear> type,Level level){super(type,level);}
 @Override protected Item getDefaultItem(){return Aquaculture.STONE_SPEAR.get();}
 public void setRecoverable(boolean value){recoverable=value;}
 @Override protected void onHitEntity(EntityHitResult hit){
  if(!level().isClientSide&&hit.getEntity() instanceof Fish f&&f.isAlive())f.hurt(damageSources().thrown(this,getOwner()),7.0f);
 }
 @Override protected void onHit(HitResult hit){super.onHit(hit);if(!level().isClientSide)finish();}
 private void finish(){if(isRemoved())return;if(recoverable){recoverable=false;spawnAtLocation(getItem().copy());}discard();}
 @Override public void tick(){super.tick();if(!level().isClientSide&&!isRemoved()&&tickCount>200)finish();}
 @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);tag.putBoolean("Recoverable",recoverable);}
 @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);recoverable=tag.getBoolean("Recoverable");}
}
