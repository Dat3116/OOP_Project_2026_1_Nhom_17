package map;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

final class DistantFlame {
    static final int PIVOT_X=60,PIVOT_Y=61;
    private static final int WIDTH=120,HEIGHT=68,FRAMES=20;
    private static final double TURN=2*Math.PI;
    private static final Color SOOT_ORANGE=new Color(163,60,27,112);
    private static final Color RIM=new Color(210,91,36,190);
    private static final Color ORANGE=new Color(224,102,36,131);
    private static final Color AMBER=new Color(248,156,59,220);
    private static final Color GOLD=new Color(250,202,100,240);
    private static final Color HOT=new Color(255,223,135,249);

    private record Tongue(double x,double foot,double width,double height,double lean,double phase,double intensity) {}
    private static final Tongue[] TONGUES={
        new Tongue(15,57,6,12,-3,.61,.40),
        new Tongue(25,56,10,24,-2,3.15,.67),
        new Tongue(52,55,10,32,-4,4.52,.83),
        new Tongue(62,54,13,46,2,1.32,1),
        new Tongue(72,55,7,34,3,5.19,.77),
        new Tongue(98,56,9,18,-2,2.06,.54),
        new Tongue(105,57,5,10,1,4.72,.40)
    };
    private static final BufferedImage[] ANIMATION=bakeFrames();

    private DistantFlame() {}

    static BufferedImage frame(double seconds,int source) {
        long tick=(long)((20+.7*source)*seconds+7.37*source);
        return ANIMATION[Math.floorMod(tick,FRAMES)];
    }

    private static BufferedImage[] bakeFrames() {
        var frames=new BufferedImage[FRAMES];
        BufferedImage core=paintCore();
        for(int i=0;i<frames.length;i++) {
            BufferedImage image=new BufferedImage(WIDTH,HEIGHT,BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g=image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            double cycle=TURN*i/frames.length;
            for(Tongue tongue:TONGUES) paintTongue(g,tongue,cycle);
            g.setComposite(AlphaComposite.SrcOver);
            g.drawImage(core,0,0,null);
            g.dispose();
            texture(image,0,PIVOT_Y);
            frames[i]=image;
        }
        return frames;
    }

    private static BufferedImage paintCore() {
        BufferedImage image=new BufferedImage(WIDTH,HEIGHT,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        for(Tongue tongue:TONGUES) {
            double foot=PIVOT_Y-1-tongue.phase*.15;
            double heat=tongue.intensity;
            g.setComposite(AlphaComposite.SrcOver.derive((float)heat));
            body(g,tongue.x,foot,tongue.width,5+7*heat,tongue.lean,RIM,SOOT_ORANGE);
            body(g,tongue.x+1,foot-1,tongue.width*.66,3+6*heat,tongue.lean*.5,GOLD,AMBER);
            body(g,tongue.x-1,foot-1,tongue.width*.32,2+3*heat,0,HOT,AMBER);
        }
        g.dispose();
        return image;
    }

    private static void paintTongue(Graphics2D g,Tongue tongue,double cycle) {
        double phase=cycle+tongue.phase;
        double height=tongue.height*(.94+.16*Math.sin(phase)+.06*Math.sin(2*phase+.6));
        double bend=tongue.lean+4.4*Math.sin(phase+.7)+1.1*Math.sin(3*phase);
        double brightness=tongue.intensity*(.86+.07*Math.sin(2*phase+.6)+.05*Math.sin(3*phase-1));
        g.setComposite(AlphaComposite.SrcOver.derive((float)brightness));
        body(g,tongue.x,tongue.foot,tongue.width,height,bend,RIM,SOOT_ORANGE);
        body(g,tongue.x-.7,tongue.foot,tongue.width*.76,height*.83,bend*.85,AMBER,ORANGE);
        body(g,tongue.x+1,tongue.foot,tongue.width*.41,height*.51,bend*.52,GOLD,ORANGE);

        double split=Math.max(0,Math.sin(2*phase-1.13));
        double side=tongue.lean<0?-1:1;
        g.setComposite(AlphaComposite.SrcOver.derive((float)(.69*split*tongue.intensity)));
        body(g,tongue.x+side*tongue.width*.32,tongue.foot-6,tongue.width*.39,
            height*(.29+.43*split),bend*.46+5*side,AMBER,ORANGE);
    }

    private static void body(Graphics2D g,double x,double foot,double width,double height,double bend,
                             Color hot,Color edge) {
        var shape=new Path2D.Double();
        shape.moveTo(x-width,foot);
        shape.curveTo(x-width*1.12,foot-height*.31,x+bend*.28-width*.28,foot-height*.52,
            x+bend,foot-height);
        shape.curveTo(x+bend+width*.28,foot-height*.60,x+bend*.30+width*1.17,foot-height*.35,
            x+width,foot);
        shape.closePath();
        g.setPaint(new GradientPaint((float)x,(float)foot,hot,(float)x,(float)(foot-height),edge));
        g.fill(shape);
    }

    private static void texture(BufferedImage image,int top,int bottom) {
        for(int y=top;y<bottom;y++) for(int x=0;x<WIDTH;x++) {
            int argb=image.getRGB(x,y);
            if((argb>>>24)==0) continue;
            double brush=Math.sin(.61*x+.36*y)*Math.sin(.24*x-.52*y)+.45*Math.sin(.17*x+.86*y);
            int tint=(int)Math.round(brush*9);
            int red=tint((argb>>16)&255,tint),green=tint((argb>>8)&255,tint);
            image.setRGB(x,y,(argb&0xff0000ff)|(red<<16)|(green<<8));
        }
    }

    private static int tint(int value,int amount) {
        return Math.max(0,Math.min(255,value+amount));
    }
}
