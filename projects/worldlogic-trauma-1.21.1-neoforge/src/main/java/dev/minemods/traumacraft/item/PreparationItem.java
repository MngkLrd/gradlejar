package dev.minemods.traumacraft.item;
import dev.minemods.traumacraft.content.HerbSpecies;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import java.util.List;
public final class PreparationItem extends Item {
    public PreparationItem(Properties p){super(p);}
    @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> lines,TooltipFlag f){
        super.appendHoverText(s,c,lines,f);HerbSpecies.tooltip(s,lines);
        lines.add(Component.translatable("tooltip.traumacraft.preparation_water").withStyle(ChatFormatting.GRAY));
    }
}
