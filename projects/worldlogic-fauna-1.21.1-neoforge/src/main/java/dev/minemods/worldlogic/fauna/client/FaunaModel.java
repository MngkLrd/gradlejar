package dev.minemods.worldlogic.fauna.client;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import dev.minemods.worldlogic.fauna.entity.WildSpeciesEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Species-specific body plans, UVs and articulated motion. No server state is changed here. */
public final class FaunaModel extends HierarchicalModel<WildSpeciesEntity> {
    private final ModelPart root,head,tail,fl,fr,rl,rr;
    private final boolean deer;
    private final ModelPart neck;
    private final float pace,tailSwing;
    public static ModelLayerLocation layer(FaunaSpecies.Profile p) {
        return new ModelLayerLocation(ResourceLocation.parse(p.id()),"main");
    }
    public FaunaModel(ModelPart root,FaunaSpecies.Profile p) {
        this.root=root;
        deer=p==FaunaSpecies.RED_DEER;
        neck=deer?root.getChild("neck"):null;
        head=deer?neck.getChild("head"):root.getChild("head");
        tail=root.getChild("tail");fl=root.getChild("fl");fr=root.getChild("fr");rl=root.getChild("rl");rr=root.getChild("rr");
        pace=switch(p.path()){case "red_deer" -> 1.15f;case "brown_bear" -> 0.78f;case "wild_boar" -> 1f;case "lynx" -> 1.25f;case "red_squirrel" -> 1.55f;default -> 1f;};
        tailSwing=switch(p.path()){case "red_deer" -> 0.1f;case "brown_bear" -> 0.05f;case "wild_boar" -> 0.3f;case "lynx" -> 0.16f;case "red_squirrel" -> 0.35f;default -> .1f;};
    }
    public static LayerDefinition createLayer(FaunaSpecies.Profile p) {
        return switch(p.path()){case "red_deer" -> red_deer();case "brown_bear" -> brown_bear();case "wild_boar" -> wild_boar();case "lynx" -> lynx();case "red_squirrel" -> red_squirrel();default -> throw new IllegalArgumentException(p.id());};
    }
    @Override public ModelPart root(){return root;}
    @Override public void setupAnim(WildSpeciesEntity animal,float limbSwing,float amount,float age,float yaw,float pitch){
        root.getAllParts().forEach(ModelPart::resetPose);
        if(deer){head.getChild("antler_l").visible=animal.hasAntlers();head.getChild("antler_r").visible=animal.hasAntlers();}
        head.yRot+=Mth.clamp(yaw,-65,65)*Mth.DEG_TO_RAD;
        head.xRot+=Mth.clamp(pitch,-35,35)*Mth.DEG_TO_RAD;
        float phase=limbSwing*.6662f*pace;
        float a=Math.min(1,amount)*.9f;
        fl.xRot+=Mth.cos(phase)*a;rr.xRot+=Mth.cos(phase)*a;
        fr.xRot+=Mth.cos(phase+Mth.PI)*a;rl.xRot+=Mth.cos(phase+Mth.PI)*a;
        tail.yRot+=Mth.sin(age*.12f)*tailSwing;
        head.xRot-=Mth.sin(attackTime*Mth.PI)*.35f;
        // Core only signals a stationary rest/forage pose. Keep feet grounded and geometry connected.
        float still=1-Mth.clamp(amount*4,0,1);
        if(animal.restingPose()){
            head.xRot+=.20f*still;
            head.yRot*=1-.65f*still;
            tail.yRot*=1-.85f*still;
            fl.xRot*=1-still;fr.xRot*=1-still;rl.xRot*=1-still;rr.xRot*=1-still;
        }else if(animal.foragingPose()){
            if(neck!=null)neck.xRot+=.85f*still;
            head.xRot+=(deer?.35f:.32f)*still+Mth.sin(age*.25f)*.08f*still;
            tail.yRot*=1-.5f*still;
        }
    }
    private static LayerDefinition red_deer() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-5,-4,-10,10,8,19),PartPose.offset(0,10,1));
        PartDefinition chest = root.addOrReplaceChild("chest",CubeListBuilder.create().texOffs(59,0).addBox(-5,-5,-4,10,9,7),PartPose.offset(0,10,-7));
        PartDefinition neck = root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(94,0).addBox(-3,-7,-3,6,9,6),PartPose.offsetAndRotation(0,8,-8,-0.35f,0,0));
        PartDefinition head = neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,28).addBox(-3,-3,-5,6,6,7),PartPose.offset(0,-6,-2));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(27,28).addBox(-2,0,-4,4,3,5),PartPose.offset(0,0,-4));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(46,28).addBox(0,-4,-1,2,4,2),PartPose.offsetAndRotation(3,-2,0,0,0,0.65f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(55,28).addBox(-2,-4,-1,2,4,2),PartPose.offsetAndRotation(-3,-2,0,0,0,-0.65f));
        PartDefinition antler_l = head.addOrReplaceChild("antler_l",CubeListBuilder.create().texOffs(64,28).addBox(0,-6,-1,1,6,2),PartPose.offsetAndRotation(2,-3,1,0.15f,0,0.3f));
        PartDefinition antler_r = head.addOrReplaceChild("antler_r",CubeListBuilder.create().texOffs(71,28).addBox(-1,-6,-1,1,6,2),PartPose.offsetAndRotation(-2,-3,1,0.15f,0,-0.3f));
        PartDefinition tine_l = antler_l.addOrReplaceChild("tine_l",CubeListBuilder.create().texOffs(78,28).addBox(0,-4,0,1,4,1),PartPose.offsetAndRotation(0,-4,0,0.65f,0,-0.55f));
        PartDefinition tine_r = antler_r.addOrReplaceChild("tine_r",CubeListBuilder.create().texOffs(83,28).addBox(-1,-4,0,1,4,1),PartPose.offsetAndRotation(0,-4,0,0.65f,0,0.55f));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(88,28).addBox(-2,-1,0,4,3,4),PartPose.offsetAndRotation(0,8,10,-0.5f,0,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(105,28).addBox(-1,0,-2,3,11,3),PartPose.offset(3,13,-6));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(0,43).addBox(-2,0,-2,3,11,3),PartPose.offset(-3,13,-6));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(13,43).addBox(-2,0,-2,4,11,4),PartPose.offset(3,13,7));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(30,43).addBox(-2,0,-2,4,11,4),PartPose.offset(-3,13,7));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition brown_bear() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-8,-7,-11,16,13,23),PartPose.offset(0,11,2));
        PartDefinition shoulders = root.addOrReplaceChild("shoulders",CubeListBuilder.create().texOffs(0,37).addBox(-8,-6,-7,16,10,12),PartPose.offset(0,8,-6));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(57,37).addBox(-5,-4,-5,10,9,8),PartPose.offset(0,8,-13));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(94,37).addBox(-4,-2,-5,8,5,6),PartPose.offset(0,2,-4));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(0,60).addBox(-2,-3,-1,4,4,3),PartPose.offset(4,-4,0));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(15,60).addBox(-2,-3,-1,4,4,3),PartPose.offset(-4,-4,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(30,60).addBox(-3,0,-4,6,9,7),PartPose.offset(5,15,-6));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(57,60).addBox(-3,0,-4,6,9,7),PartPose.offset(-5,15,-6));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(84,60).addBox(-4,0,-3,7,9,7),PartPose.offset(5,15,9));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(0,77).addBox(-3,0,-3,7,9,7),PartPose.offset(-5,15,9));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(29,77).addBox(-2,-1,0,4,4,3),PartPose.offset(0,8,13));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition wild_boar() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-6,-6,-9,12,11,20),PartPose.offset(0,12,1));
        PartDefinition mane = root.addOrReplaceChild("mane",CubeListBuilder.create().texOffs(65,0).addBox(-3,-3,-6,6,4,13),PartPose.offset(0,7,-4));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,32).addBox(-5,-5,-5,10,9,8),PartPose.offsetAndRotation(0,13,-10,0.12f,0,0));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(37,32).addBox(-3,-2,-6,6,5,7),PartPose.offset(0,1,-5));
        PartDefinition tusk_l = muzzle.addOrReplaceChild("tusk_l",CubeListBuilder.create().texOffs(64,32).addBox(0,-3,-1,1,4,2),PartPose.offsetAndRotation(3,1,-4,0,0,0.25f));
        PartDefinition tusk_r = muzzle.addOrReplaceChild("tusk_r",CubeListBuilder.create().texOffs(71,32).addBox(-1,-3,-1,1,4,2),PartPose.offsetAndRotation(-3,1,-4,0,0,-0.25f));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(78,32).addBox(-1,-4,-1,3,5,2),PartPose.offsetAndRotation(4,-4,1,0,0,0.4f));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(89,32).addBox(-2,-4,-1,3,5,2),PartPose.offsetAndRotation(-4,-4,1,0,0,-0.4f));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(100,32).addBox(-2,0,-2,4,7,4),PartPose.offset(4,17,-6));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(0,50).addBox(-2,0,-2,4,7,4),PartPose.offset(-4,17,-6));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(17,50).addBox(-2,0,-2,4,7,4),PartPose.offset(4,17,7));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(34,50).addBox(-2,0,-2,4,7,4),PartPose.offset(-4,17,7));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(51,50).addBox(-1,-1,0,2,2,5),PartPose.offsetAndRotation(0,10,11,0.35f,0,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition lynx() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-4,-4,-8,8,7,16),PartPose.offset(0,13,1));
        PartDefinition ruff = root.addOrReplaceChild("ruff",CubeListBuilder.create().texOffs(49,0).addBox(-5,-4,-4,10,8,6),PartPose.offset(0,12,-6));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(82,0).addBox(-4,-3,-4,8,7,7),PartPose.offset(0,10,-8));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(0,24).addBox(-3,-1,-3,6,3,4),PartPose.offset(0,1,-4));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(21,24).addBox(-1,-3,-1,3,4,2),PartPose.offset(3,-3,0));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(32,24).addBox(-2,-3,-1,3,4,2),PartPose.offset(-3,-3,0));
        PartDefinition tuft_l = ear_l.addOrReplaceChild("tuft_l",CubeListBuilder.create().texOffs(43,24).addBox(0,-3,0,1,3,1),PartPose.offset(1,-3,0));
        PartDefinition tuft_r = ear_r.addOrReplaceChild("tuft_r",CubeListBuilder.create().texOffs(48,24).addBox(-1,-3,0,1,3,1),PartPose.offset(-1,-3,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(53,24).addBox(-2,0,-2,3,8,4),PartPose.offset(3,16,-5));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(68,24).addBox(-1,0,-2,3,8,4),PartPose.offset(-3,16,-5));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(83,24).addBox(-2,0,-2,4,8,4),PartPose.offset(3,16,6));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(100,24).addBox(-2,0,-2,4,8,4),PartPose.offset(-3,16,6));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(0,37).addBox(-2,-1,0,4,4,5),PartPose.offsetAndRotation(0,11,9,0.35f,0,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static LayerDefinition red_squirrel() {
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition root=mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2,-3,-3,4,5,7),PartPose.offset(0,20,1));
        PartDefinition head = root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(23,0).addBox(-2,-2,-3,4,4,4),PartPose.offset(0,18,-3));
        PartDefinition muzzle = head.addOrReplaceChild("muzzle",CubeListBuilder.create().texOffs(40,0).addBox(-1,-1,-2,2,2,3),PartPose.offset(0,1,-2));
        PartDefinition ear_l = head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(51,0).addBox(0,-3,-1,1,3,2),PartPose.offset(1,-2,0));
        PartDefinition ear_r = head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(58,0).addBox(-1,-3,-1,1,3,2),PartPose.offset(-1,-2,0));
        PartDefinition fl = root.addOrReplaceChild("fl",CubeListBuilder.create().texOffs(65,0).addBox(0,0,-1,1,2,2),PartPose.offset(1,22,-1));
        PartDefinition fr = root.addOrReplaceChild("fr",CubeListBuilder.create().texOffs(72,0).addBox(-1,0,-1,1,2,2),PartPose.offset(-1,22,-1));
        PartDefinition rl = root.addOrReplaceChild("rl",CubeListBuilder.create().texOffs(79,0).addBox(0,0,-1,2,3,3),PartPose.offset(1,21,3));
        PartDefinition rr = root.addOrReplaceChild("rr",CubeListBuilder.create().texOffs(90,0).addBox(-2,0,-1,2,3,3),PartPose.offset(-1,21,3));
        PartDefinition tail = root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(101,0).addBox(-2,-2,0,4,5,6),PartPose.offsetAndRotation(0,19,4,-0.7f,0,0));
        PartDefinition tailtip = tail.addOrReplaceChild("tailtip",CubeListBuilder.create().texOffs(0,13).addBox(-2,-3,0,4,6,6),PartPose.offsetAndRotation(0,-1,5,-0.6f,0,0));
        return LayerDefinition.create(mesh,128,128);
    }
}
