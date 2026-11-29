package dev.minemods.worldlogic.fauna.client;

import dev.minemods.worldlogic.fauna.api.FaunaSpecies;

public final class FaunaEyeGeometryTest {
    private static void check(boolean value,String name) {
        if(!value)throw new IllegalStateException(name);
    }

    public static void main(String[] args) {
        for(var profile:FaunaSpecies.all()) {
            var model=new FaunaModel(FaunaModel.createLayer(profile).bakeRoot(),profile);
            check(model.animationRig().containsKey("left_eye"),profile.id()+" left eye anchor");
            check(model.animationRig().containsKey("right_eye"),profile.id()+" right eye anchor");
        }
        System.out.println("FAUNA_EYE_GEOMETRY_PASSED");
    }
}
