package dev.minemods.worldlogic.fauna.api;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Addon-owned species tolerances, expressed in the normalized units of Core Fauna v1 rev0.
 *  No climate computation, spawning, pregnancy or population state is performed here. */
public final class FaunaEcologyPresets {
    public record Preset(Set<String> biomes,int maturityDays,int lifespanDays,int gestationDays,
                         int birthIntervalDays,int groupLimit,boolean taming,
                         double minThermal,double maxThermal,double minMoisture,double maxMoisture) {
        public Preset {
            biomes=Set.copyOf(biomes);
            if(biomes.isEmpty() || biomes.stream().anyMatch(b->!b.matches("[a-z_]+:[a-z_]+")) ||
                maturityDays<1 || maturityDays>120 || lifespanDays<=maturityDays+4 || lifespanDays>1000 ||
                gestationDays<1 || gestationDays>60 || birthIntervalDays<2 || birthIntervalDays>120 ||
                groupLimit<3 || groupLimit>32 || !Double.isFinite(minThermal) || !Double.isFinite(maxThermal) ||
                !Double.isFinite(minMoisture) || !Double.isFinite(maxMoisture) ||
                minThermal< -1 || maxThermal>1 || minThermal>maxThermal ||
                minMoisture<0 || maxMoisture>1 || minMoisture>maxMoisture)
                throw new IllegalArgumentException("Invalid ecology preset (local reproduction cap must allow parents plus child)");
        }
    }
    private static Set<String> ids(String... paths) {
        return Set.of(paths).stream().map(p->p.contains(":")?p:"worldlogic:"+p).collect(Collectors.toUnmodifiableSet());
    }
    private static final Map<String,Preset> PRESETS=Map.ofEntries(
        Map.entry(FaunaSpecies.RED_DEER.id(),new Preset(ids("temperate_deciduous_forest","mixed_forest","alpine_meadow","montane_conifer_forest","temperate_steppe","minecraft:forest","minecraft:meadow","minecraft:birch_forest","minecraft:old_growth_birch_forest","minecraft:flower_forest","minecraft:grove","minecraft:plains","minecraft:windswept_forest"),7,90,4,12,10,true,-.48,.65,.25,.85)),
        Map.entry(FaunaSpecies.BROWN_BEAR.id(),new Preset(ids("mixed_forest","humid_taiga","dark_conifer_taiga","montane_conifer_forest","continental_taiga","minecraft:taiga","minecraft:old_growth_pine_taiga","minecraft:snowy_taiga","minecraft:old_growth_spruce_taiga","minecraft:dark_forest","minecraft:old_growth_birch_forest","minecraft:grove"),12,120,5,20,3,false,-.70,.52,.32,.94)),
        Map.entry(FaunaSpecies.WILD_BOAR.id(),new Preset(ids("temperate_deciduous_forest","mixed_forest","temperate_rainforest","mediterranean_scrub","minecraft:forest","minecraft:dark_forest","minecraft:birch_forest","minecraft:jungle","minecraft:sparse_jungle","minecraft:bamboo_jungle","minecraft:swamp","minecraft:mangrove_swamp","minecraft:plains"),5,70,3,9,7,true,-.25,.78,.26,.95)),
        Map.entry(FaunaSpecies.LYNX.id(),new Preset(ids("mixed_forest","humid_taiga","light_conifer_taiga","dark_conifer_taiga","montane_conifer_forest","minecraft:taiga","minecraft:old_growth_spruce_taiga","minecraft:snowy_taiga","minecraft:grove","minecraft:snowy_slopes","minecraft:jagged_peaks","minecraft:frozen_peaks","minecraft:forest"),8,85,3,14,3,false,-.75,.48,.28,.90)),
        Map.entry(FaunaSpecies.RED_SQUIRREL.id(),new Preset(ids("temperate_deciduous_forest","mixed_forest","humid_taiga","light_conifer_taiga","dark_conifer_taiga","minecraft:forest","minecraft:taiga","minecraft:birch_forest","minecraft:old_growth_birch_forest","minecraft:old_growth_pine_taiga","minecraft:old_growth_spruce_taiga"),3,35,2,6,3,true,-.65,.62,.30,.90)),
        Map.entry(FaunaSpecies.MOOSE.id(),new Preset(ids("humid_taiga","dark_conifer_taiga","continental_taiga","boreal_peatland","forest_tundra","minecraft:taiga","minecraft:snowy_taiga","minecraft:old_growth_pine_taiga","minecraft:old_growth_spruce_taiga","minecraft:swamp","minecraft:forest","minecraft:old_growth_birch_forest","minecraft:grove"),10,110,5,17,3,false,-0.82,0.38,0.35,0.98)),
        Map.entry(FaunaSpecies.EUROPEAN_BISON.id(),new Preset(ids("temperate_deciduous_forest","mixed_forest","alpine_meadow","montane_conifer_forest","minecraft:forest","minecraft:birch_forest","minecraft:plains","minecraft:sunflower_plains","minecraft:meadow","minecraft:windswept_forest"),12,125,6,20,10,false,-0.55,0.65,0.25,0.9)),
        Map.entry(FaunaSpecies.AFRICAN_WILD_DOG.id(),new Preset(ids("dry_savanna","humid_savanna","thorn_scrub","subtropical_grassland","minecraft:savanna","minecraft:savanna_plateau","minecraft:windswept_savanna","minecraft:plains","minecraft:sunflower_plains"),7,75,3,12,8,false,0.25,0.95,0.08,0.7)),
        Map.entry(FaunaSpecies.REINDEER.id(),new Preset(ids("lichen_tundra","moist_tundra","shrub_tundra","forest_tundra","continental_taiga","minecraft:snowy_plains","minecraft:snowy_taiga","minecraft:taiga","minecraft:old_growth_pine_taiga","minecraft:old_growth_spruce_taiga","minecraft:grove","minecraft:snowy_slopes"),7,95,4,12,12,false,-0.95,0.3,0.15,0.85)),
        Map.entry(FaunaSpecies.SAIGA.id(),new Preset(ids("cold_steppe","shortgrass_steppe","temperate_steppe","minecraft:plains","minecraft:sunflower_plains","minecraft:savanna","minecraft:savanna_plateau","minecraft:windswept_savanna","minecraft:meadow","minecraft:windswept_hills"),5,65,3,9,12,false,-0.55,0.76,0.1,0.65)),
        Map.entry(FaunaSpecies.SNOW_LEOPARD.id(),new Preset(ids("alpine_meadow","alpine_tundra","montane_conifer_forest","minecraft:jagged_peaks","minecraft:frozen_peaks","minecraft:snowy_slopes","minecraft:windswept_hills","minecraft:windswept_gravelly_hills","minecraft:grove","minecraft:stony_peaks"),9,95,4,16,3,false,-0.85,0.38,0.15,0.83)),
        Map.entry(FaunaSpecies.BADGER.id(),new Preset(ids("temperate_deciduous_forest","mixed_forest","temperate_rainforest","mediterranean_scrub","minecraft:forest","minecraft:birch_forest","minecraft:meadow","minecraft:plains","minecraft:flower_forest","minecraft:old_growth_birch_forest","minecraft:swamp"),5,65,3,12,5,false,-0.45,0.65,0.25,0.9)),
        Map.entry(FaunaSpecies.WOLVERINE.id(),new Preset(ids("continental_taiga","dark_conifer_taiga","forest_tundra","alpine_meadow","shrub_tundra","minecraft:taiga","minecraft:snowy_taiga","minecraft:old_growth_spruce_taiga","minecraft:grove","minecraft:snowy_slopes","minecraft:windswept_hills"),8,85,4,16,3,false,-0.9,0.35,0.15,0.85)),
        Map.entry(FaunaSpecies.MUSK_OX.id(),new Preset(ids("lichen_tundra","moist_tundra","shrub_tundra","dry_tundra","forest_tundra","minecraft:snowy_plains","minecraft:snowy_taiga","minecraft:ice_spikes","minecraft:snowy_slopes","minecraft:windswept_hills","minecraft:windswept_gravelly_hills"),11,120,5,18,10,false,-1,0.15,0.08,0.8)),
        Map.entry(FaunaSpecies.LEMMING.id(),new Preset(ids("lichen_tundra","moist_tundra","shrub_tundra","forest_tundra","continental_taiga","minecraft:snowy_plains","minecraft:snowy_taiga","minecraft:ice_spikes","minecraft:taiga"),2,25,1,4,8,false,-1,0.32,0.12,0.9)),
        Map.entry(FaunaSpecies.WILDEBEEST.id(),new Preset(ids("dry_savanna","humid_savanna","subtropical_grassland","thorn_scrub","minecraft:savanna","minecraft:savanna_plateau","minecraft:windswept_savanna","minecraft:plains","minecraft:sunflower_plains"),8,85,4,13,14,false,0.22,1,0.08,0.78)),
        Map.entry(FaunaSpecies.SPOTTED_HYENA.id(),new Preset(ids("dry_savanna","humid_savanna","thorn_scrub","subtropical_grassland","minecraft:savanna","minecraft:savanna_plateau","minecraft:windswept_savanna","minecraft:badlands","minecraft:wooded_badlands","minecraft:eroded_badlands","minecraft:desert","minecraft:plains"),8,90,4,14,9,false,0.2,1,0.08,0.78))
    );
    public static Optional<Preset> find(String id){return Optional.ofNullable(id==null?null:PRESETS.get(id));}
    public static Map<String,Preset> all(){return PRESETS;}
    private FaunaEcologyPresets(){}
}
