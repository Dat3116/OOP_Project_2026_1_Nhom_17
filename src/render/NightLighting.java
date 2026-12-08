package render;

import entities.EnemyType;
import entities.TowerType;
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
    private static final Color CONTROL_LIGHT=new Color(200,231,246,209);
    private static final Color NAV_RED=new Color(253,96,82,223);
    private static final Color NAV_GREEN=new Color(130,247,156,223);
    private static final Color[] SKY=new Color[STEPS+1];
    static {
        for(int i=0;i<=STEPS;i++) {
            double blue=i*103.0/(STEPS*255);
            double warm=22*Math.sin(Math.PI*i/STEPS)*(1-blue)/255;
            double alpha=blue+warm;
            SKY[i]=alpha<=0?new Color(0,true):new Color(
                (int)((9*blue+145*warm)/alpha),(int)((17*blue+77*warm)/alpha),
                (int)((38*blue+34*warm)/alpha),(int)Math.round(255*alpha));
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
        g.setColor(SKY[index]);
        g.fillRect(0,0,GameMap.WIDTH,GameMap.HEIGHT);
    }

    public void lamp(Graphics2D g,int x,int y,int radius,boolean cool) {
        glow(g,cool?Masks.COOL:Masks.WARM,x,y,radius,radius*2/3);
    }

    private void beam(Graphics2D g,int x,int y,double bearing,int length,int width,boolean cool) {
        double aspect=BattlefieldArt.groundAspect();
        double yaw=Math.atan2(Math.sin(bearing)/aspect,Math.cos(bearing));
        double cosine=Math.cos(yaw),sine=Math.sin(yaw);
        beamTransform.setTransform(cosine*length/SIZE,sine*aspect*length/SIZE,
            -sine*width/SIZE,cosine*aspect*width/SIZE,x+sine*width/2,y-cosine*aspect*width/2);
        g.drawImage(cool?Masks.BEAM_COOL:Masks.BEAM_WARM,beamTransform,null);
    }

    public void vehicleGround(Graphics2D g,EnemyType type,int x,int y,double heading) {
        double bearing=ModelLights.hullBearing(type,heading);
        int frontX=x+(int)Math.round(Math.cos(bearing)*23);
        int frontY=y+(int)Math.round(Math.sin(bearing)*10);
        beam(g,frontX,frontY,bearing,type==EnemyType.TANK?86:76,44,false);
    }

    public void vehicleLenses(Graphics2D g,EnemyType type,int x,int y,double heading) {
        int[] lenses=ModelLights.headlamps(type,heading);
        for(int i=0;i<lenses.length;i+=2) {
            int lx=x+lenses[i],ly=y+lenses[i+1];
            glow(g,Masks.WARM,lx,ly,7,6);
            g.setColor(HEADLAMP);
            g.fillOval(lx-1,ly-1,3,2);
        }
    }

    public void towerGround(Graphics2D g,TowerType type,int x,int y,double yaw) {
        boolean radar=type==TowerType.RADAR;
        lamp(g,x,y-1,radar?24:16,radar);
        if(radar) {
            double screen=PaintedModels.screenHeading(yaw);
            beam(g,x,y-2,screen,92,45,true);
        }
    }

    public void towerLens(Graphics2D g,TowerType type,int x,int y,double yaw) {
        int socket=ModelLights.towerSocket(type,yaw);
        boolean radar=type==TowerType.RADAR;
        int lx=x+ModelLights.towerX(type,socket),ly=y+ModelLights.towerY(type,socket);
        glow(g,radar?Masks.COOL:Masks.WARM,lx,ly,radar?10:8,radar?8:7);
        g.setColor(radar?CONTROL_LIGHT:HEADLAMP);
        g.fillOval(lx-1,ly-1,3,3);
    }

    public void aircraftLights(Graphics2D g,int x,int groundY,int altitude,double heading,double time) {
        int airY=groundY-altitude;
        double yaw=SpriteAssets.direction(heading,16)*Math.PI/8;
        double forwardX=Math.cos(yaw),forwardY=Math.sin(yaw);
        int portX=x+(int)Math.round(35*forwardY-3*forwardX);
        int portY=airY-(int)Math.round(20*forwardX+2*forwardY);
        int starboardX=x-(int)Math.round(34*forwardY-2*forwardX);
        int starboardY=airY+(int)Math.round(18*forwardX-2*forwardY);
        int bloom=4+(Math.cos(time*4.2)>.55?2:0);
        glow(g,Masks.RED,portX,portY,bloom,bloom);
        glow(g,Masks.GREEN,starboardX,starboardY,bloom,bloom);
        g.setColor(NAV_RED);
        g.fillOval(portX-1,portY-1,3,3);
        g.setColor(NAV_GREEN);
        g.fillOval(starboardX-1,starboardY-1,3,3);
    }

    public void bunker(Graphics2D g) {
        // Piers and threshold visible at the entrance of the painted main bunker.
        lamp(g,1039,174,24,false);
        glow(g,Masks.WARM,1019,152,7,8);
        glow(g,Masks.WARM,1054,152,7,8);
        g.setColor(HEADLAMP);
        g.fillOval(1018,151,3,3);
        g.fillOval(1053,151,3,3);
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
