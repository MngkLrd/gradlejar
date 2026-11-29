package dev.minemods.worldlogic.fauna.api;

import java.util.Objects;

/**
 * Species eye placement policy for the Minecraft model convention.
 * Normal-sized and smaller animals use a forward-biased eye line; very broad
 * or exceptionally tall species retain lateral placement.
 */
public final class FaunaEyePolicy {
    public enum Placement { FRONT, LATERAL }

    public static Placement placement(FaunaSpecies.Profile species) {
        Objects.requireNonNull(species, "species");
        return species.width() >= 1.4f || species.height() > 1.9f
            ? Placement.LATERAL : Placement.FRONT;
    }

    private FaunaEyePolicy() {}
}
