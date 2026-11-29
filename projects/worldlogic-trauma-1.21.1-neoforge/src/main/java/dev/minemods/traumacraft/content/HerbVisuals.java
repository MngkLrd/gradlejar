package dev.minemods.traumacraft.content;
import dev.minemods.traumacraft.registry.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

/** Stable model predicate codes; no new registry IDs or save migration. */
public final class HerbVisuals {
    private HerbVisuals(){}
    public static List<Item> items(){return List.of(ModItems.RAW_HERBS.get(),ModItems.BOTANICAL_POWDER.get(),ModItems.HERBAL_POULTICE.get(),ModItems.HERBAL_EXTRACT.get());}
    private static int speciesIndex(HerbSpecies s){return switch(s){
        case CHAMOMILE->1;case YARROW->2;case PLANTAIN->3;case CALENDULA->4;
        case WATER_MINT->5;case MARSHMALLOW->6;case WILLOW_BARK->7;default->0;
    };}
    public static int index(ItemStack stack){
        if(stack.isEmpty())return 0;
        int n=speciesIndex(HerbSpecies.read(stack));
        if(n==0)return 0;
        if(stack.is(ModItems.RAW_HERBS.get())||stack.is(ModItems.BOTANICAL_POWDER.get()))
            return n+(HerbSpecies.dry(stack)==HerbSpecies.DRY_SECONDS?7:0);
        if(stack.is(ModItems.HERBAL_POULTICE.get()))return n<=4?n:0;
        if(stack.is(ModItems.HERBAL_EXTRACT.get()))return n>=5?n:0;
        return 0;
    }
    public static float predicate(ItemStack stack){return index(stack)/16f;}
    public static List<ItemStack> variants(Item item){
        if(!items().contains(item))return List.of();
        var result=new ArrayList<ItemStack>();
        boolean raw=item==ModItems.RAW_HERBS.get()||item==ModItems.BOTANICAL_POWDER.get();
        for(var s:HerbSpecies.values())if(s.botanical()){
            for(int dry:raw?new int[]{0,HerbSpecies.DRY_SECONDS}:new int[]{s==HerbSpecies.CALENDULA||item==ModItems.HERBAL_EXTRACT.get()?HerbSpecies.DRY_SECONDS:0}){
                var stack=new ItemStack(item);HerbSpecies.write(stack,s,dry);
                if(index(stack)>0)result.add(stack);
            }
        }
        return List.copyOf(result);
    }
    public static void verify(){
        int total=0;
        for(var item:items()){
            var entries=variants(item);total+=entries.size();
            int expected=item==ModItems.HERBAL_EXTRACT.get()?3:item==ModItems.HERBAL_POULTICE.get()?4:14;
            if(entries.size()!=expected||entries.stream().map(HerbVisuals::index).distinct().count()!=expected||index(new ItemStack(item))!=0)
                throw new IllegalStateException("Herbal visual variants mismatch: "+item);
            for(var stack:entries)if(predicate(stack)<=0||predicate(stack)>=1)throw new IllegalStateException("Herbal predicate range");
        }
        if(total!=35)throw new IllegalStateException("Expected 35 botanical model variants");
        var partial=HerbSpecies.powder(HerbSpecies.YARROW,1,179);
        if(index(partial)!=2||index(HerbSpecies.powder(HerbSpecies.YARROW,1,180))!=9)throw new IllegalStateException("Dry boundary");
    }
}
