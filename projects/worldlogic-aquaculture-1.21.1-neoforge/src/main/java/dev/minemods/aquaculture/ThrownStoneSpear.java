package dev.minemods.aquaculture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public final class ThrownStoneSpear extends ThrowableItemProjectile {
 private static final EntityDataAccessor<Boolean> LODGED=SynchedEntityData.defineId(ThrownStoneSpear.class,EntityDataSerializers.BOOLEAN);
 private boolean recoverable;
 private BlockPos anchor;
 private Vec3 stuckPosition;
 private float stuckYaw,stuckPitch;
 public ThrownStoneSpear(EntityType<? extends ThrownStoneSpear> type,Level level){super(type,level);}
 @Override protected Item getDefaultItem(){return Aquaculture.STONE_SPEAR.get();}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(LODGED,false);}
 public boolean lodged(){return entityData.get(LODGED);}
 public void setRecoverable(boolean value){recoverable=value;}
 @Override protected void onHitEntity(EntityHitResult hit){
  if(!level().isClientSide&&hit.getEntity() instanceof net.minecraft.world.entity.LivingEntity f&&f.isAlive()&&f!=getOwner())f.hurt(damageSources().thrown(this,getOwner()),7.0f);
 }
 @Override protected void onHit(HitResult hit){
  if(lodged()||isRemoved())return;
  super.onHit(hit);
  if(level().isClientSide)return;
  if(hit instanceof BlockHitResult block){
   Vec3 v=getDeltaMovement();if(v.lengthSqr()<1e-8)v=new Vec3(0,-1,0);
   Vec3 dir=v.normalize();setYRot((float)Math.toDegrees(Math.atan2(dir.x,dir.z)));setXRot((float)Math.toDegrees(Math.atan2(dir.y,dir.horizontalDistance())));yRotO=getYRot();xRotO=getXRot();
   anchor=block.getBlockPos().immutable();Vec3 pos=block.getLocation().subtract(dir.scale(1.37));stuckPosition=pos;stuckYaw=getYRot();stuckPitch=getXRot();
   setPos(pos.x,pos.y,pos.z);setDeltaMovement(Vec3.ZERO);entityData.set(LODGED,true);setNoGravity(true);
  }else if(hit.getType()==HitResult.Type.ENTITY)finish();
 }
 private void finish(){if(isRemoved())return;if(recoverable){recoverable=false;spawnAtLocation(getItem().copy());}discard();}
 @Override public boolean isPickable(){return lodged();}
 @Override public float getPickRadius(){return lodged()?.45f:super.getPickRadius();}
 @Override public InteractionResult interact(Player player,InteractionHand hand){
  if(!lodged()||isRemoved())return InteractionResult.PASS;
  if(!level().isClientSide){
   if(recoverable){ItemStack item=getItem().copy();if(!player.getInventory().add(item))return InteractionResult.FAIL;recoverable=false;}
   discard();player.swing(hand,true);
  }
  return InteractionResult.sidedSuccess(level().isClientSide);
 }
 @Override public void tick(){
  if(lodged()){
   super.baseTick();setDeltaMovement(Vec3.ZERO);
   if(!level().isClientSide&&anchor!=null&&level().hasChunkAt(anchor)&&level().getBlockState(anchor).getCollisionShape(level(),anchor).isEmpty())finish();
   return;
  }
  super.tick();
  if(!level().isClientSide&&lodged()&&stuckPosition!=null){setPos(stuckPosition.x,stuckPosition.y,stuckPosition.z);setDeltaMovement(Vec3.ZERO);setYRot(stuckYaw);setXRot(stuckPitch);}
  if(!level().isClientSide&&!isRemoved()&&!lodged()&&tickCount>200)finish();
 }
 @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);tag.putBoolean("Recoverable",recoverable);tag.putBoolean("Lodged",lodged());tag.putInt("ImpactRevision",1);if(anchor!=null)tag.putLong("Anchor",anchor.asLong());}
 @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);recoverable=tag.getBoolean("Recoverable");entityData.set(LODGED,tag.getBoolean("Lodged"));if(tag.contains("Anchor"))anchor=BlockPos.of(tag.getLong("Anchor"));if(lodged()){setNoGravity(true);setDeltaMovement(Vec3.ZERO);
  if(tag.getInt("ImpactRevision")==0){double a=Math.toRadians(getYRot()),b=Math.toRadians(getXRot());Vec3 dir=new Vec3(Math.sin(a)*Math.cos(b),Math.sin(b),Math.cos(a)*Math.cos(b));Vec3 center=position().subtract(dir.scale(1.15));setPos(center.x,center.y,center.z);}
  stuckPosition=position();stuckYaw=getYRot();stuckPitch=getXRot();}}
}
