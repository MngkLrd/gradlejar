package dev.minemods.excavation;
/** Stable visual mineral clusters in local 3D cells. Not a second ore reserve.
 * New exposed cut faces intersect the same pattern; removed faces cannot retain minerals. */
final class InclusionPattern {
    private InclusionPattern(){}
    static boolean visible(int x,int y,int z,int seed){
        int h=(x/3)*73856093^(y/3)*19349663^(z/3)*83492791^seed;
        h^=h>>>16;h*=0x7feb352d;h^=h>>>15;
        return Math.floorMod(h,7)<2;
    }
}
