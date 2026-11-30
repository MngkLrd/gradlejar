package dev.minemods.sleepdebt.item;

import dev.minemods.sleepdebt.integration.PatchouliCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.util.List;

/** Physical field guide; Patchouli remains an optional runtime integration. */
public final class FieldGuideItem extends Item {
 public FieldGuideItem(Properties properties){super(properties);}
 @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
  ItemStack stack=player.getItemInHand(hand);
  if(!level.isClientSide&&player instanceof ServerPlayer server){
   if(!ModList.get().isLoaded("patchouli")){
    server.displayClientMessage(Component.translatable("message.sleepdebt.patchouli_missing"),true);
   }else if(!PatchouliCompat.openBook(server)){
    server.displayClientMessage(Component.translatable("message.sleepdebt.patchouli_failed"),true);
   }
  }
  return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
 }
 @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> tooltip,TooltipFlag flag){
  tooltip.add(Component.translatable("item.sleepdebt.field_guide.tooltip").withStyle(ChatFormatting.GRAY));
  super.appendHoverText(stack,context,tooltip,flag);
 }
}
