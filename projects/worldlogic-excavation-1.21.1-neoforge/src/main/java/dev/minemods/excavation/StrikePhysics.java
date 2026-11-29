package dev.minemods.excavation;
/** Bounded gameplay contact model. Not a real fracture-toughness law.
 * Core supplies material hardness, mining efficiency and incident J/m².
 * Work reserve and vanilla-derived cadence remain authoritative. */
public final class StrikePhysics {
    private StrikePhysics(){}
    public record Contact(double normalSpeedMps,double normalFraction,double penetrationScale,double shoulderScale){}
    private static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
    public static Contact contact(double cosine,double efficiency,double toolMohs,double rockMohs){
        double n=Double.isFinite(cosine)?clamp(Math.abs(cosine),.12,1):1;
        double e=Double.isFinite(efficiency)?clamp(efficiency,.25,1):1;
        double ratio=Double.isFinite(toolMohs)&&Double.isFinite(rockMohs)&&rockMohs>0?clamp(toolMohs/rockMohs,.5,1.5):1;
        return new Contact(4*Math.sqrt(e)*n,n,clamp((.55+.45*n)*Math.sqrt(e)*ratio,.35,1.35),clamp(1.25-.35*n,.9,1.25));
    }
}
