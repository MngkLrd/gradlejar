package dev.minemods.worldlogic.fauna.client;

import dev.minemods.worldlogic.fauna.api.FaunaEyePolicy;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** Verify the actual texture rather than merely the existence of geometry. */
public final class FaunaEyeTextureTest {
    private static int count(BufferedImage image,int x,int y,int w,int h,int rgb) {
        int n=0;
        for(int j=y;j<y+h;j++)for(int i=x;i<x+w;i++)
            if(image.getRGB(i,j)==(0xff000000|rgb))n++;
        return n;
    }
    private static void verify(String name,int u,int v,int w,int h,int d,int rgb,int a,int front,int b) throws IOException {
        var profile=FaunaSpecies.find(FaunaSpecies.NAMESPACE+":"+name).orElseThrow();
        boolean lateral=FaunaEyePolicy.placement(profile)==FaunaEyePolicy.Placement.LATERAL;
        if(lateral?(front!=0||a<1||b<1):(front!=2||a!=0||b!=0))
            throw new AssertionError("policy/fixture mismatch: "+name);
        try(var stream=FaunaEyeTextureTest.class.getResourceAsStream("/assets/worldlogic_fauna/textures/entity/"+name+".png")) {
            if(stream==null)throw new AssertionError("missing atlas: "+name);
            var image=ImageIO.read(stream);
            if(image==null||image.getWidth()!=128||image.getHeight()!=128)throw new AssertionError("atlas dimensions: "+name);
            if(name.equals("saiga")){
                var pixels=new java.util.ArrayList<String>();
                for(int y=v+d;y<v+d+h;y++)for(int x=u+d;x<u+d+w;x++)
                    if(image.getRGB(x,y)==(0xff000000|rgb))pixels.add(x+","+y);
                System.out.println("SAIGA_EYE_PIXELS="+pixels);
            }
            if(count(image,u,v+d,d,h,rgb)!=a||count(image,u+d,v+d,w,h,rgb)!=front||count(image,u+d+w,v+d,d,h,rgb)!=b)
                throw new AssertionError("duplicate or missing pupil: "+name);
        }
    }
    public static void main(String[] args) throws IOException {
        verify("red_deer",40,27,6,6,7,0x231e1a,0,2,0);
        verify("brown_bear",39,59,10,9,8,0x231e1b,3,0,3);
        verify("wild_boar",70,29,10,9,8,0x211e1a,0,2,0);
        verify("lynx",0,24,8,7,7,0x2c2722,0,2,0);
        verify("red_squirrel",40,0,4,4,4,0x2c221e,0,2,0);
        verify("moose",75,35,8,8,7,0x231d1b,1,0,1);
        verify("european_bison",39,65,10,9,8,0x231d19,1,0,1);
        verify("african_wild_dog",0,24,6,6,6,0x211f1d,0,2,0);
        verify("reindeer",25,29,6,6,7,0x292722,0,2,0);
        verify("saiga",83,0,4,5,5,0x302a24,0,2,0);
        verify("snow_leopard",0,26,8,7,7,0x2e2b30,0,2,0);
        verify("badger",72,0,6,5,6,0x252122,0,2,0);
        verify("wolverine",0,25,8,6,7,0x221d19,0,2,0);
        verify("musk_ox",0,62,10,8,7,0x241f1a,1,0,1);
        verify("lemming",21,0,4,4,3,0x30251e,0,2,0);
        verify("wildebeest",40,28,6,6,7,0x26231f,0,2,0);
        verify("spotted_hyena",25,23,6,7,7,0x29241f,0,2,0);
        System.out.println("FAUNA_EYE_TEXTURE_PASSED");
    }
}
