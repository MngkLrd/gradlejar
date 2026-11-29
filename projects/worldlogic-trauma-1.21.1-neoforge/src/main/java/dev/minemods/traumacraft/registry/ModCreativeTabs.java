package dev.minemods.traumacraft.registry;

import dev.minemods.traumacraft.TraumaCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TraumaCraft.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MEDICINE =
            TABS.register("medical", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.traumacraft.medical"))
                    .icon(() -> ModItems.MEDKIT.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        for (var supply : ModItems.COMPONENTS) {
                            if(supply!=ModItems.BOTANICAL_POWDER)output.accept(supply.get());
                            for(var variant:dev.minemods.traumacraft.content.HerbVisuals.variants(supply.get()))output.accept(variant);
                        }
                        for (var treatment : ModItems.MEDICINE){
                            output.accept(treatment.get());
                            for(var variant:dev.minemods.traumacraft.content.HerbVisuals.variants(treatment.get()))output.accept(variant);
                        }
                    })
                    .build());

    private ModCreativeTabs() {}
    public static void register(IEventBus bus) { TABS.register(bus); }
}
