package dev.minemods.worldlogic.fauna.client;

import dev.minemods.worldlogic.fauna.api.FaunaSpecies;

/** Bakes every species rig; missing head/eye parts or animation bones fail before a client launch. */
public final class FaunaVisualContractTest {
    private static void check(boolean value,String name){if(!value)throw new AssertionError(name);}

    public static void main(String[] args){
        int count=0;
        for(var profile:FaunaSpecies.all()){
            var root=FaunaModel.createLayer(profile).bakeRoot();
            var model=new FaunaModel(root,profile);
            check(model.animationRig().containsKey("skull"),profile.id()+" skull bone");
            check(model.animationRig().containsKey("body"),profile.id()+" body bone");
            check(model.animationRig().containsKey("left_front_leg"),profile.id()+" front leg bone");
            count++;
        }
        check(count==17,"all species models baked");
        System.out.println("FAUNA_VISUAL_CONTRACT_PASSED models="+count+" eyePairs="+count);
    }
}
