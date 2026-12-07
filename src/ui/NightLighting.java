package ui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import map.GameMap;

/** Cached light masks for the evening battlefield. Coordinates stay in logical screen space. */
public final class NightLighting {
    private static final int STEPS=64, SIZE=64;
    private static final Color HEADLAMP=new Color(255,229,164,217);
    private static final Color NAV_RED=new Color(253,96,82,223);
    private static final Color NAV_GREEN=new Color(130,247,156,223);
    private static final Color[] NIGHT=new Color[STEPS+1], DUSK=new Color[STEPS+1];
    static {
        for(int i=0;i<=STEPS;i++) {
            NIGHT[i]=new Color(9,17,38,i*109/STEPS);
            DUSK[i]=new Color(150,77,34,(int)(22*Math.sin(Math.PI*i/STEPS)));
        }
    }

    private static final class Masks {
        static final BufferedImage WARM=mask(new Color(255,204,130),false);
        static final BufferedImage COOL=mask(new Color(221,243,255),false);
        static final BufferedImage RED=mask(new Color(255,75,65),false);
        static final BufferedImage GREEN=mask(new Color(114,240,142),false);
        static final BufferedImage BEAM_WARM=mask(new Color(255,231,166),true);
        static final BufferedImage BEAM_COOL=mask(new Color(222,244,255),true);
    }

    private final AffineTransform beamTransform=new AffineTransform();

    public static void prepare() { Masks.WARM.getWidth(); }

    public void shade(Graphics2D g,double factor) {
        int index=(int)Math.round(factor*STEPS);
        if(index==0) return;
        if(DUSK[index].getAlpha()>0) {
            g.setColor(DUSK[index]);
            g.fillRect(0,0,GameMap.WIDTH,GameMap.HEIGHT);
        }
        g.setColor(NIGHT[index]);
        g.fillRect(0,0,GameMap.WIDTH,GameMap.HEIGHT);
    }

    public void lamp(Graphics2D g,int x,int y,int radius,boolean cool) {
        glow(g,cool?Masks.COOL:Masks.WARM,x,y,radius,radius*2/3);
    }

    public void beam(Graphics2D g,int x,int y,double heading,int length,int width,boolean cool) {
        double cosine=Math.cos(heading),sine=Math.sin(heading);
        beamTransform.setTransform(cosine*length/SIZE,sine*length/SIZE,-sine*width/SIZE,cosine*width/SIZE,
            x+sine*width/2,y-cosine*width/2);
        g.drawImage(cool?Masks.BEAM_COOL:Masks.BEAM_WARM,beamTransform,null);
    }

    public void aircraft(Graphics2D g,int x,int groundY,int altitude,double heading,double time) {
        int airY=groundY-altitude;
        int side=Math.cos(heading)>=0?1:-1;
        int beacon=3+(int)(3*Math.pow(.5+.5*Math.cos(time*4.2),4));
        glow(g,Masks.COOL,x,groundY,33,18);
        glow(g,Masks.RED,x-15*side,airY+3,beacon,beacon);
        glow(g,Masks.GREEN,x+15*side,airY-3,beacon,beacon);
        g.setColor(NAV_RED);
        g.fillOval(x-15*side-1,airY+2,3,3);
        g.setColor(NAV_GREEN);
        g.fillOval(x+15*side-1,airY-4,3,3);
    }

    public void headlamp(Graphics2D g,int x,int y) {
        lamp(g,x,y,12,false);
        g.setColor(HEADLAMP);
        g.fillOval(x-2,y-1,4,3);
    }

    public static void power(Graphics2D g,double factor) {
        g.setComposite(AlphaComposite.SrcOver.derive((float)Math.max(0,Math.min(1,(factor-.10)/.70))));
    }

    private static void glow(Graphics2D g,BufferedImage light,int x,int y,int rx,int ry) {
        g.drawImage(light,x-rx,y-ry,rx*2,ry*2,null);
    }

    private static BufferedImage mask(Color color,boolean beam) {
        var image=new BufferedImage(SIZE,SIZE,BufferedImage.TYPE_INT_ARGB_PRE);
        for(int y=0;y<SIZE;y++) for(int x=0;x<SIZE;x++) {
            double u=(x+.5)/SIZE,v=Math.abs(2*(y+.5)/SIZE-1);
            double fade=beam?Math.max(0,1-u)*Math.max(0,1-v/(.14+.80*u))
                :Math.max(0,1-Math.hypot(u*2-1,v));
            int alpha=(int)Math.round((beam?106:130)*fade*fade);
            image.setRGB(x,y,(alpha<<24)|(color.getRGB()&0xffffff));
        }
        return image;
    }
}
