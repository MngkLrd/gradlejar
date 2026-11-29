package dev.minemods.worldlogic.fauna.api;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Immutable species content. Values are initial gameplay tuning, not measured biology. */
public final class FaunaSpecies {
    public static final String NAMESPACE = "worldlogic_fauna";
    public static final int API_VERSION = 1;
    public static final int API_REVISION = 7;
    public enum Diet { HERBIVORE, OMNIVORE, CARNIVORE }
    public enum Social { HERD, SOLITARY, FAMILY }
    public enum Response { AVOID, DEFEND }
    public record Profile(String id, Diet diet, Social social, Response response,
                          float width, float height, double health, double speed,
                          double attack, double followRange, Set<String> food,
                          Set<String> habitatHints, Set<String> preyHints,
                          int eggPrimary, int eggSecondary) {
        public Profile {
            if (id == null || !id.matches("worldlogic_fauna:[a-z_]+") ||
                diet == null || social == null || response == null ||
                !Float.isFinite(width) || !Float.isFinite(height) ||
                width <= 0 || height <= 0 || !Double.isFinite(health) || health <= 0 ||
                !Double.isFinite(speed) || speed <= 0 || !Double.isFinite(attack) || attack < 0 ||
                !Double.isFinite(followRange) || followRange <= 0 ||
                (response == Response.DEFEND && attack == 0)) throw new IllegalArgumentException("Invalid species profile");
            food = Set.copyOf(food);
            habitatHints = Set.copyOf(habitatHints);
            preyHints = Set.copyOf(preyHints);
            if (food.isEmpty() || habitatHints.isEmpty() ||
                (diet == Diet.HERBIVORE && !preyHints.isEmpty()))
                throw new IllegalArgumentException("Invalid diet or habitat");
        }
        public String path() { return id.substring(NAMESPACE.length() + 1); }
    }
    private static Set<String> set(String... values) { return Set.of(values); }
    public static final Profile RED_DEER = new Profile(NAMESPACE+":red_deer", Diet.HERBIVORE, Social.HERD, Response.AVOID,
        0.95f, 1.65f, 24, 0.32, 0, 20, set("minecraft:wheat","minecraft:apple"), set("woodland","meadow"), set(), 0x805034,0xCEB38B);
    public static final Profile BROWN_BEAR = new Profile(NAMESPACE+":brown_bear", Diet.OMNIVORE, Social.SOLITARY, Response.DEFEND,
        1.45f, 1.45f, 42, 0.25, 7, 24, set("minecraft:salmon","minecraft:cod","minecraft:sweet_berries","minecraft:rabbit"),
        set("woodland","taiga","mountain"), set("minecraft:rabbit"), 0x59402D,0xA07C54);
    public static final Profile WILD_BOAR = new Profile(NAMESPACE+":wild_boar", Diet.OMNIVORE, Social.FAMILY, Response.DEFEND,
        0.95f, 0.95f, 24, 0.30, 4, 16, set("minecraft:carrot","minecraft:potato","minecraft:beetroot","minecraft:apple"),
        set("woodland","shrubland"), set(), 0x54473D,0xB49B7F);
    public static final Profile LYNX = new Profile(NAMESPACE+":lynx", Diet.CARNIVORE, Social.SOLITARY, Response.DEFEND,
        0.80f, 0.85f, 20, 0.34, 5, 24, set("minecraft:rabbit","minecraft:chicken"),
        set("woodland","taiga","mountain"), set("minecraft:rabbit","minecraft:chicken",NAMESPACE+":red_squirrel",NAMESPACE+":lemming"), 0xA17C4F,0x46382D);
    public static final Profile RED_SQUIRREL = new Profile(NAMESPACE+":red_squirrel", Diet.OMNIVORE, Social.SOLITARY, Response.AVOID,
        0.35f, 0.40f, 6, 0.34, 0, 14, set("minecraft:wheat_seeds","minecraft:sweet_berries"), set("woodland","taiga"),
        set(), 0xA5542D,0xE2B890);
    public static final Profile MOOSE = new Profile(NAMESPACE+":moose", Diet.HERBIVORE, Social.SOLITARY, Response.DEFEND,
        1.35f, 2.05f, 38, 0.28, 6, 20, set("minecraft:apple","minecraft:wheat"), set("woodland","wetland","taiga"), set(), 0x49392b,0xb7a088);
    public static final Profile EUROPEAN_BISON = new Profile(NAMESPACE+":european_bison", Diet.HERBIVORE, Social.HERD, Response.DEFEND,
        1.55f, 1.8f, 44, 0.24, 7, 18, set("minecraft:wheat","minecraft:apple"), set("woodland","meadow"), set(), 0x513b2b,0x92734f);
    public static final Profile AFRICAN_WILD_DOG = new Profile(NAMESPACE+":african_wild_dog", Diet.CARNIVORE, Social.FAMILY, Response.DEFEND,
        0.75f, 0.83f, 20, 0.34, 4, 24, set("minecraft:rabbit","minecraft:mutton","minecraft:chicken"), set("savanna","scrub","grassland"), set("minecraft:rabbit","minecraft:sheep","minecraft:chicken",NAMESPACE+":wildebeest"), 0x4a3830,0xc49b59);
    public static final Profile REINDEER = new Profile(NAMESPACE+":reindeer", Diet.HERBIVORE, Social.HERD, Response.AVOID,
        0.95f, 1.42f, 26, 0.3, 0, 20, set("minecraft:wheat","minecraft:apple"), set("tundra","taiga"), set(), 0x776b5b,0xd7d0bc);
    public static final Profile SAIGA = new Profile(NAMESPACE+":saiga", Diet.HERBIVORE, Social.HERD, Response.AVOID,
        0.65f, 0.9f, 16, 0.36, 0, 18, set("minecraft:wheat","minecraft:beetroot"), set("steppe","grassland"), set(), 0xc3a77c,0xeee2ca);
    public static final Profile SNOW_LEOPARD = new Profile(NAMESPACE+":snow_leopard", Diet.CARNIVORE, Social.SOLITARY, Response.DEFEND,
        0.85f, 0.94f, 24, 0.34, 6, 24, set("minecraft:rabbit","minecraft:mutton","minecraft:chicken"), set("mountain","alpine"), set("minecraft:rabbit","minecraft:sheep","minecraft:goat","minecraft:chicken","worldlogic_fauna:red_deer"), 0xaba9a2,0x494848);
    public static final Profile BADGER = new Profile(NAMESPACE+":badger", Diet.OMNIVORE, Social.FAMILY, Response.DEFEND,
        0.65f, 0.5f, 16, 0.25, 3, 14, set("minecraft:sweet_berries","minecraft:rabbit","minecraft:beetroot"), set("woodland","meadow"), set("minecraft:rabbit","worldlogic_fauna:lemming"), 0x514f4c,0xe2dcd0);
    public static final Profile WOLVERINE = new Profile(NAMESPACE+":wolverine", Diet.CARNIVORE, Social.SOLITARY, Response.DEFEND,
        0.82f, 0.7f, 26, 0.3, 5, 20, set("minecraft:rabbit","minecraft:mutton","minecraft:chicken"), set("taiga","tundra","mountain"), set("minecraft:rabbit","worldlogic_fauna:lemming","worldlogic_fauna:red_squirrel"), 0x44332a,0xb09269);
    public static final Profile MUSK_OX = new Profile(NAMESPACE+":musk_ox", Diet.HERBIVORE, Social.HERD, Response.DEFEND,
        1.4f, 1.55f, 42, 0.22, 6, 18, set("minecraft:wheat","minecraft:apple"), set("tundra","cold_steppe"), set(), 0x554539,0xd3c2a1);
    public static final Profile LEMMING = new Profile(NAMESPACE+":lemming", Diet.HERBIVORE, Social.SOLITARY, Response.AVOID,
        0.28f, 0.25f, 4, 0.27, 0, 9, set("minecraft:wheat_seeds","minecraft:beetroot_seeds"), set("tundra","taiga"), set(), 0x8c704a,0xe4d6b7);
    public static final Profile WILDEBEEST = new Profile(NAMESPACE+":wildebeest", Diet.HERBIVORE, Social.HERD, Response.DEFEND,
        1.1f, 1.5f, 30, 0.32, 4, 20, set("minecraft:wheat","minecraft:apple"), set("savanna","grassland"), set(), 0x696453,0x35312e);
    public static final Profile SPOTTED_HYENA = new Profile(NAMESPACE+":spotted_hyena", Diet.CARNIVORE, Social.FAMILY, Response.DEFEND,
        0.9f, 0.95f, 28, 0.32, 5, 24, set("minecraft:mutton","minecraft:beef","minecraft:rabbit"), set("savanna","scrub"), set("minecraft:sheep","minecraft:rabbit","worldlogic_fauna:wildebeest"), 0xb39a70,0x493a2d);
    private static final List<Profile> ALL = List.of(RED_DEER, BROWN_BEAR, WILD_BOAR, LYNX, RED_SQUIRREL, MOOSE, EUROPEAN_BISON, AFRICAN_WILD_DOG, REINDEER, SAIGA, SNOW_LEOPARD, BADGER, WOLVERINE, MUSK_OX, LEMMING, WILDEBEEST, SPOTTED_HYENA);
    private static final Map<String, Profile> BY_ID = ALL.stream().collect(Collectors.toUnmodifiableMap(Profile::id, p -> p));
    public static List<Profile> all() { return ALL; }
    public static Optional<Profile> find(String id) { return Optional.ofNullable(id == null ? null : BY_ID.get(id)); }
    private FaunaSpecies() {}
}
