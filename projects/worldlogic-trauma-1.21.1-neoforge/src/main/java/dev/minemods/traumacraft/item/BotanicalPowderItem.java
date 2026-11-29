package dev.minemods.traumacraft.item;

import dev.minemods.traumacraft.content.HerbSpecies;
import dev.minemods.traumacraft.registry.ModItems;
import dev.minemods.traumacraft.health.BodyStates;
import dev.minemods.traumacraft.health.PhysicalFunction;
import dev.minemods.traumacraft.integration.WorldLogicBridge;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.List;

/** Typed botanical material is deliberately separate from legacy generic crushed herbs. */
public final class BotanicalPowderItem extends Item {
    public BotanicalPowderItem(Properties p){super(p);}
    public static final net.minecraft.tags.TagKey<Item> MEDICAL_RESIN=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("traumacraft","medical_resin"));
    public static ItemStack prepare(ItemStack powder,ItemStack dressing){
        if(!powder.is(ModItems.BOTANICAL_POWDER.get()))return ItemStack.EMPTY;
        var species=HerbSpecies.read(powder);
        boolean topical=switch(species){case CHAMOMILE,YARROW,PLANTAIN,CALENDULA -> true;default -> false;};
        boolean oral=switch(species){case WATER_MINT,MARSHMALLOW,WILLOW_BARK -> true;default -> false;};
        if(species==HerbSpecies.CALENDULA&&HerbSpecies.dry(powder)!=HerbSpecies.DRY_SECONDS)return ItemStack.EMPTY;
        if(species==HerbSpecies.CALENDULA&&dressing.is(MEDICAL_RESIN))return new ItemStack(ModItems.ANTISEPTIC.get());
        if(oral)return dev.minemods.traumacraft.content.FieldPreparation.pack(powder,dressing);
        if(!(topical&&dressing.is(ModItems.RAG_DRESSING.get())))return ItemStack.EMPTY;
        var out=new ItemStack(ModItems.HERBAL_POULTICE.get());
        HerbSpecies.write(out,species,HerbSpecies.dry(powder));return out;
    }
    public static boolean mix(Player player){
        if(player.isSpectator()||(player instanceof ServerPlayer sp&&dev.minemods.traumacraft.content.FieldPreparation.active(sp)))return false;
        if(player instanceof ServerPlayer p&&WorldLogicBridge.functionsEnabled(p)&&
                (!PhysicalFunction.canUse(BodyStates.get(p),WorldLogicBridge.armForHand(p,InteractionHand.MAIN_HAND),false)||
                 !PhysicalFunction.canUse(BodyStates.get(p),WorldLogicBridge.armForHand(p,InteractionHand.OFF_HAND),false)))return false;
        var powder=player.getMainHandItem();var dressing=player.getOffhandItem();var out=prepare(powder,dressing);
        if(out.isEmpty())return false;
        if(!player.getAbilities().instabuild){powder.shrink(1);dressing.shrink(1);}
        if(!player.getInventory().add(out))player.drop(out,false);
        player.getInventory().setChanged();return true;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(hand!=InteractionHand.MAIN_HAND||player.isSpectator()||prepare(stack,player.getOffhandItem()).isEmpty())return InteractionResultHolder.pass(stack);
        if(!level.isClientSide()&&!mix(player))return InteractionResultHolder.fail(stack);
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide());
    }
    @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> lines,TooltipFlag flag){
        super.appendHoverText(s,c,lines,flag);HerbSpecies.tooltip(s,lines);
        lines.add(Component.translatable("tooltip.traumacraft.mix."+HerbSpecies.read(s).id()));
    }
}
