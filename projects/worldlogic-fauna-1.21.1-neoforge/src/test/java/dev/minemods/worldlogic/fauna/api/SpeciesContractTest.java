package dev.minemods.worldlogic.fauna.api;
import java.util.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
public final class SpeciesContractTest {
    private static void check(boolean value, String name) {
        if (!value) throw new AssertionError(name);
    }
    private static void verifyHabitatTags() throws IOException {
        Pattern biomeId=Pattern.compile("\"([a-z0-9_]+:[a-z0-9_]+)\"");
        for(var profile:FaunaSpecies.all()){
            String path="/data/worldlogic_fauna/tags/worldgen/biome/"+profile.path()+"_habitat.json";
            try(var stream=SpeciesContractTest.class.getResourceAsStream(path)){
                check(stream!=null,"habitat tag exists: "+profile.path());
                String json=new String(stream.readAllBytes(),StandardCharsets.UTF_8);
                Matcher matcher=biomeId.matcher(json);Set<String> values=new HashSet<>();
                while(matcher.find())values.add(matcher.group(1));
                check(values.equals(FaunaEcologyPresets.find(profile.id()).orElseThrow().biomes()),
                    "spawn tag/Core habitat parity: "+profile.path());
            }
        }
    }
    public static void main(String[] args) {
        var ids = new HashSet<String>();
        check(FaunaSpecies.all().size() == 17, "seventeen profiles");
        for (var profile : FaunaSpecies.all()) {
            check(ids.add(profile.id()),"unique id");
            check(FaunaSpecies.find(profile.id()).orElseThrow() == profile,"lookup identity");
            check(!profile.food().isEmpty(),"food");
            check(profile.width() > 0 && profile.height() > 0 && profile.health() > 0,"attributes");
            check(profile.response() != FaunaSpecies.Response.AVOID || profile.attack() == 0,"non-aggressive prey");
        }
        check(FaunaSpecies.find("minecraft:wolf").isEmpty(),"no vanilla override");
        for (var profile : FaunaSpecies.all()) {
            var expected = profile.width() >= 1.4f || profile.height() > 1.9f
                ? FaunaEyePolicy.Placement.LATERAL : FaunaEyePolicy.Placement.FRONT;
            check(FaunaEyePolicy.placement(profile) == expected, "species eye placement policy");
        }
        check(FaunaEyePolicy.placement(FaunaSpecies.WILDEBEEST) == FaunaEyePolicy.Placement.FRONT, "wildebeest forward eyes");
        check(FaunaEyePolicy.placement(FaunaSpecies.AFRICAN_WILD_DOG) == FaunaEyePolicy.Placement.FRONT, "wild dog forward eyes");
        check(FaunaEyePolicy.placement(FaunaSpecies.MOOSE) == FaunaEyePolicy.Placement.LATERAL, "moose lateral eyes");
        check(FaunaSpecies.find(null).isEmpty(),"null query");
        check(FaunaSpecies.RED_DEER.preyHints().isEmpty(),"herbivore no prey");
        check(FaunaSpecies.LYNX.preyHints().contains(FaunaSpecies.RED_SQUIRREL.id()),"lynx prey hint");
        try { FaunaSpecies.RED_DEER.food().clear(); throw new AssertionError("mutable food"); }
        catch (UnsupportedOperationException expected) {}
        check(FaunaEcologyPresets.all().keySet().equals(ids),"one ecology preset per species");
        for(var profile:FaunaSpecies.all()){
            var p=FaunaEcologyPresets.find(profile.id()).orElseThrow();
            check(p.biomes().stream().anyMatch(b->b.startsWith("worldlogic:")),"Core biome identifiers");
            check(p.lifespanDays()>p.maturityDays()+4,"age range");
            check(p.groupLimit()>=3,"parents and one offspring fit local cap");
            check(p.minThermal()<=p.maxThermal(),"thermal range");
            check(p.minMoisture()<=p.maxMoisture(),"moisture range");
        }
        check(FaunaEcologyPresets.find("minecraft:wolf").isEmpty(),"no Core-owned species");
        check(FaunaEcologyPresets.all().values().stream().allMatch(p->p.biomes().stream().anyMatch(b->b.startsWith("minecraft:"))),"every wildlife species has vanilla habitat");
        check(FaunaEcologyPresets.find(FaunaSpecies.RED_DEER.id()).orElseThrow().biomes().contains("minecraft:forest"),"red deer natural vanilla forest habitat");
        check(FaunaEcologyPresets.find(FaunaSpecies.AFRICAN_WILD_DOG.id()).orElseThrow().biomes().contains("minecraft:savanna"),"wild dog natural vanilla savanna habitat");
        check(FaunaEcologyPresets.find(FaunaSpecies.MUSK_OX.id()).orElseThrow().biomes().contains("minecraft:snowy_plains"),"musk ox natural vanilla tundra habitat");
        check(!FaunaEcologyPresets.find(FaunaSpecies.SAIGA.id()).orElseThrow().biomes().contains("minecraft:desert"),"saiga rejects unsuitable vanilla desert");
        check(!FaunaEcologyPresets.find(FaunaSpecies.BROWN_BEAR.id()).orElseThrow().taming(),"bear not tameable");
        check(FaunaSpecies.BROWN_BEAR.preyHints().equals(java.util.Set.of("minecraft:rabbit")),"terrestrial-only bear prey");
        try { FaunaEcologyPresets.all().clear(); throw new AssertionError("mutable presets"); }
        catch (UnsupportedOperationException expected) {}
        check(FaunaBehaviorPresets.all().keySet().equals(ids),"one behavior profile per species");
        for(var profile:FaunaSpecies.all()){
            var b=FaunaBehaviorPresets.find(profile.id()).orElseThrow();
            check(b.territoryRadius()>=16&&b.territoryRadius()<=128,"territory range");
            check(b.perceptionRadius()>=6&&b.perceptionRadius()<=24,"perception range");
            check(profile.diet()!=FaunaSpecies.Diet.CARNIVORE||!b.groundForaging(),"carnivore cannot graze");
        }
        check(FaunaBehaviorPresets.find(FaunaSpecies.LYNX.id()).orElseThrow().activity()==FaunaBehaviorPresets.Activity.NIGHT,"lynx nocturnal");
        check(!FaunaBehaviorPresets.find(FaunaSpecies.BROWN_BEAR.id()).orElseThrow().groundForaging(),"bear does not graze grass");
        check(!FaunaSpecies.BROWN_BEAR.food().contains("minecraft:honey_bottle"),"container food remainder not supported");
        check(FaunaBehaviorPresets.find(null).isEmpty(),"null behavior lookup");
        try { new FaunaBehaviorPresets.Preset(FaunaBehaviorPresets.Activity.DAY,true,true,129,12); throw new AssertionError("invalid territory"); }
        catch (IllegalArgumentException expected) {}
        try { FaunaBehaviorPresets.all().clear(); throw new AssertionError("mutable behavior"); }
        catch (UnsupportedOperationException expected) {}
        check(FaunaInteractionPresets.all().keySet().equals(ids),"one interaction profile per species");
        for(var p:FaunaSpecies.all()){
            var x=FaunaInteractionPresets.find(p.id()).orElseThrow();
            check(x.packHunting()==(p==FaunaSpecies.AFRICAN_WILD_DOG||p==FaunaSpecies.SPOTTED_HYENA)&&x.maxPack()==(p==FaunaSpecies.AFRICAN_WILD_DOG?4:p==FaunaSpecies.SPOTTED_HYENA?5:1),"explicit pack opt-ins");
            check(!x.packHunting()||(!p.preyHints().isEmpty()&&p.diet()==FaunaSpecies.Diet.CARNIVORE),"pack requires carnivore prey");
            check(x.defense()!=FaunaInteractionPresets.Defense.DEFEND||p.attack()>0,"defense requires melee");
        }
        check(FaunaInteractionPresets.find(FaunaSpecies.RED_DEER.id()).orElseThrow().rivalry(),"deer rivalry");
        check(FaunaInteractionPresets.find(FaunaSpecies.WILD_BOAR.id()).orElseThrow().rivalry(),"boar rivalry");
        try { new FaunaInteractionPresets.Preset(true,1,FaunaInteractionPresets.Defense.ESCORT,false); throw new AssertionError("invalid pack"); }
        catch(IllegalArgumentException expected){}
        check(FaunaSpecies.SNOW_LEOPARD.preyHints().contains(FaunaSpecies.RED_DEER.id()),"mountain food chain");
        check(FaunaEcologyPresets.find(FaunaSpecies.REINDEER.id()).orElseThrow().biomes().contains("worldlogic:lichen_tundra"),"tundra reindeer");
        for(var predator:FaunaSpecies.all())for(var prey:predator.preyHints())if(prey.startsWith(FaunaSpecies.NAMESPACE+":"))check(FaunaSpecies.find(prey).isPresent()&&!prey.equals(predator.id()),"valid addon prey");
        check(FaunaSpecies.WOLVERINE.preyHints().contains(FaunaSpecies.LEMMING.id()),"tundra food chain");
        check(FaunaSpecies.SPOTTED_HYENA.preyHints().contains(FaunaSpecies.WILDEBEEST.id()),"savanna food chain");
        try { verifyHabitatTags(); } catch(IOException e) { throw new AssertionError("habitat tag read",e); }
        System.out.println("FAUNA_SPECIES_CONTRACT_PASSED");
    }
}
