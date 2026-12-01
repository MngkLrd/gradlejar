package dev.minemods.worldlogic.fauna.client;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import dev.minemods.worldlogic.fauna.entity.WildSpeciesEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import java.util.Map;
import java.util.LinkedHashMap;

/** Species-specific body plans, UVs and articulated motion. No server state is changed here. */
public final class FaunaModel extends HierarchicalModel<WildSpeciesEntity> {
    private final ModelPart root,head,tail,fl,fr,rl,rr;
    private final boolean deer, horned;
    private final ModelPart[] shins,legs;
    private final float[] gaitOffsets;
    private final ModelPart earL,earR;
    private final ModelPart tailMid,tailTip;
    private final ModelPart jaw;
    private final ModelPart neck;
    private final float pace,stepAmplitude,tailSwing;
    private final boolean squirrel;
    private final Map<String,ModelPart> rig;
    private final ResourceLocation restClipId;
    public static ModelLayerLocation layer(FaunaSpecies.Profile p) {
        return new ModelLayerLocation(ResourceLocation.parse(p.id()),"main");
    }
    public FaunaModel(ModelPart root,FaunaSpecies.Profile p) {
        this.root=root;
        restClipId=dev.minemods.worldlogic.fauna.animation.FaunaAnimationBridge.routineId(p.path(),dev.minemods.worldlogic.fauna.animation.FaunaRoutineClips.Routine.REST);
        deer=p==FaunaSpecies.RED_DEER||p==FaunaSpecies.MOOSE||p==FaunaSpecies.REINDEER||p==FaunaSpecies.SAIGA;
        squirrel=p==FaunaSpecies.RED_SQUIRREL||p==FaunaSpecies.LEMMING;
        horned=p==FaunaSpecies.MUSK_OX||p==FaunaSpecies.WILDEBEEST;
        neck=(deer||p==FaunaSpecies.BROWN_BEAR||p==FaunaSpecies.EUROPEAN_BISON||p==FaunaSpecies.AFRICAN_WILD_DOG||horned)?root.getChild("neck"):null;
        head=neck!=null?neck.getChild("head"):root.getChild("head");
        tail=root.getChild("tail");fl=root.getChild("fl");fr=root.getChild("fr");rl=root.getChild("rl");rr=root.getChild("rr");
        shins=new ModelPart[]{fl.getChild("fl_shin"),fr.getChild("fr_shin"),rl.getChild("rl_shin"),rr.getChild("rr_shin")};
        legs=new ModelPart[]{fl,fr,rl,rr};
        gaitOffsets=squirrel?new float[]{0,.38f,Mth.PI,Mth.PI+.38f}:new float[]{0,Mth.PI,Mth.PI,0};
        earL=head.getChild("ear_l");earR=head.getChild("ear_r");
        tailMid=(p==FaunaSpecies.RED_SQUIRREL||p==FaunaSpecies.SNOW_LEOPARD)?tail.getChild("tailmid"):null;
        tailTip=tailMid!=null?tailMid.getChild("tailtip"):(p==FaunaSpecies.LYNX||p==FaunaSpecies.WILD_BOAR||p==FaunaSpecies.EUROPEAN_BISON||p==FaunaSpecies.AFRICAN_WILD_DOG||p==FaunaSpecies.WOLVERINE||p==FaunaSpecies.WILDEBEEST||p==FaunaSpecies.SPOTTED_HYENA?tail.getChild("tailtip"):null);
        jaw=p==FaunaSpecies.BROWN_BEAR||p==FaunaSpecies.LYNX||p==FaunaSpecies.AFRICAN_WILD_DOG||p==FaunaSpecies.SNOW_LEOPARD||p==FaunaSpecies.BADGER||p==FaunaSpecies.WOLVERINE||p==FaunaSpecies.SPOTTED_HYENA?head.getChild("muzzle").getChild("jaw"):p==FaunaSpecies.WILD_BOAR?head.getChild("jaw"):null;
        pace=switch(p.path()){case "red_deer" -> 1.15f;case "brown_bear" -> 0.78f;case "wild_boar" -> 1f;case "lynx" -> 1.25f;case "red_squirrel" -> 1.55f;case "moose" -> .90f;case "european_bison" -> .76f;case "african_wild_dog" -> 1.35f;case "reindeer" -> 1.04f;case "saiga" -> 1.45f;case "snow_leopard" -> 1.12f;case "badger" -> 1f;case "wolverine" -> 1.1f;case "musk_ox" -> 0.7f;case "lemming" -> 1.6f;case "wildebeest" -> 1.12f;case "spotted_hyena" -> 1.2f;default -> 1f;};
        stepAmplitude=switch(p.path()){case "red_deer" -> .72f;case "brown_bear" -> .48f;case "wild_boar" -> .53f;case "lynx" -> .67f;case "red_squirrel" -> .65f;case "moose" -> .63f;case "european_bison" -> .48f;case "african_wild_dog" -> .68f;case "reindeer" -> .64f;case "saiga" -> .72f;case "snow_leopard" -> .56f;case "badger" -> 0.38f;case "wolverine" -> 0.55f;case "musk_ox" -> 0.42f;case "lemming" -> 0.55f;case "wildebeest" -> 0.65f;case "spotted_hyena" -> 0.6f;default -> .6f;};
        tailSwing=switch(p.path()){case "red_deer" -> 0.1f;case "brown_bear" -> 0.05f;case "wild_boar" -> 0.3f;case "lynx" -> 0.16f;case "red_squirrel" -> 0.35f;case "moose" -> .08f;case "european_bison" -> .17f;case "african_wild_dog" -> .30f;case "reindeer" -> .08f;case "saiga" -> .10f;case "snow_leopard" -> .32f;case "badger" -> 0.08f;case "wolverine" -> 0.22f;case "musk_ox" -> 0.07f;case "lemming" -> 0.05f;case "wildebeest" -> 0.22f;case "spotted_hyena" -> 0.18f;default -> .1f;};
        var bones=new LinkedHashMap<String,ModelPart>();
        // Deer generic forage moves the long neck, not just its skull.
        bones.put("head",deer?neck:head);bones.put("skull",head);
        bones.put("ground_root",root);
        bones.put("body",root.getChild("body"));bones.put("tail",tail);
        bones.put("left_ear",earL);bones.put("right_ear",earR);
        bones.put("left_front_leg",fl);bones.put("right_front_leg",fr);
        bones.put("left_hind_leg",rl);bones.put("right_hind_leg",rr);
        bones.put("left_front_shin",shins[0]);bones.put("right_front_shin",shins[1]);
        bones.put("left_hind_shin",shins[2]);bones.put("right_hind_shin",shins[3]);
        if(neck!=null)bones.put("neck",neck);
        if(jaw!=null)bones.put("jaw",jaw);
        if(tailMid!=null)bones.put("tail_mid",tailMid);
        if(tailTip!=null)bones.put("tail_tip",tailTip);
        rig=Map.copyOf(bones);
        // Fail early for a misspelled/absent authored bone instead of silently losing motion.
        dev.minemods.worldlogic.fauna.animation.FaunaRoutineClips.forSpecies(p.path()).values().forEach(clip->
            clip.tracks().forEach(track->{if(!rig.containsKey(track.bone()))throw new IllegalStateException("Missing routine bone "+p.id()+"/"+track.bone());}));
    }
    public static LayerDefinition createLayer(FaunaSpecies.Profile p) {
        return switch(p.path()){case "red_deer" -> red_deer();case "brown_bear" -> brown_bear();case "wild_boar" -> wild_boar();case "lynx" -> lynx();case "red_squirrel" -> red_squirrel();case "moose" -> moose();case "european_bison" -> european_bison();case "african_wild_dog" -> african_wild_dog();case "reindeer" -> reindeer();case "saiga" -> saiga();case "snow_leopard" -> snow_leopard();case "badger" -> badger();case "wolverine" -> wolverine();case "musk_ox" -> musk_ox();case "lemming" -> lemming();case "wildebeest" -> wildebeest();case "spotted_hyena" -> spotted_hyena();default -> throw new IllegalArgumentException(p.id());};
    }
    public Map<String,ModelPart> animationRig(){return rig;}
    @Override public ModelPart root(){return root;}
    @Override public void setupAnim(WildSpeciesEntity animal,float limbSwing,float amount,float age,float yaw,float pitch){
        root.getAllParts().forEach(ModelPart::resetPose);
        if(deer){head.getChild("antler_l").visible=animal.hasAntlers();head.getChild("antler_r").visible=animal.hasAntlers();}
        if(horned){head.getChild("horn_l").visible=!animal.isBaby();head.getChild("horn_r").visible=!animal.isBaby();}
        // Suppress native look/gait only while Core reports a resting clip.
        // This is a read of Core's playback envelope, not another animation clock.
        float awake=1;
        var animation=dev.minemods.worldlogic.fauna.animation.FaunaAnimationBridge.contract();
        var playback=animation.playback(animal).orElse(null);
        if(playback!=null&&playback.clip().equals(restClipId)&&animal.onGround()&&!animal.isInWater()){
            var clip=animation.clip(restClipId).orElseThrow();
            float partial=Mth.clamp(age-animal.tickCount,0,1);
            awake=1-clip.weight(playback.elapsedTicks()+partial,playback.remainingTicks()-partial);
        }
        head.yRot+=Mth.clamp(yaw,-65,65)*Mth.DEG_TO_RAD*awake;
        head.xRot+=Mth.clamp(pitch,-35,35)*Mth.DEG_TO_RAD*awake;
        // Native locomotion baseline only. Core applies all routine/action/idle layers after setupAnim.
        float phase=limbSwing*.6662f*pace;
        float a=Mth.clamp(amount,0,1)*stepAmplitude*awake;
        for(int i=0;i<legs.length;i++){
            float stride=Mth.cos(phase+gaitOffsets[i]);
            legs[i].xRot+=stride*a;
            shins[i].xRot+=Math.max(0,-stride)*a*.48f;
        }
        // Segmented tail inertia follows movement phase only, not a second idle clock.
        tail.yRot+=Mth.sin(phase*.5f)*tailSwing*a*.45f;
        if(tailMid!=null)tailMid.yRot+=Mth.sin(phase*.5f-.6f)*tailSwing*a*.35f;
        if(tailTip!=null)tailTip.yRot+=Mth.sin(phase*.5f-1.1f)*tailSwing*a*.25f;
    }
    private static LayerDefinition red_deer() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-5.01f,-4,-9,10,8,18,new CubeDeformation(-0.03f,-0.02f,0)),PartPose.offset(0,9,0));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(57,0).addBox(-5.01f,-5,-4,10,10,7,new CubeDeformation(-0.01f,0,0)),PartPose.offset(0,8,-7));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(92,0).addBox(-4,-4,-3,8,8,7),PartPose.offset(0,9,7));
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(0,27).addBox(-3,-7,-3,6,9,6),PartPose.offsetAndRotation(0,8,-8,0.23f,0,0));
        PartDefinition throat = neck.addOrReplaceChild("throat",CubeListBuilder.create().texOffs(25,27).addBox(-2,-4,-2,4,7,3),PartPose.offset(0,-2,-2));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(40,27).addBox(-3,-3,-5,6,6,7,new CubeDeformation(-0.02f,0,0)),PartPose.offsetAndRotation(0,-6,-2,-0.23f,0,0));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(67,27).addBox(-2,-1,-4,4,3,5),PartPose.offset(0,0,-4));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(86,27).addBox(0,-4,-1,2,4,2,new CubeDeformation(0.03f,0,0)),PartPose.offsetAndRotation(3,-2,1,0,0,0.7f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(95,27).addBox(-2,-4,-1,2,4,2,new CubeDeformation(0.03f,0,0)),PartPose.offsetAndRotation(-3,-2,1,0,0,-0.7f));
        PartDefinition antler_l = head.addOrReplaceChild("antler_l",CubeListBuilder.create().texOffs(104,27).addBox(0,-6,-1,1,6,2),PartPose.offsetAndRotation(2,-3,1,0.15f,0,0.46f));
        PartDefinition antler_r = head.addOrReplaceChild("antler_r",CubeListBuilder.create().texOffs(111,27).addBox(-1,-6,-1,1,6,2),PartPose.offsetAndRotation(-2,-3,1,0.15f,0,-0.46f));
        PartDefinition tine_l = antler_l.addOrReplaceChild("tine_l",CubeListBuilder.create().texOffs(118,27).addBox(0,-4,0,1,4,1),PartPose.offsetAndRotation(0,-4,0,0.65f,0,-0.65f));
        PartDefinition tine_r = antler_r.addOrReplaceChild("tine_r",CubeListBuilder.create().texOffs(123,27).addBox(-1,-4,0,1,4,1),PartPose.offsetAndRotation(0,-4,0,0.65f,0,0.65f));
        PartDefinition fork_l = antler_l.addOrReplaceChild("fork_l",CubeListBuilder.create().texOffs(0,43).addBox(0,-4,0,1,4,1),PartPose.offsetAndRotation(0,-2,0,-0.65f,0,0.95f));
        PartDefinition fork_r = antler_r.addOrReplaceChild("fork_r",CubeListBuilder.create().texOffs(5,43).addBox(-1,-4,0,1,4,1),PartPose.offsetAndRotation(0,-2,0,-0.65f,0,-0.95f));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(10,43).addBox(-2,-1,0,4,3,4),PartPose.offsetAndRotation(0,9,11,-0.5f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(27,43).addBox(-0.99f,0,-1,3,6,3,new CubeDeformation(-0.01f,0,0)),PartPose.offset(3,13,-7));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(40,43).addBox(-0.99f,-1.01f,-1,2,6,2,new CubeDeformation(-0.03f,-0.01f,-0.02f)),PartPose.offset(0,6,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(49,43).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,5,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(60,43).addBox(-0.99f,0,-1,3,6,3,new CubeDeformation(-0.01f,0,0)),PartPose.offset(-3,13,-7));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(73,43).addBox(-0.99f,-1.01f,-1,2,6,2,new CubeDeformation(-0.03f,-0.01f,-0.02f)),PartPose.offset(0,6,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(82,43).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,5,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(93,43).addBox(-2,0,-2,4,6,4),PartPose.offset(3,13,7));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(110,43).addBox(-0.99f,-1.01f,-1.01f,2,6,2,new CubeDeformation(-0.05f,-0.01f,-0.01f)),PartPose.offset(0,6,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(0,54).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,5,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(11,54).addBox(-2,0,-2,4,6,4),PartPose.offset(-3,13,7));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(28,54).addBox(-0.99f,-1.01f,-1.01f,2,6,2,new CubeDeformation(-0.05f,-0.01f,-0.01f)),PartPose.offset(0,6,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(37,54).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,5,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition brown_bear() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-8,-6.01f,-9,16,12,20,new CubeDeformation(0,-0.01f,0)),PartPose.offset(0,10,3));
        PartDefinition shoulders = root.addOrReplaceChild("shoulders",CubeListBuilder.create().texOffs(0,33).addBox(-9,-6.01f,-7,18,12,13,new CubeDeformation(-0.02f,-0.01f,0)),PartPose.offset(0,8,-6));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(63,33).addBox(-7,-6,-4.01f,14,11,7,new CubeDeformation(0,0,-0.01f)),PartPose.offset(0,11,10));
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(0,59).addBox(-6,-4.02f,-4,12,8,7,new CubeDeformation(-0.02f,-0.02f,0)),PartPose.offset(0,9,-11));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(39,59).addBox(-5,-4.01f,-5,10,9,8,new CubeDeformation(0,-0.01f,0)),PartPose.offset(0,-1,-3));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(76,59).addBox(-4,-2,-5,8,5,6),PartPose.offset(0,2,-4));
        PartDefinition jaw = muzzle.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(105,59).addBox(-3,0,-3,6,2,4),PartPose.offset(0,2,-1));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(0,77).addBox(-2,-3,-1,4,4,3),PartPose.offset(4,-4,0));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(15,77).addBox(-2,-3,-1,4,4,3),PartPose.offset(-4,-4,0));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(30,77).addBox(-2,-1,0,4,4,3),PartPose.offset(0,9,13));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(45,77).addBox(-3.02f,0,-3,6,6,7,new CubeDeformation(-0.02f,0,0)),PartPose.offset(6,14,-7));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(72,77).addBox(-2.01f,-1.01f,-2.01f,5,5,5,new CubeDeformation(-0.05f,-0.01f,-0.01f)),PartPose.offset(0,6,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(93,77).addBox(-2,-1,-3,5,1,6),PartPose.offset(0,4,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(0,91).addBox(-3,0,-3,6,6,7),PartPose.offset(-6,14,-7));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(27,91).addBox(-2,-1.01f,-2.01f,5,5,5,new CubeDeformation(-0.04f,-0.01f,-0.01f)),PartPose.offset(0,6,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(48,91).addBox(-2,-1,-3,5,1,6),PartPose.offset(0,4,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(71,91).addBox(-3,0,-4,7,5,8),PartPose.offset(6,14,9));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(102,91).addBox(-2,-1.01f,-2.01f,5,6,5,new CubeDeformation(-0.04f,-0.01f,-0.01f)),PartPose.offset(0,5,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(0,105).addBox(-2,-1,-3,5,1,6,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,5,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(23,105).addBox(-3,0,-4,7,5,8),PartPose.offset(-6,14,9));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(54,105).addBox(-2,-1.01f,-2.01f,5,6,5,new CubeDeformation(-0.04f,-0.01f,-0.01f)),PartPose.offset(0,5,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(75,105).addBox(-2,-1,-3,5,1,6,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,5,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition wild_boar() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-6,-5.01f,-8,12,10,18,new CubeDeformation(-0.04f,-0.01f,0)),PartPose.offset(0,12,2));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(61,0).addBox(-6,-6,-5,12,12,10,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,11,-6));
        PartDefinition mane = root.addOrReplaceChild("mane",CubeListBuilder.create().texOffs(0,29).addBox(-3,-3,-5,6,4,13),PartPose.offset(0,6,-5));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(39,29).addBox(-5,-5,-4,10,9,5),PartPose.offset(0,13,9));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(70,29).addBox(-5,-5,-5,10,9,8),PartPose.offsetAndRotation(0,13,-10,0.12f,0,0));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(0,47).addBox(-3,-2,-6,6,5,7),PartPose.offset(0,0.95f,-5));
        PartDefinition jaw = head.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(27,47).addBox(-3,0,-6,6,2,6,new CubeDeformation(-0.1f,0,-0.05f)),PartPose.offset(0,3,-4.05f));
        PartDefinition tusk_l = muzzle.addOrReplaceChild("tusk_l",CubeListBuilder.create().texOffs(52,47).addBox(0,-3,-1,1,4,2),PartPose.offsetAndRotation(3,1,-4.1f,0,0,0.25f));
        PartDefinition tusk_r = muzzle.addOrReplaceChild("tusk_r",CubeListBuilder.create().texOffs(59,47).addBox(-1,-3,-1,1,4,2),PartPose.offsetAndRotation(-3,1,-4.1f,0,0,-0.25f));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(66,47).addBox(-1,-4,-1,3,5,2),PartPose.offsetAndRotation(4,-4,1,0,0,0.4f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(77,47).addBox(-2,-4,-1,3,5,2),PartPose.offsetAndRotation(-4,-4,1,0,0,-0.4f));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(88,47).addBox(-1,-1,0,2,2,4),PartPose.offsetAndRotation(0,10,11,0.35f,0,0));
        PartDefinition tailtip = tail.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(101,47).addBox(-1,-1,0,2,2,3,new CubeDeformation(-0.05f,0,0)),PartPose.offsetAndRotation(0,0,3,0.5f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(112,47).addBox(-2,0,-2,4,4,4),PartPose.offset(4,17,-6));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(0,60).addBox(-1,-1.01f,-1.01f,3,4,3,new CubeDeformation(-0.02f,-0.01f,-0.01f)),PartPose.offset(0,4,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(13,60).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,3,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(28,60).addBox(-2,0,-2,4,4,4),PartPose.offset(-4,17,-6));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(45,60).addBox(-1,-1.01f,-1.01f,3,4,3,new CubeDeformation(-0.02f,-0.01f,-0.01f)),PartPose.offset(0,4,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(58,60).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,3,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(73,60).addBox(-2,0,-2,4,4,4),PartPose.offset(4,17,7));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(90,60).addBox(-1,-1.01f,-1.01f,3,4,3,new CubeDeformation(-0.04f,-0.01f,-0.01f)),PartPose.offset(0,4,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(103,60).addBox(-1,-1,-2,3,1,4,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,3,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(0,69).addBox(-2,0,-2,4,4,4),PartPose.offset(-4,17,7));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(17,69).addBox(-1,-1.01f,-1.01f,3,4,3,new CubeDeformation(-0.04f,-0.01f,-0.01f)),PartPose.offset(0,4,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(30,69).addBox(-1,-1,-2,3,1,4,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,3,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition lynx() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-4,-4,-7,8,8,15,new CubeDeformation(-0.02f,-0.02f,-0.02f)),PartPose.offset(0,12,1));
        PartDefinition shoulder = root.addOrReplaceChild("shoulder",CubeListBuilder.create().texOffs(47,0).addBox(-5,-4,-4,10,8,7,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,12,-5));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(82,0).addBox(-4,-4,-3,8,7,5),PartPose.offset(0,12,7));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,24).addBox(-4,-3,-4,8,7,7),PartPose.offset(0,10,-8));
        PartDefinition ruff_l = head.addOrReplaceChild("ruff_l",CubeListBuilder.create().texOffs(31,24).addBox(0,-1,-2,2,5,5),PartPose.offsetAndRotation(3,1,0.95f,0,0,-0.22f));
        PartDefinition ruff_r = head.addOrReplaceChild("ruff_r",CubeListBuilder.create().texOffs(46,24).addBox(-2,-1,-2,2,5,5),PartPose.offsetAndRotation(-3,1,0.95f,0,0,0.22f));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(61,24).addBox(-3,-1,-3,6,3,4),PartPose.offset(0,1,-4));
        PartDefinition jaw = muzzle.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(82,24).addBox(-2,0,-2,4,1,3),PartPose.offset(0,2,-1));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(97,24).addBox(-1,-3,-1,3,4,2),PartPose.offset(3,-3,0));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(108,24).addBox(-2,-3,-1,3,4,2),PartPose.offset(-3,-3,0));
        PartDefinition tuft_l = ear_l.addOrReplaceChild("tuft_l",CubeListBuilder.create().texOffs(119,24).addBox(0,-3,0,1,3,1),PartPose.offset(1,-3,0));
        PartDefinition tuft_r = ear_r.addOrReplaceChild("tuft_r",CubeListBuilder.create().texOffs(124,24).addBox(-1,-3,0,1,3,1),PartPose.offset(-1,-3,0));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(0,39).addBox(-2,-1,0,4,4,4),PartPose.offsetAndRotation(0,10,9,0.35f,0,0));
        PartDefinition tailtip = tail.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(17,39).addBox(-1,-1,0,2,3,2),PartPose.offsetAndRotation(0,1,3,-0.2f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(26,39).addBox(-1.02f,0,-1,3,5,3,new CubeDeformation(-0.02f,0,0)),PartPose.offset(3,15,-5));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(39,39).addBox(-1.01f,-1.01f,-1,3,5,3,new CubeDeformation(-0.05f,-0.01f,-0.02f)),PartPose.offset(0,5,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(52,39).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,4,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(67,39).addBox(-1,0,-1,3,5,3),PartPose.offset(-3,15,-5));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(80,39).addBox(-1,-1.01f,-1,3,5,3,new CubeDeformation(-0.04f,-0.01f,-0.02f)),PartPose.offset(0,5,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(93,39).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,4,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(108,39).addBox(-2,0,-2,4,5,4),PartPose.offset(3,15,6));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(0,49).addBox(-1.01f,-1.01f,-1.01f,3,5,3,new CubeDeformation(-0.07f,-0.01f,-0.01f)),PartPose.offset(0,5,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(13,49).addBox(-1,-1,-2,3,1,4,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,4,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(28,49).addBox(-2,0,-2,4,5,4),PartPose.offset(-3,15,6));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(45,49).addBox(-1,-1.01f,-1.01f,3,5,3,new CubeDeformation(-0.06f,-0.01f,-0.01f)),PartPose.offset(0,5,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(58,49).addBox(-1,-1,-2,3,1,4,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,4,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition red_squirrel() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-1.99f,-3,-3.01f,4,5,7,new CubeDeformation(-0.07f,-0.02f,-0.01f)),PartPose.offset(0,19,1));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(23,0).addBox(-2,-3,-2,4,5,4,new CubeDeformation(-0.04f,0,0)),PartPose.offset(0,19,-2));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(40,0).addBox(-2,-2.01f,-3,4,4,4,new CubeDeformation(0,-0.01f,0)),PartPose.offset(0,17,-3));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(57,0).addBox(-1,-1,-2,2,2,3),PartPose.offset(0,1,-2));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(68,0).addBox(0,-3,-1,1,3,2),PartPose.offset(1.05f,-2,0));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(75,0).addBox(-1,-3,-1,1,3,2),PartPose.offset(-1.05f,-2,0));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(82,0).addBox(-2,-2,0,4,5,5),PartPose.offsetAndRotation(0,18,4,0.90f,0,0));
        PartDefinition tailmid = tail.addOrReplaceChild("tailmid",CubeListBuilder.create().texOffs(101,0).addBox(-2,-3,0,4,6,6,new CubeDeformation(-0.05f,0,0)),PartPose.offsetAndRotation(0,-1,4,0.25f,0,0));
        PartDefinition tailtip = tailmid.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(0,13).addBox(-1.5f,-2,0,3,4,4,new CubeDeformation(-0.05f,0,0)),PartPose.offsetAndRotation(0,-1,5,-0.65f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(15,13).addBox(-1,0,-1,2,2,2,new CubeDeformation(-0.02f,0,0)),PartPose.offset(1,21,-1));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(24,13).addBox(-1,-1.01f,-1,2,2,2,new CubeDeformation(-0.04f,-0.01f,-0.02f)),PartPose.offset(0,2,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(33,13).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,1,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(44,13).addBox(-1,0,-1,2,2,2,new CubeDeformation(-0.02f,0,0)),PartPose.offset(-1,21,-1));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(53,13).addBox(-1,-1.01f,-1,2,2,2,new CubeDeformation(-0.04f,-0.01f,-0.02f)),PartPose.offset(0,2,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(62,13).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,1,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(73,13).addBox(-1,0,-1,3,2,3),PartPose.offset(1,20,3));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(86,13).addBox(-1.01f,-1.01f,-1.01f,2,3,2,new CubeDeformation(-0.05f,-0.01f,-0.01f)),PartPose.offset(0,2,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(95,13).addBox(-1,-1,-2,2,1,3,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,2,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(106,13).addBox(-1,0,-1.01f,3,2,3,new CubeDeformation(0,-0.02f,-0.03f)),PartPose.offset(-1,20,3));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(119,13).addBox(-1,-1.01f,-1.01f,2,3,2,new CubeDeformation(-0.06f,-0.01f,-0.01f)),PartPose.offset(0,2,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(0,22).addBox(-1,-1,-2,2,1,3,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,2,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition moose() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-7,-6.01f,-10,14,12,22,new CubeDeformation(-0.02f,-0.01f,0)),PartPose.offset(0,6,2));
        PartDefinition shoulders = root.addOrReplaceChild("shoulders",CubeListBuilder.create().texOffs(73,0).addBox(-7,-6,-5,14,13,9),PartPose.offset(0,4,-6));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(0,35).addBox(-6,-5,-2.99f,12,10,5,new CubeDeformation(-0.02f,0,-0.01f)),PartPose.offset(0,7,10));
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(35,35).addBox(-4,-7,-4,8,11,7),PartPose.offsetAndRotation(0,4,-9,0.28f,0,0));
        PartDefinition dewlap = neck.addOrReplaceChild("dewlap",CubeListBuilder.create().texOffs(66,35).addBox(-1,0,-1,2,5,2),PartPose.offset(0,2,-3.05f));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(75,35).addBox(-4,-4,-5,8,8,7,new CubeDeformation(-0.1f,0,0)),PartPose.offsetAndRotation(0,-5,-2,-0.28f,0,0));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(0,54).addBox(-3,-2,-6,6,5,7),PartPose.offset(0,2,-4));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(27,54).addBox(0,-3,-1,3,3,2,new CubeDeformation(0.13f,0,0)),PartPose.offsetAndRotation(4,-1,0,0,0,0.4f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(38,54).addBox(-3,-3,-1,3,3,2,new CubeDeformation(0.13f,0,0)),PartPose.offsetAndRotation(-4,-1,0,0,0,-0.4f));
        PartDefinition antler_l = head.addOrReplaceChild("antler_l",CubeListBuilder.create().texOffs(49,54).addBox(0,-2,-1,5,2,2),PartPose.offsetAndRotation(3,-4,0,0,0,-0.3f));
        PartDefinition antler_r = head.addOrReplaceChild("antler_r",CubeListBuilder.create().texOffs(64,54).addBox(-5,-2,-1,5,2,2),PartPose.offsetAndRotation(-3,-4,0,0,0,0.3f));
        PartDefinition palm_l = antler_l.addOrReplaceChild("palm_l",CubeListBuilder.create().texOffs(79,54).addBox(0,-5,-3,2,5,8),PartPose.offsetAndRotation(4,-1,0,0,0,0.3f));
        PartDefinition palm_r = antler_r.addOrReplaceChild("palm_r",CubeListBuilder.create().texOffs(100,54).addBox(-2,-5,-3,2,5,8),PartPose.offsetAndRotation(-4,-1,0,0,0,-0.3f));
        PartDefinition tip_l = palm_l.addOrReplaceChild("tip_l",CubeListBuilder.create().texOffs(121,54).addBox(0,-4,0,1,4,2),PartPose.offsetAndRotation(1,-4,-2,0,0,-0.3f));
        PartDefinition tip_r = palm_r.addOrReplaceChild("tip_r",CubeListBuilder.create().texOffs(0,68).addBox(-1,-4,0,1,4,2),PartPose.offsetAndRotation(-1,-4,-2,0,0,0.3f));
        PartDefinition backtip_l = palm_l.addOrReplaceChild("backtip_l",CubeListBuilder.create().texOffs(7,68).addBox(0,-4,0,1,4,2),PartPose.offsetAndRotation(1,-4,3,0.3f,0,-0.3f));
        PartDefinition backtip_r = palm_r.addOrReplaceChild("backtip_r",CubeListBuilder.create().texOffs(14,68).addBox(-1,-4,0,1,4,2),PartPose.offsetAndRotation(-1,-4,3,0.3f,0,0.3f));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(21,68).addBox(-2,-1,0,4,3,3),PartPose.offset(0,6,13));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(36,68).addBox(-2.01f,0,-2,4,9,4,new CubeDeformation(-0.01f,0,0)),PartPose.offset(4,10,-7));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(53,68).addBox(-1.01f,-1,-1.01f,3,6,3,new CubeDeformation(-0.03f,0,-0.01f)),PartPose.offset(0,8,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(66,68).addBox(-1,0,-2,3,1,4),PartPose.offset(0,5,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(81,68).addBox(-2.01f,0,-2,4,9,4,new CubeDeformation(-0.01f,0,0)),PartPose.offset(-4,10,-7));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(98,68).addBox(-1.01f,-1,-1.01f,3,6,3,new CubeDeformation(-0.03f,0,-0.01f)),PartPose.offset(0,8,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(111,68).addBox(-1,0,-2,3,1,4),PartPose.offset(0,5,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(0,82).addBox(-2,0,-2,4,7,4),PartPose.offset(4,10,9));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(17,82).addBox(-1.01f,-1,-1,3,8,3,new CubeDeformation(-0.05f,0,0)),PartPose.offset(0,6,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(30,82).addBox(-1,0,-2,3,1,4),PartPose.offset(0,7,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(45,82).addBox(-2,0,-2,4,7,4),PartPose.offset(-4,10,9));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(62,82).addBox(-1.01f,-1,-1,3,8,3,new CubeDeformation(-0.05f,0,0)),PartPose.offset(0,6,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(75,82).addBox(-1,0,-2,3,1,4),PartPose.offset(0,7,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition european_bison() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-8,-7.01f,-10,16,13,23,new CubeDeformation(0,-0.01f,0)),PartPose.offset(0,8,3));
        PartDefinition shoulders = root.addOrReplaceChild("shoulders",CubeListBuilder.create().texOffs(0,37).addBox(-10,-9,-8,20,15,12),PartPose.offset(0,5,-5));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(65,37).addBox(-7,-6,-4,14,11,6),PartPose.offset(0,9,11));
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(0,65).addBox(-6,-5,-4,12,11,7),PartPose.offset(0,9,-11));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(39,65).addBox(-5,-4.01f,-5,10,9,8,new CubeDeformation(0,-0.01f,0)),PartPose.offset(0,0,-4));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(76,65).addBox(-4,-2,-4,8,5,5),PartPose.offset(0,2,-4));
        PartDefinition beard = head.addOrReplaceChild("beard",CubeListBuilder.create().texOffs(103,65).addBox(-2,0,-2,4,5,4),PartPose.offset(0,4,0));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(0,84).addBox(0,-1,-1,3,3,2),PartPose.offsetAndRotation(5,-1,0,0,0,0.15f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(11,84).addBox(-3,-1,-1,3,3,2),PartPose.offsetAndRotation(-5,-1,0,0,0,-0.15f));
        PartDefinition horn_l = head.addOrReplaceChild("horn_l",CubeListBuilder.create().texOffs(22,84).addBox(0,-2,-1,3,3,2),PartPose.offsetAndRotation(4,-3,0,0,0,-0.45f));
        PartDefinition horn_r = head.addOrReplaceChild("horn_r",CubeListBuilder.create().texOffs(33,84).addBox(-3,-2,-1,3,3,2),PartPose.offsetAndRotation(-4,-3,0,0,0,0.45f));
        PartDefinition tip_l = horn_l.addOrReplaceChild("tip_l",CubeListBuilder.create().texOffs(44,84).addBox(0,-3,0,1,3,1,new CubeDeformation(0,0,-0.05f)),PartPose.offset(2.05f,-1,0));
        PartDefinition tip_r = horn_r.addOrReplaceChild("tip_r",CubeListBuilder.create().texOffs(49,84).addBox(-1,-3,0,1,3,1,new CubeDeformation(0,0,-0.05f)),PartPose.offset(-2.05f,-1,0));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(54,84).addBox(-1,0,-1,2,6,2),PartPose.offsetAndRotation(0,7,15,0.4f,0,0));
        PartDefinition tailtip = tail.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(63,84).addBox(-2,0,-1,4,3,3,new CubeDeformation(0,0,-0.05f)),PartPose.offset(0,5,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(78,84).addBox(-3,0,-3,6,6,6),PartPose.offset(6,14,-8));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(103,84).addBox(-2,-1,-2,4,5,4),PartPose.offset(0,5,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(0,97).addBox(-2,0,-3,4,1,5),PartPose.offset(0,4,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(19,97).addBox(-3,0,-3,6,6,6),PartPose.offset(-6,14,-8));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(44,97).addBox(-2,-1,-2,4,5,4),PartPose.offset(0,5,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(61,97).addBox(-2,0,-3,4,1,5),PartPose.offset(0,4,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(80,97).addBox(-3,0,-3,6,6,6),PartPose.offset(6,14,10));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(105,97).addBox(-2,-1,-2.01f,4,5,4,new CubeDeformation(0,0,-0.01f)),PartPose.offset(0,5,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(0,110).addBox(-2,0,-3,4,1,5),PartPose.offset(0,4,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(19,110).addBox(-3,0,-3,6,6,6),PartPose.offset(-6,14,10));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(44,110).addBox(-2,-1,-2.01f,4,5,4,new CubeDeformation(0,0,-0.01f)),PartPose.offset(0,5,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(61,110).addBox(-2,0,-3,4,1,5),PartPose.offset(0,4,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition african_wild_dog() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-4,-4,-8,8,7,16,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,13,1));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(49,0).addBox(-4,-4,-4,8,9,6),PartPose.offset(0,12,-5));
        // The rump cuboid was fully nested inside body; its coplanar faces caused z-fighting.
        // The continuous body already defines this species silhouette.
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(101,0).addBox(-3,-4,-3,6,7,5),PartPose.offsetAndRotation(0,11,-7,0.15f,0,0));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,24).addBox(-3,-3,-4,6,6,6,new CubeDeformation(-0.05f,0,0)),PartPose.offset(0,-3,-2));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(25,24).addBox(-2,-1,-4,4,3,5),PartPose.offset(0,0.95f,-3));
        PartDefinition jaw = muzzle.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(44,24).addBox(-2,0,-3,4,1,3),PartPose.offset(0,2,-1));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(59,24).addBox(0,-5,-1,4,5,2,new CubeDeformation(0.08f,0,0)),PartPose.offsetAndRotation(3,-2,0,0,0,0.36f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(72,24).addBox(-4,-5,-1,4,5,2,new CubeDeformation(0.08f,0,0)),PartPose.offsetAndRotation(-3,-2,0,0,0,-0.36f));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(85,24).addBox(-1,-1,0,2,3,6),PartPose.offsetAndRotation(0,10,9,-0.4f,0,0));
        PartDefinition tailtip = tail.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(102,24).addBox(-1,-1,0,2,3,4,new CubeDeformation(-0.05f,0,0)),PartPose.offsetAndRotation(0,0,5,0.3f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(115,24).addBox(-1,0,-1,3,5,3),PartPose.offset(3,15.92f,-5.05f));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(0,37).addBox(-1,-1,-1,2,4,2),PartPose.offset(0.05f,4,0.05f));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(9,37).addBox(-1,0,-2,2,1,3),PartPose.offset(0,3,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(20,37).addBox(-1,0,-1,3,5,3),PartPose.offset(-2.95f,15.92f,-5.05f));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(33,37).addBox(-1,-1,-1,2,4,2),PartPose.offset(0.05f,4,0.05f));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(42,37).addBox(-1,0,-2,2,1,3),PartPose.offset(0,3,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(53,37).addBox(-1,0,-1,3,5,3),PartPose.offset(3,15.92f,6.95f));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(66,37).addBox(-1,-1,-1,2,4,2),PartPose.offset(0.05f,4,0.95f));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(75,37).addBox(-1,0,-2,2,1,3),PartPose.offset(0,3,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(86,37).addBox(-1,0,-1,3,5,3),PartPose.offset(-2.95f,15.92f,6.95f));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(99,37).addBox(-1,-1,-1,2,4,2),PartPose.offset(0.05f,4,0.95f));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(108,37).addBox(-1,0,-2,2,1,3),PartPose.offset(0,3,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition reindeer() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-5.01f,-4.01f,-9.01f,10,9,19,new CubeDeformation(-0.03f,-0.01f,-0.01f)),PartPose.offset(0,9,1));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(59,0).addBox(-5.01f,-5,-4.01f,10,10,7,new CubeDeformation(-0.01f,0,-0.01f)),PartPose.offset(0,9,-7));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(94,0).addBox(-3.99f,-4,-3,8,8,6,new CubeDeformation(-0.01f,0,0)),PartPose.offset(0,10,8));
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(0,29).addBox(-3,-7,-3,6,9,6),PartPose.offsetAndRotation(0,8,-8,0.18f,0,0));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(25,29).addBox(-3,-3,-5,6,6,7,new CubeDeformation(-0.05f,0,0)),PartPose.offsetAndRotation(0,-5,-2,-0.18f,0,0));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(52,29).addBox(-2,-1,-3,4,3,4),PartPose.offset(0,0.95f,-4));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(69,29).addBox(0,-3,-1,2,4,2),PartPose.offsetAndRotation(3,-1,0.95f,0,0,0.7f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(78,29).addBox(-2,-3,-1,2,4,2),PartPose.offsetAndRotation(-3,-1,0.95f,0,0,-0.7f));
        PartDefinition antler_l = head.addOrReplaceChild("antler_l",CubeListBuilder.create().texOffs(87,29).addBox(0,-6,0,1,6,1),PartPose.offsetAndRotation(2,-3,1,0.2f,0,0.45f));
        PartDefinition antler_r = head.addOrReplaceChild("antler_r",CubeListBuilder.create().texOffs(92,29).addBox(-1,-6,0,1,6,1),PartPose.offsetAndRotation(-2,-3,1,0.2f,0,-0.45f));
        PartDefinition tine_l = antler_l.addOrReplaceChild("tine_l",CubeListBuilder.create().texOffs(97,29).addBox(0,-3,-1,1,4,1),PartPose.offsetAndRotation(0,-3,0,0.7f,0,-0.5f));
        PartDefinition tine_r = antler_r.addOrReplaceChild("tine_r",CubeListBuilder.create().texOffs(102,29).addBox(-1,-3,-1,1,4,1),PartPose.offsetAndRotation(0,-3,0,0.7f,0,0.5f));
        PartDefinition fork_l = antler_l.addOrReplaceChild("fork_l",CubeListBuilder.create().texOffs(107,29).addBox(0,-3,0,1,3,1),PartPose.offsetAndRotation(0,-5,0,-0.6f,0,0.5f));
        PartDefinition fork_r = antler_r.addOrReplaceChild("fork_r",CubeListBuilder.create().texOffs(112,29).addBox(-1,-3,0,1,3,1),PartPose.offsetAndRotation(0,-5,0,-0.6f,0,-0.5f));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(0,45).addBox(-2,-1,0,4,3,3),PartPose.offsetAndRotation(0,9,11,-0.2f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(15,45).addBox(-1,0,-1,3,8,3),PartPose.offset(3,12,-6));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(28,45).addBox(-0.99f,-1,-0.99f,2,5,2,new CubeDeformation(-0.01f,0,-0.01f)),PartPose.offset(0,7,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(37,45).addBox(-1,0,-2,2,1,3),PartPose.offset(0,4,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(48,45).addBox(-1,0,-1,3,8,3),PartPose.offset(-3,12,-6));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(61,45).addBox(-0.99f,-1,-0.99f,2,5,2,new CubeDeformation(-0.01f,0,-0.01f)),PartPose.offset(0,7,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(70,45).addBox(-1,0,-2,2,1,3),PartPose.offset(0,4,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(81,45).addBox(-0.99f,0,-1,3,8,3,new CubeDeformation(-0.03f,0,0)),PartPose.offset(3,12,7));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(94,45).addBox(-0.98f,-1,-1.01f,2,5,2,new CubeDeformation(-0.04f,0,-0.01f)),PartPose.offset(0,7,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(103,45).addBox(-1,0,-2,2,1,3,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,4,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(114,45).addBox(-0.99f,0,-1,3,8,3,new CubeDeformation(-0.03f,0,0)),PartPose.offset(-3,12,7));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(0,57).addBox(-0.98f,-1,-1.01f,2,5,2,new CubeDeformation(-0.04f,0,-0.01f)),PartPose.offset(0,7,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(9,57).addBox(-1,0,-2,2,1,3,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,4,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition saiga() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-4,-4,-6,8,7,13,new CubeDeformation(0,-0.02f,0)),PartPose.offset(0,13,1));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(43,0).addBox(-3,-4,-3,6,7,5,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,13,-4));
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(66,0).addBox(-2,-4,-2,4,7,4),PartPose.offsetAndRotation(0,12,-6,0.2f,0,0));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(83,0).addBox(-2,-2,-3,4,5,5,new CubeDeformation(-0.05f,0,0)),PartPose.offsetAndRotation(0,-3,-2,-0.2f,0,0));
        PartDefinition nose = head.addOrReplaceChild("nose",CubeListBuilder.create().texOffs(102,0).addBox(-2,-1,-3,4,4,4,new CubeDeformation(-0.1f,-0.5f,0)),PartPose.offsetAndRotation(0,2.1f,-3,0.18f,0,0));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(119,0).addBox(0,-3,-1,2,3,1,new CubeDeformation(0.16f,0,0)),PartPose.offsetAndRotation(2,-1,0,0,0,0.75f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(0,21).addBox(-2,-3,-1,2,3,1,new CubeDeformation(0.16f,0,0)),PartPose.offsetAndRotation(-2,-1,0,0,0,-0.75f));
        PartDefinition antler_l = head.addOrReplaceChild("antler_l",CubeListBuilder.create().texOffs(7,21).addBox(0,-4,0,1,4,1),PartPose.offsetAndRotation(1,-2,1,0.08f,0,0.15f));
        PartDefinition antler_r = head.addOrReplaceChild("antler_r",CubeListBuilder.create().texOffs(12,21).addBox(-1,-4,0,1,4,1),PartPose.offsetAndRotation(-1,-2,1,0.08f,0,-0.15f));
        PartDefinition tip_l = antler_l.addOrReplaceChild("tip_l",CubeListBuilder.create().texOffs(17,21).addBox(0,-2,0,1,2,1,new CubeDeformation(-0.05f,0,-0.05f)),PartPose.offsetAndRotation(0,-3,0,-0.2f,0,0));
        PartDefinition tip_r = antler_r.addOrReplaceChild("tip_r",CubeListBuilder.create().texOffs(22,21).addBox(-1,-2,0,1,2,1,new CubeDeformation(-0.05f,0,-0.05f)),PartPose.offsetAndRotation(0,-3,0,-0.2f,0,0));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(27,21).addBox(-1,-1,0,2,2,2),PartPose.offset(0,13,8));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(36,21).addBox(-1,0,-1,2,5,2),PartPose.offset(2,16,-4));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(45,21).addBox(-0.02f,-1,-0.01f,1,4,1,new CubeDeformation(-0.02f,0,-0.01f)),PartPose.offset(0,4,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(50,21).addBox(0,0,-1,1,1,2),PartPose.offset(0,3,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(57,21).addBox(-1,0,-1,2,5,2),PartPose.offset(-2,16,-4));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(66,21).addBox(-0.02f,-1,-0.01f,1,4,1,new CubeDeformation(-0.02f,0,-0.01f)),PartPose.offset(0,4,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(71,21).addBox(0,0,-1,1,1,2),PartPose.offset(0,3,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(78,21).addBox(-1.02f,0,-1,2,5,2,new CubeDeformation(-0.04f,0,0)),PartPose.offset(2,16,5));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(87,21).addBox(0,-1,0,1,4,1,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,4,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(92,21).addBox(0,0,-1,1,1,2,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,3,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(99,21).addBox(-1.02f,0,-1,2,5,2,new CubeDeformation(-0.04f,0,0)),PartPose.offset(-2,16,5));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(108,21).addBox(0,-1,0,1,4,1,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,4,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(113,21).addBox(0,0,-1,1,1,2,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,3,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition snow_leopard() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-3.98f,-4,-8.01f,8,8,17,new CubeDeformation(-0.04f,-0.02f,-0.01f)),PartPose.offset(0,12,1));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(51,0).addBox(-5.02f,-4,-4,10,8,6,new CubeDeformation(-0.04f,0,0)),PartPose.offset(0,12,-6));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(84,0).addBox(-3.98f,-4,-3,8,7,5,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,13,8));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,26).addBox(-4,-3.01f,-4,8,7,7,new CubeDeformation(0,-0.01f,0)),PartPose.offset(0,10,-10));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(31,26).addBox(-3,-2,-3,6,4,4),PartPose.offset(0,2,-3));
        PartDefinition jaw = muzzle.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(52,26).addBox(-2,0,-2,4,1,3),PartPose.offset(0,2,-1));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(67,26).addBox(-1,-3,-1,3,3,2),PartPose.offset(3,-2,1));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(78,26).addBox(-2,-3,-1,3,3,2),PartPose.offset(-3,-2,1));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(89,26).addBox(-2,-2,0,4,4,7),PartPose.offsetAndRotation(0,10,10,-0.32f,0,0));
        PartDefinition tailmid = tail.addOrReplaceChild("tailmid",CubeListBuilder.create().texOffs(0,41).addBox(-2,-2,0,4,4,7,new CubeDeformation(-0.05f,0,0)),PartPose.offsetAndRotation(0,0,6,0.35f,0,0));
        PartDefinition tailtip = tailmid.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(23,41).addBox(-1.5f,-1,0,3,3,5,new CubeDeformation(-0.05f,0,0)),PartPose.offsetAndRotation(0,0,6,0.25f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(40,41).addBox(-1.01f,0,-1,3,5,3,new CubeDeformation(-0.03f,0,0)),PartPose.offset(3,16,-5));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(53,41).addBox(-1.01f,-1,-1,3,4,3,new CubeDeformation(-0.05f,0,-0.02f)),PartPose.offset(0,4,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(66,41).addBox(-1,0,-2,3,1,4),PartPose.offset(0,3,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(81,41).addBox(-0.99f,0,-1,3,5,3,new CubeDeformation(-0.03f,0,0)),PartPose.offset(-3,16,-5));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(94,41).addBox(-0.99f,-1,-1,3,4,3,new CubeDeformation(-0.05f,0,-0.02f)),PartPose.offset(0,4,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(107,41).addBox(-1,0,-2,3,1,4),PartPose.offset(0,3,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(0,53).addBox(-1,0,-1,3,5,3,new CubeDeformation(-0.02f,0,0)),PartPose.offset(3,16,6));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(13,53).addBox(-1.01f,-1,-1,3,4,3,new CubeDeformation(-0.07f,0,0)),PartPose.offset(0,4,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(26,53).addBox(-1.01f,0,-2,3,1,4,new CubeDeformation(-0.01f,0,0)),PartPose.offset(0,3,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(41,53).addBox(-1,0,-1,3,5,3,new CubeDeformation(-0.02f,0,0)),PartPose.offset(-3,16,6));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(54,53).addBox(-0.99f,-1,-1,3,4,3,new CubeDeformation(-0.07f,0,0)),PartPose.offset(0,4,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(67,53).addBox(-0.99f,0,-2,3,1,4,new CubeDeformation(-0.01f,0,0)),PartPose.offset(0,3,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition badger() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-3.98f,-3,-7.01f,8,6,14,new CubeDeformation(-0.04f,-0.02f,-0.01f)),PartPose.offset(0,17,1));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(45,0).addBox(-3.98f,-3,-3,8,5,5,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,18,6));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(72,0).addBox(-3,-3,-4.01f,6,5,6,new CubeDeformation(0,0,-0.01f)),PartPose.offset(0,17,-7));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(97,0).addBox(-2,-1,-3,4,3,4),PartPose.offset(0,1,-3));
        PartDefinition jaw = muzzle.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(114,0).addBox(-2,1,-2,4,1,3,new CubeDeformation(-0.05f,0,0)),PartPose.offset(0,1,-1));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(0,21).addBox(-1,-2,-1,2,2,2),PartPose.offset(3,-2,1));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(9,21).addBox(-1,-2,-1,2,2,2),PartPose.offset(-3,-2,1));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(18,21).addBox(-1,-1,0,2,3,3,new CubeDeformation(0,-0.05f,0)),PartPose.offset(0,18,8));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(29,21).addBox(-0.99f,0,-1,3,3,3,new CubeDeformation(-0.01f,0,0)),PartPose.offset(3,20,-5));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(42,21).addBox(-0.99f,-1.01f,-1,2,3,2,new CubeDeformation(-0.03f,-0.01f,-0.02f)),PartPose.offset(0,2,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(51,21).addBox(-1,0,-2,2,1,3),PartPose.offset(0,1,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(62,21).addBox(-0.99f,0,-1,3,3,3,new CubeDeformation(-0.01f,0,0)),PartPose.offset(-3,20,-5));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(75,21).addBox(-0.99f,-1.01f,-1,2,3,2,new CubeDeformation(-0.03f,-0.01f,-0.02f)),PartPose.offset(0,2,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(84,21).addBox(-1,0,-2,2,1,3),PartPose.offset(0,1,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(95,21).addBox(-0.99f,0,-1,3,3,3,new CubeDeformation(-0.01f,0,0)),PartPose.offset(3,20,5));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(108,21).addBox(-0.99f,-1.01f,-1.01f,2,3,2,new CubeDeformation(-0.03f,-0.01f,-0.01f)),PartPose.offset(0,2,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(117,21).addBox(-1,0,-2,2,1,3),PartPose.offset(0,1,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(0,28).addBox(-0.99f,0,-1,3,3,3,new CubeDeformation(-0.01f,0,0)),PartPose.offset(-3,20,5));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(13,28).addBox(-0.99f,-1.01f,-1.01f,2,3,2,new CubeDeformation(-0.03f,-0.01f,-0.01f)),PartPose.offset(0,2,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(22,28).addBox(-1,0,-2,2,1,3),PartPose.offset(0,1,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition wolverine() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-5.01f,-3.99f,-6.99f,10,8,16,new CubeDeformation(-0.05f,-0.01f,-0.01f)),PartPose.offset(0,15,1));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(53,0).addBox(-5,-4,-4,10,8,6,new CubeDeformation(-0.02f,-0.02f,0)),PartPose.offset(0,14,-5));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(86,0).addBox(-4,-4,-3,8,7,5),PartPose.offset(0,15,7));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,25).addBox(-4,-3,-4,8,6,7),PartPose.offset(0,13,-8));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(31,25).addBox(-3,-1,-3,6,4,4),PartPose.offset(0,1,-3));
        PartDefinition jaw = muzzle.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(52,25).addBox(-2,0,-1.99f,4,2,3,new CubeDeformation(0,0,-0.01f)),PartPose.offset(0,2,-1));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(67,25).addBox(-1,-2,-1,3,3,2),PartPose.offset(3,-3,1));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(78,25).addBox(-2,-2,-1,3,3,2),PartPose.offset(-3,-3,1));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(89,25).addBox(-2,-2,0,4,4,5),PartPose.offsetAndRotation(0,15,9,0.2f,0,0));
        PartDefinition tailtip = tail.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(108,25).addBox(-1.5f,-1,0,3,3,4,new CubeDeformation(-0.05f,0,0)),PartPose.offsetAndRotation(0,0,4,0.3f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(0,39).addBox(-1,0,-1,3,4,3),PartPose.offset(3,18,-5));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(13,39).addBox(-1,-1.01f,-1,3,4,3,new CubeDeformation(-0.02f,-0.01f,-0.02f)),PartPose.offset(0,3,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(26,39).addBox(-1,0,-2,3,1,4),PartPose.offset(0,2,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(41,39).addBox(-1,0,-1,3,4,3),PartPose.offset(-3,18,-5));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(54,39).addBox(-1,-1.01f,-1,3,4,3,new CubeDeformation(-0.02f,-0.01f,-0.02f)),PartPose.offset(0,3,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(67,39).addBox(-1,0,-2,3,1,4),PartPose.offset(0,2,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(82,39).addBox(-1,0,-1,3,4,3),PartPose.offset(3,18,7));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(95,39).addBox(-1,-1.01f,-1.01f,3,4,3,new CubeDeformation(-0.04f,-0.01f,-0.01f)),PartPose.offset(0,3,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(108,39).addBox(-1,0,-2,3,1,4,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,2,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(0,47).addBox(-1,0,-1,3,4,3),PartPose.offset(-3,18,7));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(13,47).addBox(-1,-1.01f,-1.01f,3,4,3,new CubeDeformation(-0.04f,-0.01f,-0.01f)),PartPose.offset(0,3,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(26,47).addBox(-1,0,-2,3,1,4,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,2,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition musk_ox() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-8.01f,-7,-9,16,14,21,new CubeDeformation(-0.05f,0,0)),PartPose.offset(0,10,2));
        PartDefinition shoulders = root.addOrReplaceChild("shoulders",CubeListBuilder.create().texOffs(75,0).addBox(-8.01f,-7,-5,16,15,10,new CubeDeformation(-0.03f,0,0)),PartPose.offset(0,8,-6));
        PartDefinition skirt_l = root.addOrReplaceChild("skirt_l",CubeListBuilder.create().texOffs(0,36).addBox(-1,-2,-8,2,7,18),PartPose.offset(7,15,2));
        PartDefinition skirt_r = root.addOrReplaceChild("skirt_r",CubeListBuilder.create().texOffs(41,36).addBox(-1,-2,-8,2,7,18),PartPose.offset(-7,15,2));
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(82,36).addBox(-5,-5.01f,-4,10,10,7,new CubeDeformation(-0.02f,-0.01f,0)),PartPose.offset(0,10,-10));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,62).addBox(-5,-4,-4,10,8,7),PartPose.offset(0,0,-3));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(35,62).addBox(-4,-2,-4,8,5,5),PartPose.offset(0,2,-3));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(62,62).addBox(0,-1,-1,2,3,2),PartPose.offset(4,-1,1));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(71,62).addBox(-2,-1,-1,2,3,2),PartPose.offset(-4,-1,1));
        PartDefinition horn_l = head.addOrReplaceChild("horn_l",CubeListBuilder.create().texOffs(80,62).addBox(-0.01f,-0.99f,-1,5,3,3,new CubeDeformation(-0.01f,-0.01f,-0.02f)),PartPose.offset(1,-3,0));
        PartDefinition horn_r = head.addOrReplaceChild("horn_r",CubeListBuilder.create().texOffs(97,62).addBox(-4.99f,-0.99f,-1,5,3,3,new CubeDeformation(-0.01f,-0.01f,-0.02f)),PartPose.offset(-1,-3,0));
        PartDefinition curve_l = horn_l.addOrReplaceChild("curve_l",CubeListBuilder.create().texOffs(114,62).addBox(0,0,-1,2,4,2),PartPose.offsetAndRotation(4,1,0,0,0,-0.3f));
        PartDefinition curve_r = horn_r.addOrReplaceChild("curve_r",CubeListBuilder.create().texOffs(0,78).addBox(-2,0,-1,2,4,2),PartPose.offsetAndRotation(-4,1,0,0,0,0.3f));
        PartDefinition tip_l = curve_l.addOrReplaceChild("tip_l",CubeListBuilder.create().texOffs(9,78).addBox(0,-2,-1,3,2,2,new CubeDeformation(0,0,-0.05f)),PartPose.offsetAndRotation(1,3,0,0,0,-0.55f));
        PartDefinition tip_r = curve_r.addOrReplaceChild("tip_r",CubeListBuilder.create().texOffs(20,78).addBox(-3,-2,-1,3,2,2,new CubeDeformation(0,0,-0.05f)),PartPose.offsetAndRotation(-1,3,0,0,0,0.55f));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(31,78).addBox(-1,-1,0,3,4,3),PartPose.offset(0,13,12));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(44,78).addBox(-2.01f,0,-2,5,5,5,new CubeDeformation(-0.01f,0,0)),PartPose.offset(5,16,-7));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(65,78).addBox(-1,-1.01f,-1.01f,3,5,3,new CubeDeformation(-0.02f,-0.01f,-0.01f)),PartPose.offset(0,4,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(78,78).addBox(-1,0,-2,3,1,4),PartPose.offset(0,3,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(93,78).addBox(-2,0,-2,5,5,5),PartPose.offset(-5,16,-7));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(114,78).addBox(-1,-1.01f,-1.01f,3,5,3,new CubeDeformation(-0.02f,-0.01f,-0.01f)),PartPose.offset(0,4,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(0,89).addBox(-1,0,-2,3,1,4),PartPose.offset(0,3,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(15,89).addBox(-2.01f,0,-2.01f,5,5,5,new CubeDeformation(-0.01f,0,-0.01f)),PartPose.offset(5,16,9));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(36,89).addBox(-1,-1.01f,-1.02f,3,5,3,new CubeDeformation(-0.02f,-0.01f,-0.02f)),PartPose.offset(0,4,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(49,89).addBox(-1,0,-2,3,1,4),PartPose.offset(0,3,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(64,89).addBox(-2,0,-2.01f,5,5,5,new CubeDeformation(0,0,-0.01f)),PartPose.offset(-5,16,9));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(85,89).addBox(-1,-1.01f,-1.02f,3,5,3,new CubeDeformation(-0.02f,-0.01f,-0.02f)),PartPose.offset(0,4,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(98,89).addBox(-1,0,-2,3,1,4),PartPose.offset(0,3,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition lemming() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2.04f,-2.99f,-2.01f,4,4,6,new CubeDeformation(-0.08f,-0.01f,-0.01f)),PartPose.offset(0,21,1));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(21,0).addBox(-2,-2.01f,-2.01f,4,4,3,new CubeDeformation(-0.02f,-0.01f,-0.01f)),PartPose.offset(0,21,-2));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(36,0).addBox(-1,-1,-1,2,2,2),PartPose.offset(0,1,-2));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(45,0).addBox(0,-1,0,1,2,1),PartPose.offset(1,-2,0));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(50,0).addBox(-1,-1,0,1,2,1),PartPose.offset(-1,-2,0));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(55,0).addBox(-0.99f,-1,0,2,2,1,new CubeDeformation(-0.01f,0,0)),PartPose.offset(0,22,4));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(62,0).addBox(0,-0.01f,-0.01f,1,2,1,new CubeDeformation(-0.04f,-0.01f,-0.01f)),PartPose.offset(1,22,-1));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(67,0).addBox(0,-1.01f,-0.01f,1,2,1,new CubeDeformation(-0.06f,-0.03f,-0.03f)),PartPose.offset(0,1,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(72,0).addBox(0,0,-1,1,1,2),PartPose.offset(0,0,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(79,0).addBox(0,-0.01f,-0.01f,1,2,1,new CubeDeformation(-0.04f,-0.01f,-0.01f)),PartPose.offset(-1,22,-1));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(84,0).addBox(0,-1.01f,-0.01f,1,2,1,new CubeDeformation(-0.06f,-0.03f,-0.03f)),PartPose.offset(0,1,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(89,0).addBox(0.01f,0,-1,1,1,2,new CubeDeformation(-0.01f,0,0)),PartPose.offset(0,0,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(96,0).addBox(-0.02f,-0.01f,0.01f,1,2,1,new CubeDeformation(-0.06f,-0.01f,-0.01f)),PartPose.offset(1,22,2));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(101,0).addBox(-0.01f,-1.01f,-0.01f,1,2,1,new CubeDeformation(-0.09f,-0.01f,-0.01f)),PartPose.offset(0,1,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(106,0).addBox(0,0,-1,1,1,2,new CubeDeformation(-0.02f,0,0)),PartPose.offset(0,0,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(113,0).addBox(0.02f,-0.01f,0.01f,1,2,1,new CubeDeformation(-0.06f,-0.01f,-0.01f)),PartPose.offset(-1,22,2));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(118,0).addBox(0.01f,-1.01f,-0.01f,1,2,1,new CubeDeformation(-0.09f,-0.01f,-0.01f)),PartPose.offset(0,1,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(0,11).addBox(-0.01f,0,-1,1,1,2,new CubeDeformation(-0.01f,0,0)),PartPose.offset(0,0,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition wildebeest() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-5.01f,-4,-9.01f,10,9,18,new CubeDeformation(-0.03f,0,-0.01f)),PartPose.offset(0,9,1));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(57,0).addBox(-5.01f,-6,-5,10,11,8,new CubeDeformation(-0.01f,0,0)),PartPose.offset(0,8,-6));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(94,0).addBox(-4,-4,-3,8,6.9f,5),PartPose.offset(0,11,8));
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(0,28).addBox(-3,-5,-3,6,9,7),PartPose.offsetAndRotation(0,8,-9,0.25f,0,0));
        PartDefinition mane = neck.addOrReplaceChild("mane",CubeListBuilder.create().texOffs(27,28).addBox(-2,-4,-1,4,8,2),PartPose.offset(0,-2,2));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(40,28).addBox(-3,-3,-5,6,6,7,new CubeDeformation(-0.1f,0,0)),PartPose.offsetAndRotation(0,-4,-2,-0.25f,0,0));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(67,28).addBox(-2,-1,-4,4,4,5),PartPose.offset(0,1,-4));
        PartDefinition beard = head.addOrReplaceChild("beard",CubeListBuilder.create().texOffs(86,28).addBox(-1,0,-2,2,4,3),PartPose.offset(0,3,0));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(97,28).addBox(0,-2,-1,3,2,2,new CubeDeformation(0.13f,0,0)),PartPose.offset(3,-0.95f,0.95f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(108,28).addBox(-3,-2,-1,3,2,2,new CubeDeformation(0.13f,0,0)),PartPose.offset(-3,-0.95f,0.95f));
        PartDefinition horn_l = head.addOrReplaceChild("horn_l",CubeListBuilder.create().texOffs(0,45).addBox(0,-1,-1,4,2,2),PartPose.offsetAndRotation(2,-2,0,0,0,0.2f));
        PartDefinition horn_r = head.addOrReplaceChild("horn_r",CubeListBuilder.create().texOffs(13,45).addBox(-4,-1,-1,4,2,2),PartPose.offsetAndRotation(-2,-2,0,0,0,-0.2f));
        PartDefinition tip_l = horn_l.addOrReplaceChild("tip_l",CubeListBuilder.create().texOffs(26,45).addBox(0,-4,0,1,4,1,new CubeDeformation(0,0,-0.05f)),PartPose.offsetAndRotation(3,0,0.1f,0,0,0.3f));
        PartDefinition tip_r = horn_r.addOrReplaceChild("tip_r",CubeListBuilder.create().texOffs(31,45).addBox(-1,-4,0,1,4,1,new CubeDeformation(0,0,-0.05f)),PartPose.offsetAndRotation(-3,0,0.1f,0,0,-0.3f));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(36,45).addBox(-1,0,-1,2,7,2),PartPose.offsetAndRotation(0,9,10,0.3f,0,0));
        PartDefinition tailtip = tail.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(45,45).addBox(-1,0,-1,2,4,2,new CubeDeformation(-0.05f,0,-0.05f)),PartPose.offset(0,6,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(54,45).addBox(-0.99f,0,-1,3,7,3,new CubeDeformation(-0.01f,0,0)),PartPose.offset(3,13,-6));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(67,45).addBox(-0.99f,-1.01f,-1,2,6,2,new CubeDeformation(-0.03f,-0.01f,-0.02f)),PartPose.offset(0,6,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(76,45).addBox(-1,0,-2,2,1,3),PartPose.offset(0,4,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(87,45).addBox(-0.99f,0,-1,3,7,3,new CubeDeformation(-0.01f,0,0)),PartPose.offset(-3,13,-6));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(100,45).addBox(-0.99f,-1.01f,-1,2,6,2,new CubeDeformation(-0.03f,-0.01f,-0.02f)),PartPose.offset(0,6,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(109,45).addBox(-1,0,-2,2,1,3),PartPose.offset(0,4,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(0,56).addBox(-1.01f,0,-1,3,7,3,new CubeDeformation(-0.01f,0,0)),PartPose.offset(3,13,7.95f));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(13,56).addBox(-0.99f,-1.01f,-1.01f,2,6,2,new CubeDeformation(-0.05f,-0.01f,-0.01f)),PartPose.offset(0,6,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(22,56).addBox(-1,0,-2,2,1,3),PartPose.offset(0,4,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(33,56).addBox(-1,0,-1,3,7,3),PartPose.offset(-2.95f,13,7.95f));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(46,56).addBox(-0.99f,-1.01f,-1.01f,2,6,2,new CubeDeformation(-0.05f,-0.01f,-0.01f)),PartPose.offset(0,6,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(55,56).addBox(-1,0,-2,2,1,3),PartPose.offset(0,4,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition spotted_hyena() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-3.98f,-4,-7.01f,8,7,15,new CubeDeformation(-0.02f,0,-0.03f)),PartPose.offset(0,13,1));
        PartDefinition shoulders = root.addOrReplaceChild("shoulders",CubeListBuilder.create().texOffs(47,0).addBox(-5.01f,-5,-4,10,9,7,new CubeDeformation(-0.01f,0,0)),PartPose.offset(0,11,-5));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(82,0).addBox(-3,-3,-3.01f,6,5,5,new CubeDeformation(0,0,-0.01f)),PartPose.offset(0,15,7));
        PartDefinition mane = root.addOrReplaceChild("mane",CubeListBuilder.create().texOffs(0,23).addBox(-2,-2,-3,4,3,8),PartPose.offset(0,7,-4));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(25,23).addBox(-3,-3.01f,-4,6,7,7,new CubeDeformation(-0.02f,-0.01f,0)),PartPose.offset(0,10,-8));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(52,23).addBox(-3,-2,-4,6,4,5),PartPose.offset(0,2,-3));
        PartDefinition jaw = muzzle.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(75,23).addBox(-2,0,-3,4,2,4),PartPose.offset(0,2,-1));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(92,23).addBox(0,-3,-1,3,4,2),PartPose.offsetAndRotation(3,-3,-0.05f,0,0,0.3f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(103,23).addBox(-3,-3,-1,3,4,2),PartPose.offsetAndRotation(-3,-3,-0.05f,0,0,-0.3f));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(114,23).addBox(-1,-1,0,2,3,4),PartPose.offsetAndRotation(0,14,9,-0.4f,0,0));
        PartDefinition tailtip = tail.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(0,38).addBox(-0.95f,-1,0,3,3,3),PartPose.offsetAndRotation(0,0,3,-0.3f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(13,38).addBox(-0.99f,0,-1,3,6,3,new CubeDeformation(-0.01f,0,0)),PartPose.offset(3,15,-5));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(26,38).addBox(-0.99f,-1.01f,-1,2,5,2,new CubeDeformation(-0.03f,-0.01f,-0.02f)),PartPose.offset(0,5,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(35,38).addBox(-1,0,-2,2,1,3),PartPose.offset(0,3,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(46,38).addBox(-0.99f,0,-1,3,6,3,new CubeDeformation(-0.01f,0,0)),PartPose.offset(-3,15,-5));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(59,38).addBox(-0.99f,-1.01f,-1,2,5,2,new CubeDeformation(-0.03f,-0.01f,-0.02f)),PartPose.offset(0,5,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(68,38).addBox(-1,0,-2,2,1,3),PartPose.offset(0,3,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(79,38).addBox(-1,0,-1,3,5,3),PartPose.offset(3,15,7));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(92,38).addBox(-0.99f,-1.01f,-1.01f,2,6,2,new CubeDeformation(-0.03f,-0.01f,-0.01f)),PartPose.offset(0,4,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(101,38).addBox(-1,0,-2,2,1,3),PartPose.offset(0,4,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(112,38).addBox(-1,0,-1,3,5,3),PartPose.offset(-3,15,7));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(0,48).addBox(-0.99f,-1.01f,-1.01f,2,6,2,new CubeDeformation(-0.03f,-0.01f,-0.01f)),PartPose.offset(0,4,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(9,48).addBox(-1,0,-2,2,1,3),PartPose.offset(0,4,0));
        return LayerDefinition.create(mesh,128,128);
    }
}
