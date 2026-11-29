package dev.minemods.excavation;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.util.Comparator;
/** Diagram from the exact gameplay geometry. Not a screenshot and no copied textures. */
public final class GuidePreview {
    private static int px(int cx,int x,int z){return cx+(x+z-16)*3;}
    private static int py(int cy,int x,int y,int z){return cy+(x-z)*2+(8-y)*3;}
    private static int depth(NotchGeometry.Face f){var b=f.box();return b.x0()+b.x1()-b.z0()-b.z1()+b.y0()+b.y1();}
    private static void face(Graphics2D g,int cx,int cy,NotchGeometry.Face f){
        var b=f.box();int[][] v=switch(f.side()){
            case 1->new int[][]{{b.x0(),b.y0(),b.z0()},{b.x1(),b.y0(),b.z0()},{b.x1(),b.y0(),b.z1()},{b.x0(),b.y0(),b.z1()}};
            case 2->new int[][]{{b.x0(),b.y0(),b.z0()},{b.x1(),b.y0(),b.z0()},{b.x1(),b.y1(),b.z0()},{b.x0(),b.y1(),b.z0()}};
            case 5->new int[][]{{b.x0(),b.y0(),b.z0()},{b.x0(),b.y0(),b.z1()},{b.x0(),b.y1(),b.z1()},{b.x0(),b.y1(),b.z0()}};
            default->throw new IllegalArgumentException();};
        Polygon poly=new Polygon();for(var a:v)poly.addPoint(px(cx,a[0],a[2]),py(cy,a[0],a[1],a[2]));
        int c=(f.side()==1?173:f.side()==2?128:151)-(f.exterior()?0:38);
        g.setColor(new Color(c,Math.max(0,c-4),Math.max(0,c-12)));g.fillPolygon(poly);
        g.setColor(new Color(55,51,43,105));g.drawPolygon(poly);
    }
    private static void panel(Graphics2D g,int x,int y,String key,int label){
        g.setColor(new Color(222,212,190));g.fillRoundRect(x+3,y+3,122,122,8,8);
        var faces=new ArrayList<>(NotchGeometry.get(key).faces());
        faces.removeIf(f->f.side()!=1&&f.side()!=2&&f.side()!=5);
        faces.sort(Comparator.comparingInt(GuidePreview::depth));
        for(var f:faces)face(g,x+64,y+65,f);
        g.setColor(new Color(62,51,36));g.setFont(new Font("Dialog",Font.BOLD,14));g.drawString(Integer.toString(label),x+10,y+19);
    }
    public static void main(String[] args)throws Exception{
        BufferedImage image=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
        var key="000000";var normal=StrikePhysics.contact(1,1,7,5);
        panel(g,0,0,key,0);
        key=NotchGeometry.carveProgressive(key,2,5,9,2,41,normal,NotchGeometry.Fabric.ANGULAR,36);panel(g,128,0,key,1);
        key=NotchGeometry.carveProgressive(key,2,11,6,2,82,normal,NotchGeometry.Fabric.ANGULAR,72);panel(g,0,128,key,2);
        key=NotchGeometry.carveProgressive(key,5,8,9,2,123,normal,NotchGeometry.Fabric.ANGULAR,108);panel(g,128,128,key,3);
        g.dispose();File file=new File(args[0]);file.getParentFile().mkdirs();ImageIO.write(image,"png",file);
    }
}
