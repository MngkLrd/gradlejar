package dev.minemods.aquaculture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class StoneSpear extends Item {
 StoneSpear(Properties p){super(p);}
 @Override public UseAnim getUseAnimation(ItemStack stack){return SpearSkewer.contents(stack).isEmpty()?UseAnim.SPEAR:UseAnim.NONE;}
 @Override public int getUseDuration(ItemStack stack,LivingEntity entity){return 72000;}
 static boolean hasRaw(ItemStack stack){return SpearSkewer.contents(stack).stream().anyMatch(f->WholeFishCooking.rawSpecies(f)!=null);}
 @Override public InteractionResult useOn(UseOnContext context){
  Player p=context.getPlayer();if(p==null||SpearSkewer.contents(context.getItemInHand()).isEmpty())return InteractionResult.PASS;
  // Clicking a campfire or fire is the same action as holding use in the air.
  if(hasRaw(context.getItemInHand())&&SpearSkewer.heat(context.getLevel(),p))return use(context.getLevel(),p,context.getHand()).getResult();
  return InteractionResult.PASS;
 }
 @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
  ItemStack stack=player.getItemInHand(hand);
  if(!SpearSkewer.contents(stack).isEmpty()){
   if(!player.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND).isEmpty())return InteractionResultHolder.fail(stack);
   if(hasRaw(stack)&&!player.isShiftKeyDown()){
    if(!SpearSkewer.heat(level,player)){if(!level.isClientSide)player.displayClientMessage(Component.translatable("aquaculture.skewer.aim"),true);return InteractionResultHolder.fail(stack);}
    if(!level.isClientSide){SpearSkewer.reset(stack);AquaSpearMotion.play(player,AquaSpearMotion.Action.ROAST,hand);}
    player.startUsingItem(hand);return InteractionResultHolder.consume(stack);
   }
   if(!level.isClientSide){
    ItemStack fish=SpearSkewer.unload(stack);
    if(!fish.isEmpty()){
     InteractionHand receiving=hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
     if(player.getItemInHand(receiving).isEmpty())player.setItemInHand(receiving,fish);
     else {player.getInventory().add(fish);if(!fish.isEmpty())player.drop(fish,false);}
     AquaSpearMotion.play(player,AquaSpearMotion.Action.UNLOAD,hand);player.swing(receiving,true);
    }
   }
   return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
  }
  if(stack.getDamageValue()>=stack.getMaxDamage())return InteractionResultHolder.fail(stack);
  player.startUsingItem(hand);return InteractionResultHolder.consume(stack);
 }
 @Override public void onUseTick(Level level,LivingEntity entity,ItemStack stack,int remaining){
  if(level.isClientSide||!(entity instanceof Player player)||!hasRaw(stack))return;
  if(!SpearSkewer.heat(level,player)){
   SpearSkewer.reset(stack);AquaSpearMotion.stopRoast(player);
   if(player.tickCount%20==0)player.displayClientMessage(Component.translatable("aquaculture.skewer.aim"),true);
   return;
  }
  AquaSpearMotion.ensureRoast(player,player.getUsedItemHand());
  if(SpearSkewer.heatTick(stack,level.getGameTime())){
   player.displayClientMessage(Component.translatable("aquaculture.skewer.ready"),true);
   level.playSound(null,player.blockPosition(),net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,net.minecraft.sounds.SoundSource.PLAYERS,.45f,1.3f);
  }else if(player.tickCount%10==0)player.displayClientMessage(Component.translatable("aquaculture.skewer.progress",SpearSkewer.progress(stack)/20,15),true);
 }
 @Override public void releaseUsing(ItemStack stack,Level level,LivingEntity user,int timeLeft){
  if(!(user instanceof Player player)||level.isClientSide)return;
  if(!SpearSkewer.contents(stack).isEmpty()){SpearSkewer.reset(stack);AquaSpearMotion.stopRoast(player);return;}
  if(getUseDuration(stack,user)-timeLeft<8)return;
  var projectile=Aquaculture.SPEAR_PROJECTILE.get().create(level);if(projectile==null)return;
  projectile.setOwner(player);projectile.setPos(player.getX(),player.getEyeY()-.15,player.getZ());
  ItemStack carried=stack.copyWithCount(1);boolean recover=!player.getAbilities().instabuild;
  if(recover){carried.setDamageValue(carried.getDamageValue()+1);if(carried.getDamageValue()>=carried.getMaxDamage())recover=false;}
  projectile.setItem(carried);projectile.setRecoverable(recover);
  projectile.shootFromRotation(player,player.getXRot(),player.getYRot(),0,1.8f,1.0f);
  if(!level.addFreshEntity(projectile))return;
  AquaSpearMotion.play(player,AquaSpearMotion.Action.THROW,player.getUsedItemHand());
  if(!player.getAbilities().instabuild)stack.shrink(1);player.getCooldowns().addCooldown(this,12);
 }
}
