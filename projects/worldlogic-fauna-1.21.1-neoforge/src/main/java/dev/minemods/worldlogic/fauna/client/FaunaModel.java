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
    private final boolean deer;
    private final ModelPart[] shins,legs;
    private final float[] gaitOffsets;
    private final ModelPart earL,earR;
    private final ModelPart tailMid,tailTip;
    private final ModelPart jaw;
    private final ModelPart neck;
    private final float pace,stepAmplitude,tailSwing;
    private final boolean squirrel;
    private final Map<String,ModelPart> rig;
    public static ModelLayerLocation layer(FaunaSpecies.Profile p) {
        return new ModelLayerLocation(ResourceLocation.parse(p.id()),"main");
    }
    public FaunaModel(ModelPart root,FaunaSpecies.Profile p) {
        this.root=root;
        deer=p==FaunaSpecies.RED_DEER;
        squirrel=p==FaunaSpecies.RED_SQUIRREL;
        neck=(deer||p==FaunaSpecies.BROWN_BEAR)?root.getChild("neck"):null;
        head=neck!=null?neck.getChild("head"):root.getChild("head");
        tail=root.getChild("tail");fl=root.getChild("fl");fr=root.getChild("fr");rl=root.getChild("rl");rr=root.getChild("rr");
        shins=new ModelPart[]{fl.getChild("fl_shin"),fr.getChild("fr_shin"),rl.getChild("rl_shin"),rr.getChild("rr_shin")};
        legs=new ModelPart[]{fl,fr,rl,rr};
        gaitOffsets=squirrel?new float[]{0,.38f,Mth.PI,Mth.PI+.38f}:new float[]{0,Mth.PI,Mth.PI,0};
        earL=head.getChild("ear_l");earR=head.getChild("ear_r");
        tailMid=p==FaunaSpecies.RED_SQUIRREL?tail.getChild("tailmid"):null;
        tailTip=tailMid!=null?tailMid.getChild("tailtip"):(p==FaunaSpecies.LYNX||p==FaunaSpecies.WILD_BOAR?tail.getChild("tailtip"):null);
        jaw=p==FaunaSpecies.BROWN_BEAR||p==FaunaSpecies.LYNX?head.getChild("muzzle").getChild("jaw"):p==FaunaSpecies.WILD_BOAR?head.getChild("jaw"):null;
        pace=switch(p.path()){case "red_deer" -> 1.15f;case "brown_bear" -> 0.78f;case "wild_boar" -> 1f;case "lynx" -> 1.25f;case "red_squirrel" -> 1.55f;default -> 1f;};
        stepAmplitude=switch(p.path()){case "red_deer" -> .72f;case "brown_bear" -> .48f;case "wild_boar" -> .53f;case "lynx" -> .67f;case "red_squirrel" -> .65f;default -> .6f;};
        tailSwing=switch(p.path()){case "red_deer" -> 0.1f;case "brown_bear" -> 0.05f;case "wild_boar" -> 0.3f;case "lynx" -> 0.16f;case "red_squirrel" -> 0.35f;default -> .1f;};
        var bones=new LinkedHashMap<String,ModelPart>();
        // Deer generic forage moves the long neck, not just its skull.
        bones.put("head",deer?neck:head);bones.put("skull",head);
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
    }
    public static LayerDefinition createLayer(FaunaSpecies.Profile p) {
        return switch(p.path()){case "red_deer" -> red_deer();case "brown_bear" -> brown_bear();case "wild_boar" -> wild_boar();case "lynx" -> lynx();case "red_squirrel" -> red_squirrel();default -> throw new IllegalArgumentException(p.id());};
    }
    public Map<String,ModelPart> animationRig(){return rig;}
    @Override public ModelPart root(){return root;}
    @Override public void setupAnim(WildSpeciesEntity animal,float limbSwing,float amount,float age,float yaw,float pitch){
        root.getAllParts().forEach(ModelPart::resetPose);
        if(deer){head.getChild("antler_l").visible=animal.hasAntlers();head.getChild("antler_r").visible=animal.hasAntlers();}
        head.yRot+=Mth.clamp(yaw,-65,65)*Mth.DEG_TO_RAD;
        head.xRot+=Mth.clamp(pitch,-35,35)*Mth.DEG_TO_RAD;
        // Native locomotion baseline only. Core applies all routine/action/idle layers after setupAnim.
        float phase=limbSwing*.6662f*pace;
        float a=Mth.clamp(amount,0,1)*stepAmplitude;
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
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-5,-4,-9,10,8,18),PartPose.offset(0,9,0));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(57,0).addBox(-5,-5,-4,10,10,7),PartPose.offset(0,8,-7));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(92,0).addBox(-4,-4,-3,8,8,7),PartPose.offset(0,9,7));
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(0,27).addBox(-3,-7,-3,6,9,6),PartPose.offsetAndRotation(0,8,-8,0.23f,0,0));
        PartDefinition throat = neck.addOrReplaceChild("throat",CubeListBuilder.create().texOffs(25,27).addBox(-2,-4,-2,4,7,3),PartPose.offset(0,-2,-2));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(40,27).addBox(-3,-3,-5,6,6,7),PartPose.offsetAndRotation(0,-6,-2,-0.23f,0,0));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(67,27).addBox(-2,-1,-4,4,3,5),PartPose.offset(0,0,-4));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(86,27).addBox(0,-4,-1,2,4,2),PartPose.offsetAndRotation(3,-2,1,0,0,0.7f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(95,27).addBox(-2,-4,-1,2,4,2),PartPose.offsetAndRotation(-3,-2,1,0,0,-0.7f));
        PartDefinition antler_l = head.addOrReplaceChild("antler_l",CubeListBuilder.create().texOffs(104,27).addBox(0,-6,-1,1,6,2),PartPose.offsetAndRotation(2,-3,1,0.15f,0,0.46f));
        PartDefinition antler_r = head.addOrReplaceChild("antler_r",CubeListBuilder.create().texOffs(111,27).addBox(-1,-6,-1,1,6,2),PartPose.offsetAndRotation(-2,-3,1,0.15f,0,-0.46f));
        PartDefinition tine_l = antler_l.addOrReplaceChild("tine_l",CubeListBuilder.create().texOffs(118,27).addBox(0,-4,0,1,4,1),PartPose.offsetAndRotation(0,-4,0,0.65f,0,-0.65f));
        PartDefinition tine_r = antler_r.addOrReplaceChild("tine_r",CubeListBuilder.create().texOffs(123,27).addBox(-1,-4,0,1,4,1),PartPose.offsetAndRotation(0,-4,0,0.65f,0,0.65f));
        PartDefinition fork_l = antler_l.addOrReplaceChild("fork_l",CubeListBuilder.create().texOffs(0,43).addBox(0,-4,0,1,4,1),PartPose.offsetAndRotation(0,-2,0,-0.65f,0,0.95f));
        PartDefinition fork_r = antler_r.addOrReplaceChild("fork_r",CubeListBuilder.create().texOffs(5,43).addBox(-1,-4,0,1,4,1),PartPose.offsetAndRotation(0,-2,0,-0.65f,0,-0.95f));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(10,43).addBox(-2,-1,0,4,3,4),PartPose.offsetAndRotation(0,9,11,-0.5f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(27,43).addBox(-1,0,-1,3,6,3),PartPose.offset(3,13,-7));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(40,43).addBox(-1,-1,-1,2,6,2),PartPose.offset(0,6,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(49,43).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,5,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(60,43).addBox(-1,0,-1,3,6,3),PartPose.offset(-3,13,-7));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(73,43).addBox(-1,-1,-1,2,6,2),PartPose.offset(0,6,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(82,43).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,5,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(93,43).addBox(-2,0,-2,4,6,4),PartPose.offset(3,13,7));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(110,43).addBox(-1,-1,-1,2,6,2),PartPose.offset(0,6,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(0,54).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,5,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(11,54).addBox(-2,0,-2,4,6,4),PartPose.offset(-3,13,7));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(28,54).addBox(-1,-1,-1,2,6,2),PartPose.offset(0,6,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(37,54).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,5,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition brown_bear() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-8,-6,-9,16,12,20),PartPose.offset(0,10,3));
        PartDefinition shoulders = root.addOrReplaceChild("shoulders",CubeListBuilder.create().texOffs(0,33).addBox(-9,-6,-7,18,12,13),PartPose.offset(0,8,-6));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(63,33).addBox(-7,-6,-4,14,11,7),PartPose.offset(0,11,10));
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(0,59).addBox(-6,-4,-4,12,8,7),PartPose.offset(0,9,-11));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(39,59).addBox(-5,-4,-5,10,9,8),PartPose.offset(0,-1,-3));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(76,59).addBox(-4,-2,-5,8,5,6),PartPose.offset(0,2,-4));
        PartDefinition jaw = muzzle.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(105,59).addBox(-3,0,-3,6,2,4),PartPose.offset(0,2,-1));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(0,77).addBox(-2,-3,-1,4,4,3),PartPose.offset(4,-4,0));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(15,77).addBox(-2,-3,-1,4,4,3),PartPose.offset(-4,-4,0));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(30,77).addBox(-2,-1,0,4,4,3),PartPose.offset(0,9,13));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(45,77).addBox(-3,0,-3,6,6,7),PartPose.offset(6,14,-7));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(72,77).addBox(-2,-1,-2,5,5,5),PartPose.offset(0,6,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(93,77).addBox(-2,-1,-3,5,1,6),PartPose.offset(0,4,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(0,91).addBox(-3,0,-3,6,6,7),PartPose.offset(-6,14,-7));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(27,91).addBox(-2,-1,-2,5,5,5),PartPose.offset(0,6,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(48,91).addBox(-2,-1,-3,5,1,6),PartPose.offset(0,4,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(71,91).addBox(-3,0,-4,7,5,8),PartPose.offset(6,14,9));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(102,91).addBox(-2,-1,-2,5,6,5),PartPose.offset(0,5,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(0,105).addBox(-2,-1,-3,5,1,6),PartPose.offset(0,5,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(23,105).addBox(-3,0,-4,7,5,8),PartPose.offset(-6,14,9));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(54,105).addBox(-2,-1,-2,5,6,5),PartPose.offset(0,5,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(75,105).addBox(-2,-1,-3,5,1,6),PartPose.offset(0,5,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition wild_boar() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-6,-5,-8,12,10,18),PartPose.offset(0,12,2));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(61,0).addBox(-6,-6,-5,12,12,10),PartPose.offset(0,11,-6));
        PartDefinition mane = root.addOrReplaceChild("mane",CubeListBuilder.create().texOffs(0,29).addBox(-3,-3,-5,6,4,13),PartPose.offset(0,6,-5));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(39,29).addBox(-5,-5,-4,10,9,5),PartPose.offset(0,13,9));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(70,29).addBox(-5,-5,-5,10,9,8),PartPose.offsetAndRotation(0,13,-10,0.12f,0,0));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(0,47).addBox(-3,-2,-6,6,5,7),PartPose.offset(0,1,-5));
        PartDefinition jaw = head.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(27,47).addBox(-3,0,-6,6,2,6),PartPose.offset(0,3,-4));
        PartDefinition tusk_l = muzzle.addOrReplaceChild("tusk_l",CubeListBuilder.create().texOffs(52,47).addBox(0,-3,-1,1,4,2),PartPose.offsetAndRotation(3,1,-4,0,0,0.25f));
        PartDefinition tusk_r = muzzle.addOrReplaceChild("tusk_r",CubeListBuilder.create().texOffs(59,47).addBox(-1,-3,-1,1,4,2),PartPose.offsetAndRotation(-3,1,-4,0,0,-0.25f));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(66,47).addBox(-1,-4,-1,3,5,2),PartPose.offsetAndRotation(4,-4,1,0,0,0.4f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(77,47).addBox(-2,-4,-1,3,5,2),PartPose.offsetAndRotation(-4,-4,1,0,0,-0.4f));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(88,47).addBox(-1,-1,0,2,2,4),PartPose.offsetAndRotation(0,10,11,0.35f,0,0));
        PartDefinition tailtip = tail.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(101,47).addBox(-1,-1,0,2,2,3),PartPose.offsetAndRotation(0,0,3,0.5f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(112,47).addBox(-2,0,-2,4,4,4),PartPose.offset(4,17,-6));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(0,60).addBox(-1,-1,-1,3,4,3),PartPose.offset(0,4,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(13,60).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,3,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(28,60).addBox(-2,0,-2,4,4,4),PartPose.offset(-4,17,-6));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(45,60).addBox(-1,-1,-1,3,4,3),PartPose.offset(0,4,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(58,60).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,3,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(73,60).addBox(-2,0,-2,4,4,4),PartPose.offset(4,17,7));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(90,60).addBox(-1,-1,-1,3,4,3),PartPose.offset(0,4,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(103,60).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,3,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(0,69).addBox(-2,0,-2,4,4,4),PartPose.offset(-4,17,7));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(17,69).addBox(-1,-1,-1,3,4,3),PartPose.offset(0,4,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(30,69).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,3,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition lynx() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-4,-4,-7,8,8,15),PartPose.offset(0,12,1));
        PartDefinition shoulder = root.addOrReplaceChild("shoulder",CubeListBuilder.create().texOffs(47,0).addBox(-5,-4,-4,10,8,7),PartPose.offset(0,12,-5));
        PartDefinition rump = root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(82,0).addBox(-4,-4,-3,8,7,5),PartPose.offset(0,12,7));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,24).addBox(-4,-3,-4,8,7,7),PartPose.offset(0,10,-8));
        PartDefinition ruff_l = head.addOrReplaceChild("ruff_l",CubeListBuilder.create().texOffs(31,24).addBox(0,-1,-2,2,5,5),PartPose.offsetAndRotation(3,1,1,0,0,-0.22f));
        PartDefinition ruff_r = head.addOrReplaceChild("ruff_r",CubeListBuilder.create().texOffs(46,24).addBox(-2,-1,-2,2,5,5),PartPose.offsetAndRotation(-3,1,1,0,0,0.22f));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(61,24).addBox(-3,-1,-3,6,3,4),PartPose.offset(0,1,-4));
        PartDefinition jaw = muzzle.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(82,24).addBox(-2,0,-2,4,1,3),PartPose.offset(0,2,-1));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(97,24).addBox(-1,-3,-1,3,4,2),PartPose.offset(3,-3,0));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(108,24).addBox(-2,-3,-1,3,4,2),PartPose.offset(-3,-3,0));
        PartDefinition tuft_l = ear_l.addOrReplaceChild("tuft_l",CubeListBuilder.create().texOffs(119,24).addBox(0,-3,0,1,3,1),PartPose.offset(1,-3,0));
        PartDefinition tuft_r = ear_r.addOrReplaceChild("tuft_r",CubeListBuilder.create().texOffs(124,24).addBox(-1,-3,0,1,3,1),PartPose.offset(-1,-3,0));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(0,39).addBox(-2,-1,0,4,4,4),PartPose.offsetAndRotation(0,10,9,0.35f,0,0));
        PartDefinition tailtip = tail.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(17,39).addBox(-1,-1,0,2,3,2),PartPose.offsetAndRotation(0,1,3,-0.2f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(26,39).addBox(-1,0,-1,3,5,3),PartPose.offset(3,15,-5));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(39,39).addBox(-1,-1,-1,3,5,3),PartPose.offset(0,5,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(52,39).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,4,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(67,39).addBox(-1,0,-1,3,5,3),PartPose.offset(-3,15,-5));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(80,39).addBox(-1,-1,-1,3,5,3),PartPose.offset(0,5,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(93,39).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,4,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(108,39).addBox(-2,0,-2,4,5,4),PartPose.offset(3,15,6));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(0,49).addBox(-1,-1,-1,3,5,3),PartPose.offset(0,5,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(13,49).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,4,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(28,49).addBox(-2,0,-2,4,5,4),PartPose.offset(-3,15,6));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(45,49).addBox(-1,-1,-1,3,5,3),PartPose.offset(0,5,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(58,49).addBox(-1,-1,-2,3,1,4),PartPose.offset(0,4,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition red_squirrel() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2,-3,-3,4,5,7),PartPose.offset(0,19,1));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(23,0).addBox(-2,-3,-2,4,5,4),PartPose.offset(0,19,-2));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(40,0).addBox(-2,-2,-3,4,4,4),PartPose.offset(0,17,-3));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(57,0).addBox(-1,-1,-2,2,2,3),PartPose.offset(0,1,-2));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(68,0).addBox(0,-3,-1,1,3,2),PartPose.offset(1,-2,0));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(75,0).addBox(-1,-3,-1,1,3,2),PartPose.offset(-1,-2,0));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(82,0).addBox(-2,-2,0,4,5,5),PartPose.offsetAndRotation(0,18,4,0.90f,0,0));
        PartDefinition tailmid = tail.addOrReplaceChild("tailmid",CubeListBuilder.create().texOffs(101,0).addBox(-2,-3,0,4,6,6),PartPose.offsetAndRotation(0,-1,4,0.25f,0,0));
        PartDefinition tailtip = tailmid.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(0,13).addBox(-1,-2,0,3,4,4),PartPose.offsetAndRotation(0,-1,5,-0.65f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(15,13).addBox(-1,0,-1,2,2,2),PartPose.offset(1,21,-1));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin",CubeListBuilder.create().texOffs(24,13).addBox(-1,-1,-1,2,2,2),PartPose.offset(0,2,0));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw",CubeListBuilder.create().texOffs(33,13).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,1,0));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(44,13).addBox(-1,0,-1,2,2,2),PartPose.offset(-1,21,-1));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin",CubeListBuilder.create().texOffs(53,13).addBox(-1,-1,-1,2,2,2),PartPose.offset(0,2,0));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw",CubeListBuilder.create().texOffs(62,13).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,1,0));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(73,13).addBox(-1,0,-1,3,2,3),PartPose.offset(1,20,3));
        PartDefinition rl_shin = rl.addOrReplaceChild("rl_shin",CubeListBuilder.create().texOffs(86,13).addBox(-1,-1,-1,2,3,2),PartPose.offset(0,2,1));
        PartDefinition rl_paw = rl_shin.addOrReplaceChild("rl_paw",CubeListBuilder.create().texOffs(95,13).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,2,0));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(106,13).addBox(-1,0,-1,3,2,3),PartPose.offset(-1,20,3));
        PartDefinition rr_shin = rr.addOrReplaceChild("rr_shin",CubeListBuilder.create().texOffs(119,13).addBox(-1,-1,-1,2,3,2),PartPose.offset(0,2,1));
        PartDefinition rr_paw = rr_shin.addOrReplaceChild("rr_paw",CubeListBuilder.create().texOffs(0,22).addBox(-1,-1,-2,2,1,3),PartPose.offset(0,2,0));
        return LayerDefinition.create(mesh,128,128);
    }
}
