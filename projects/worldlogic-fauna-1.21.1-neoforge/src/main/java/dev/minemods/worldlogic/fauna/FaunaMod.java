package dev.minemods.worldlogic.fauna;

import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import dev.minemods.worldlogic.fauna.entity.WildSpeciesEntity;
import dev.minemods.worldlogic.fauna.integration.CoreFaunaBridge;
import dev.minemods.worldlogic.fauna.animation.FaunaAnimationBridge;
import dev.minemods.worldlogic.fauna.animation.FaunaRoutineController;
import dev.minemods.worldlogic.fauna.integration.FaunaIntegrationChecks;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

@Mod(FaunaSpecies.NAMESPACE)
public final class FaunaMod {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, FaunaSpecies.NAMESPACE);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(FaunaSpecies.NAMESPACE);
    private static final Map<FaunaSpecies.Profile, Supplier<EntityType<WildSpeciesEntity>>> TYPES = new LinkedHashMap<>();
    private static final Map<FaunaSpecies.Profile, Supplier<DeferredSpawnEggItem>> EGGS = new LinkedHashMap<>();
    static {
        for (var profile : FaunaSpecies.all()) {
            Supplier<EntityType<WildSpeciesEntity>> type = ENTITIES.register(profile.path(), () ->
                EntityType.Builder.<WildSpeciesEntity>of((t,l) -> new WildSpeciesEntity(t,l,profile), MobCategory.CREATURE)
                    .sized(profile.width(),profile.height()).clientTrackingRange(8).build(profile.id()));
            TYPES.put(profile,type);
            EGGS.put(profile, ITEMS.register(profile.path()+"_spawn_egg", () ->
                new DeferredSpawnEggItem(type,profile.eggPrimary(),profile.eggSecondary(),new Item.Properties())));
        }
    }
    public static Map<FaunaSpecies.Profile, Supplier<EntityType<WildSpeciesEntity>>> types() { return Map.copyOf(TYPES); }
    public FaunaMod(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        NeoForge.EVENT_BUS.addListener(FaunaIntegrationChecks::register);
        NeoForge.EVENT_BUS.addListener(FaunaRoutineController::tick);
        bus.addListener((FMLCommonSetupEvent event)->event.enqueueWork(()->{
            try { CoreFaunaBridge.register(); FaunaAnimationBridge.register(); }
            catch(LinkageError err){throw new IllegalStateException("Install Core 1.5.8 (fauna_ecology v1 rev3, animations v1 rev0)",err);}
        }));
        bus.addListener((RegisterSpawnPlacementsEvent event)->TYPES.forEach((p,t)->
            event.register(t.get(),SpawnPlacementTypes.ON_GROUND,Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                WildSpeciesEntity::canSpawn,RegisterSpawnPlacementsEvent.Operation.REPLACE)));
        bus.addListener((EntityAttributeCreationEvent event) -> TYPES.forEach((p,t) ->
            event.put(t.get(),WildSpeciesEntity.attributes(p).build())));
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) EGGS.values().forEach(e -> event.accept(e.get()));
        });
    }
}
