package dev.minemods.excavation;
/** Short mining arc, angles in degrees. Impact, recoil and return.
 * Rendering only: no energy, hit, damage, or animation-driven authority. */
public final class MiningMotion {
    private MiningMotion(){}
    public record Pose(float pitch,float yaw,float roll,float reach,float weight){}
    private static final float[][] KEYS={{0,-24,8,-9,0,0},{.22f,-105,-10,-20,-.10f,1},{.45f,35,3,7,.16f,1},{.64f,12,5,4,.04f,.85f},{1,-24,8,-9,0,0}};
    public static Pose sample(float phase){
        float p=Math.max(0,Math.min(1,phase));int i=0;while(i<KEYS.length-2&&p>KEYS[i+1][0])i++;
        float[] a=KEYS[i],b=KEYS[i+1];float t=(p-a[0])/(b[0]-a[0]);t=t*t*(3-2*t);
        return new Pose(lerp(a[1],b[1],t),lerp(a[2],b[2],t),lerp(a[3],b[3],t),lerp(a[4],b[4],t),lerp(a[5],b[5],t));
    }
    /** Support grip targets mirror the working arm. No inventory or gameplay mutation. */
    public static Pose support(Pose main){
        return new Pose(main.pitch()+13,main.yaw()+24,-main.roll()-12,main.reach()+.06f,main.weight());
    }
    private static float lerp(float a,float b,float t){return a+(b-a)*t;}
}
