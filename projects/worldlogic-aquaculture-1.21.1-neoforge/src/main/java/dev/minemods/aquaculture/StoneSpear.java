package dev.minemods.aquaculture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
public final class StoneSpear extends Item {
 StoneSpear(Properties p){super(p);}
 @Override public UseAnim getUseAnimation(ItemStack stack){return UseAnim.SPEAR;}
 @Override public int getUseDuration(ItemStack stack,LivingEntity entity){return 72000;}
 @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
  ItemStack stack=player.getItemInHand(hand);
  if(!SpearSkewer.contents(stack).isEmpty()){
   if(!player.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND).isEmpty())return InteractionResultHolder.fail(stack);
   if(SpearSkewer.heat(level,player)&&SpearSkewer.contents(stack).stream().anyMatch(f->WholeFishCooking.rawSpecies(f)!=null))return InteractionResultHolder.consume(stack);
   if(!level.isClientSide){ItemStack fish=SpearSkewer.unload(stack);if(!fish.isEmpty()){player.getInventory().add(fish);if(!fish.isEmpty())player.drop(fish,false);player.swing(hand==InteractionHand.OFF_HAND?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND,true);}}
   return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
  }
  if(stack.getDamageValue()>=stack.getMaxDamage())return InteractionResultHolder.fail(stack);
  player.startUsingItem(hand);return InteractionResultHolder.consume(stack);
 }
 @Override public void inventoryTick(ItemStack stack,Level level,net.minecraft.world.entity.Entity entity,int slot,boolean selected){
  if(!level.isClientSide&&entity instanceof Player player&&(player.getMainHandItem()==stack||player.getOffhandItem()==stack)&&!SpearSkewer.contents(stack).isEmpty()&&SpearSkewer.heat(level,player)){
   if(SpearSkewer.heatTick(stack,level.getGameTime()))player.displayClientMessage(net.minecraft.network.chat.Component.translatable("aquaculture.skewer.ready"),true);
  }
 }
 @Override public void releaseUsing(ItemStack stack,Level level,LivingEntity user,int timeLeft){
  if(!(user instanceof Player player)||getUseDuration(stack,user)-timeLeft<8||level.isClientSide||!SpearSkewer.contents(stack).isEmpty())return;
  var projectile=Aquaculture.SPEAR_PROJECTILE.get().create(level);if(projectile==null)return;
  projectile.setOwner(player);projectile.setPos(player.getX(),player.getEyeY()-.15,player.getZ());
  ItemStack carried=stack.copyWithCount(1);boolean recover=!player.getAbilities().instabuild;
  if(recover){carried.setDamageValue(carried.getDamageValue()+1);if(carried.getDamageValue()>=carried.getMaxDamage())recover=false;}
  projectile.setItem(carried);projectile.setRecoverable(recover);
  projectile.shootFromRotation(player,player.getXRot(),player.getYRot(),0,1.8f,1.0f);
  if(!level.addFreshEntity(projectile))return;
  if(!player.getAbilities().instabuild)stack.shrink(1);player.getCooldowns().addCooldown(this,12);
 }
}
