package dev.minemods.traumacraft.item;
import dev.minemods.traumacraft.content.HerbSpecies;
import dev.minemods.traumacraft.content.HerbVisuals;
import dev.minemods.traumacraft.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import java.util.Set;

/** Presentation-only flavor lines; mechanical descriptions remain independent. */
public final class ItemFlavor {
    private ItemFlavor(){}
    private static final Set<String> ITEMS=Set.of("bandage","rag_dressing","splint","medkit","trauma_kit","surgical_kit","analgesic_tablets","tourniquet","hemostatic_gel","antiseptic","medical_pouch","herbal_poultice","herbal_extract","wooden_herbal_extract","wooden_bottle","sphagnum_dressing","burn_salve","wooden_hemostatic_gel","metal_syringe_body");
    public static String key(ItemStack stack){
        if(stack.isEmpty())return null;
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        if(!id.getNamespace().equals("traumacraft"))return null;
        if((stack.is(ModItems.HERBAL_POULTICE.get())||dev.minemods.traumacraft.content.FieldPreparation.extract(stack))&&HerbVisuals.index(stack)>0)
            return "flavor.traumacraft.herb_"+HerbSpecies.read(stack).id();
        return ITEMS.contains(id.getPath())?"flavor.traumacraft."+id.getPath():null;
    }
}
