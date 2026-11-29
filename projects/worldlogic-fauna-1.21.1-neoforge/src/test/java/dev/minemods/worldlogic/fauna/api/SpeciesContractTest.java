package dev.minemods.worldlogic.fauna.api;
import java.util.HashSet;
public final class SpeciesContractTest {
    private static void check(boolean value, String name) {
        if (!value) throw new AssertionError(name);
    }
    public static void main(String[] args) {
        var ids = new HashSet<String>();
        check(FaunaSpecies.all().size() == 5, "five profiles");
        for (var profile : FaunaSpecies.all()) {
            check(ids.add(profile.id()),"unique id");
            check(FaunaSpecies.find(profile.id()).orElseThrow() == profile,"lookup identity");
            check(!profile.food().isEmpty(),"food");
            check(profile.width() > 0 && profile.height() > 0 && profile.health() > 0,"attributes");
            check(profile.response() != FaunaSpecies.Response.AVOID || profile.attack() == 0,"non-aggressive prey");
        }
        check(FaunaSpecies.find("minecraft:wolf").isEmpty(),"no vanilla override");
        check(FaunaSpecies.find(null).isEmpty(),"null query");
        check(FaunaSpecies.RED_DEER.preyHints().isEmpty(),"herbivore no prey");
        check(FaunaSpecies.LYNX.preyHints().contains(FaunaSpecies.RED_SQUIRREL.id()),"lynx prey hint");
        try { FaunaSpecies.RED_DEER.food().clear(); throw new AssertionError("mutable food"); }
        catch (UnsupportedOperationException expected) {}
        System.out.println("FAUNA_SPECIES_CONTRACT_PASSED");
    }
}
