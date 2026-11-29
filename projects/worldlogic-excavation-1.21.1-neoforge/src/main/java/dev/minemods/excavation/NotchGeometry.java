package dev.minemods.excavation;
import java.util.*;
/** Same 16px voxel solid drives collision and visible boundary rectangles.
 * Face numbering deliberately matches DOWN, UP, NORTH, SOUTH, WEST, EAST. */
public final class NotchGeometry {
    // New stamps set bit 19; the previous 5-hex-digit stamps retain their exact old shape.
    public enum Fabric { DEFAULT, ANGULAR, SCALLOPED, LAMINATED, CRUMBLY, GLASSY, SOIL }
    public record Box(int x0,int y0,int z0,int x1,int y1,int z1){}
    public record Face(int side,Box box,boolean exterior){}
    public record Geometry(List<Box> boxes,List<Face> faces,int remaining){}
    private static final int LIMIT=128;
    private static final Map<String,Geometry> CACHE=new LinkedHashMap<>(16,.75f,true);
    private NotchGeometry(){}
    /** Six legacy face-depth hex digits followed by up to eight 5-digit localized cuts. */
    public static String legacy(int raw){return String.format(java.util.Locale.ROOT,"%06x",FractureMath.sanitize(raw));}
    public static boolean valid(String key){
        if(key==null||key.length()<6||key.length()>46||(key.length()-6)%5!=0)return false;
        for(int i=0;i<key.length();i++)if(Character.digit(key.charAt(i),16)<0)return false;
        for(int i=6;i<key.length();i+=5){
            int stamp=Integer.parseInt(key.substring(i,i+5),16);
            int depth=(stamp>>>11)&31,mode=(stamp>>>16)&7;
            if((stamp&7)>5||depth<1||depth>16||((stamp>>>19)==0?mode==0:mode>=Fabric.values().length))return false;
            if((stamp>>>19)==1&&mode==Fabric.SOIL.ordinal()&&((stamp&7)!=1||depth>15))return false;
        }
        return true;
    }
    public static Geometry get(int raw){return get(legacy(raw));}
    public static synchronized Geometry get(String key){
        if(!valid(key))throw new IllegalArgumentException("Invalid notch geometry");
        Geometry g=CACHE.get(key);if(g!=null)return g;
        boolean[] solid=solid(key);int remaining=0;
        for(boolean voxel:solid)if(voxel)remaining++;
        List<Box> boxes=pack(solid);
        List<Face> faces=new ArrayList<>();
        for(int side=0;side<6;side++)for(int plane=0;plane<16;plane++){
            boolean[] mask=new boolean[256];
            for(int v=0;v<16;v++)for(int u=0;u<16;u++){
                int x=side<2?u:side<4?u:plane;
                int y=side<2?plane:v;
                int z=side<2?v:side<4?plane:u;
                if(!at(solid,x,y,z))continue;
                int nx=x+(side==4?-1:side==5?1:0),ny=y+(side==0?-1:side==1?1:0),nz=z+(side==2?-1:side==3?1:0);
                mask[v*16+u]=!at(solid,nx,ny,nz);
            }
            final int face=side,p=plane;
            for(int v=0;v<16;v++)for(int u=0;u<16;u++)if(mask[v*16+u]){
                int u1=u+1,v1=v+1;
                while(u1<16&&mask[v*16+u1])u1++;
                rows:while(v1<16){for(int a=u;a<u1;a++)if(!mask[v1*16+a])break rows;v1++;}
                for(int b=v;b<v1;b++)for(int a=u;a<u1;a++)mask[b*16+a]=false;
                int boundary=p+((face&1)==1?1:0);
                Box b=face<2?new Box(u,boundary,v,u1,boundary,v1):face<4?new Box(u,v,boundary,u1,v1,boundary):new Box(boundary,v,u,boundary,v1,u1);
                faces.add(new Face(face,b,boundary==0||boundary==16));
            }
        }
        g=new Geometry(List.copyOf(boxes),List.copyOf(faces),remaining);
        CACHE.put(key,g);if(CACHE.size()>LIMIT)CACHE.remove(CACHE.keySet().iterator().next());
        return g;
    }
    static synchronized int cacheSize(){return CACHE.size();}
    private static boolean[] solid(String encoded){
        int key=Integer.parseInt(encoded.substring(0,6),16);
        boolean[] solid=new boolean[4096];
        for(int z=0;z<16;z++)for(int y=0;y<16;y++)for(int x=0;x<16;x++){
            boolean removed=cut(FractureMath.depth(key,0),x,z,y)||cut(FractureMath.depth(key,1),x,z,15-y)
                ||cut(FractureMath.depth(key,2),x,y,z)||cut(FractureMath.depth(key,3),x,y,15-z)
                ||cut(FractureMath.depth(key,4),z,y,x)||cut(FractureMath.depth(key,5),z,y,15-x);
            solid[index(x,y,z)]=!removed;
        }
        for(int i=6;i<encoded.length();i+=5){
            int stamp=Integer.parseInt(encoded.substring(i,i+5),16);
            int face=stamp&7,u=(stamp>>>3)&15,v=(stamp>>>7)&15,depth=(stamp>>>11)&31,radius=(stamp>>>16)&7;
            boolean modern=(stamp>>>19)==1;
            Fabric fabric=modern?Fabric.values()[radius]:Fabric.DEFAULT;
            if(fabric==Fabric.SOIL){
                for(int d=0;d<depth;d++)for(int a=0;a<16;a++)for(int b=0;b<16;b++)solid[column(1,a,b,d)]=false;
                continue;
            }
            if(modern)radius=3+Math.floorMod(stamp^(stamp>>>7),2);
            int spread=fabric==Fabric.LAMINATED?Math.min(8,radius+3):radius+1;
            for(int d=0;d<depth;d++)for(int a=Math.max(0,u-spread);a<=Math.min(15,u+spread);a++)for(int b=Math.max(0,v-spread);b<=Math.min(15,v+spread);b++){
                int dx=Math.abs(a-u),dy=Math.abs(b-v),r=Math.max(1,radius-(d*2/depth));
                int edge=((a*31+b*17+stamp)>>>1)&3;
                boolean remove=!modern?dx<=r&&dy<=r&&dx+dy<=r+1+(edge==0?1:0):switch(fabric){
                    case ANGULAR->dx<=r+1&&dy<=r&&dx+dy<=r+1+(edge==0?2:0);
                    case SCALLOPED->dx*dx+dy*dy<=r*r+edge;
                    case LAMINATED->face<2?dx<=r+2&&dy<=Math.max(1,r-1):dx<=r+3&&dy<=Math.max(0,r/2);
                    case CRUMBLY->dx<=r+1&&dy<=r+1&&dx+dy<=r+2+(edge==0?1:0);
                    case GLASSY->dx*dx+dy*dy<=r*r+1&&dx+dy<=r+1;
                    default->dx<=r&&dy<=r&&dx+dy<=r+1+(edge==0?1:0);
                };
                if((dx==0&&dy==0)||remove)solid[column(face,a,b,d)]=false;
            }
        }
        return solid;
    }
    private static int column(int face,int u,int v,int d){
        return switch(face){case 0->index(u,d,v);case 1->index(u,15-d,v);case 2->index(u,v,d);case 3->index(u,v,15-d);case 4->index(d,v,u);case 5->index(15-d,v,u);default->throw new IllegalArgumentException("face");};
    }
    public static String carve(String encoded,int face,int aimU,int aimV,int strength,int seed){
        return carve(encoded,face,aimU,aimV,strength,seed,StrikePhysics.contact(1,1,Double.NaN,Double.NaN));
    }
    public static String carve(String encoded,int face,int aimU,int aimV,int strength,int seed,StrikePhysics.Contact contact){
        return carve(encoded,face,aimU,aimV,strength,seed,contact,Fabric.DEFAULT);
    }
    public static String carve(String encoded,int face,int aimU,int aimV,int strength,int seed,StrikePhysics.Contact contact,Fabric fabric){
        if(!valid(encoded)||face<0||face>5||encoded.length()>=46)throw new IllegalArgumentException("Invalid carve");
        boolean[] voxels=solid(encoded);
        int u=Math.max(0,Math.min(15,aimU)),v=Math.max(0,Math.min(15,aimV));
        int hash=seed*0x9e3779b9;hash^=hash>>>16;
        // Exact first hit on each face; nearby uneven shoulders on repeated strikes.
        boolean prior=false;
        for(int i=6;i<encoded.length();i+=5)if((Integer.parseInt(encoded.substring(i,i+5),16)&7)==face)prior=true;
        int offset=prior?1+Math.floorMod(hash,2):0;
        int preferredU=Math.max(0,Math.min(15,u+((hash&1)==0?offset:-offset)));
        int preferredV=Math.max(0,Math.min(15,v+((hash&2)==0?offset:-offset)));
        int bestU=-1,bestV=-1,bestD=0,best=999;
        for(int a=0;a<16;a++)for(int b=0;b<16;b++){
            int d=0;while(d<14&&!voxels[column(face,a,b,d)])d++;
            if(d==14)continue;
            int score=(a-preferredU)*(a-preferredU)+(b-preferredV)*(b-preferredV);
            if(score<best){best=score;bestU=a;bestV=b;bestD=d;}
        }
        if(bestU<0)throw new IllegalStateException("No solid rock remaining");
        // Retain the last two texels on a one-sided bore; spread onto neighboring material instead.
        int depth=Math.min(14,bestD+Math.max(1,(int)Math.round((strength+1+Math.floorMod(hash>>>4,3))*contact.penetrationScale())));
        int radius=Math.max(1,Math.min(5,(int)Math.round((2+Math.floorMod(hash>>>8,3))*contact.shoulderScale())));
        int stamp=face|(bestU<<3)|(bestV<<7)|(depth<<11)|(radius<<16);
        if(fabric!=Fabric.DEFAULT&&fabric!=Fabric.SOIL)stamp=face|(bestU<<3)|(bestV<<7)|(depth<<11)|(fabric.ordinal()<<16)|(1<<19);
        return encoded+String.format(java.util.Locale.ROOT,"%05x",stamp);
    }
    /** Horizontal layers, top to bottom, even when struck from a side. Retains earlier legacy cuts. */
    public static String layer(String encoded,int work){
        if(!valid(encoded)||encoded.length()>=46)throw new IllegalArgumentException("Invalid layer");
        int prior=0;
        for(int i=6;i<encoded.length();i+=5){
            int stamp=Integer.parseInt(encoded.substring(i,i+5),16);
            if((stamp>>>19)==1&&((stamp>>>16)&7)==Fabric.SOIL.ordinal())prior=Math.max(prior,(stamp>>>11)&31);
        }
        int depth=Math.min(15,Math.max(prior+1,work*16/FractureMath.COMPLETE));
        int stamp=1|(depth<<11)|(Fabric.SOIL.ordinal()<<16)|(1<<19);
        return encoded+String.format(java.util.Locale.ROOT,"%05x",stamp);
    }
    private static boolean cut(int depth,int u,int v,int distance){
        if(depth==0||distance>=depth)return false;
        int radius=Math.max(1,Math.min(6,2+depth/3)-distance/3);
        int a=Math.abs(u-7),b=Math.abs(v-8);
        return a<=radius&&b<=radius&&a+b<=radius*2-1;
    }
    private static int index(int x,int y,int z){return (z*16+y)*16+x;}
    private static boolean at(boolean[] a,int x,int y,int z){return x>=0&&y>=0&&z>=0&&x<16&&y<16&&z<16&&a[index(x,y,z)];}
    private static List<Box> pack(boolean[] solid){
        boolean[] left=solid.clone();List<Box> boxes=new ArrayList<>();
        for(int z=0;z<16;z++)for(int y=0;y<16;y++)for(int x=0;x<16;x++)if(left[index(x,y,z)]){
            int x1=x+1,y1=y+1,z1=z+1;
            while(x1<16&&left[index(x1,y,z)])x1++;
            rows:while(y1<16){for(int a=x;a<x1;a++)if(!left[index(a,y1,z)])break rows;y1++;}
            layers:while(z1<16){for(int b=y;b<y1;b++)for(int a=x;a<x1;a++)if(!left[index(a,b,z1)])break layers;z1++;}
            for(int c=z;c<z1;c++)for(int b=y;b<y1;b++)for(int a=x;a<x1;a++)left[index(a,b,c)]=false;
            boxes.add(new Box(x,y,z,x1,y1,z1));
        }
        return boxes;
    }
}
