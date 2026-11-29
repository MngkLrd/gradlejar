package dev.minemods.traumacraft.jei;

import dev.minemods.traumacraft.TraumaCraft;
import dev.minemods.traumacraft.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Optional JEI pages. Crafting recipes are discovered by JEI automatically. */
@JeiPlugin
public final class TraumaJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(TraumaCraft.MOD_ID, "medical");
    }
    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime runtime){
        runtime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
            ModItems.RETIRED.stream().map(i->new ItemStack(i.get())).toList());
    }
    @Override
    public void registerItemSubtypes(mezz.jei.api.registration.ISubtypeRegistration registration){
        var interpreter=new mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter<ItemStack>(){
            @Override public Object getSubtypeData(ItemStack stack,mezz.jei.api.ingredients.subtypes.UidContext context){
                return dev.minemods.traumacraft.content.HerbVisuals.index(stack);
            }
            @Override @SuppressWarnings("deprecation") public String getLegacyStringSubtypeInfo(ItemStack stack,mezz.jei.api.ingredients.subtypes.UidContext context){
                return Integer.toString(dev.minemods.traumacraft.content.HerbVisuals.index(stack));
            }
        };
        for(var item:dev.minemods.traumacraft.content.HerbVisuals.items())registration.registerSubtypeInterpreter(item,interpreter);
    }
    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for(var item:dev.minemods.traumacraft.content.HerbVisuals.items())for(var stack:dev.minemods.traumacraft.content.HerbVisuals.variants(item)){
            var species=dev.minemods.traumacraft.content.HerbSpecies.read(stack);
            if(dev.minemods.traumacraft.content.FieldPreparation.stateful(stack)){
                registration.addItemStackInfo(stack,Component.translatable("tooltip.traumacraft.prepared"));continue;
            }
            var key=stack.is(ModItems.HERBAL_POULTICE.get())||dev.minemods.traumacraft.content.FieldPreparation.extract(stack)?"tooltip.traumacraft.effect.":"tooltip.traumacraft.mix.";
            registration.addItemStackInfo(stack,Component.translatable(key+species.id()));
        }
        for (var item : ModItems.MEDICINE) {
            var id = item.getId().getPath();
            registration.addItemStackInfo(new ItemStack(item.get()),
                    Component.translatable("jei.traumacraft." + id));
        }
        for (var item : ModItems.COMPONENTS) {
            var id = item.getId().getPath();
            registration.addItemStackInfo(new ItemStack(item.get()),
                    Component.translatable("jei.traumacraft." + id));
        }
    }
}
