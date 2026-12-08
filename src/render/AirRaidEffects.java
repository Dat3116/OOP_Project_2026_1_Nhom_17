package render;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import entities.PatrolAircraft;
import map.GroundRange;

/** Draws the same flight used to determine the bomb's impact. */
public final class AirRaidEffects {
    public static final double SMOKE_SECONDS=.67;
    private static final Color SHADOW=new Color(31,27,21,106);
    private AirRaidEffects() {}

    public static void draw(Graphics2D g,PatrolAircraft.BombDrop drop,double time) {
        double age=time-drop.releaseTime(),fall=PatrolAircraft.BOMB_FALL_SECONDS;
        if(age<0) return;
        double x=drop.xAt(Math.min(age,fall));
        if(age<fall) {
            double t=age/fall;
            int size=3+(int)(3*t);
            g.setColor(SHADOW);
            g.fillOval((int)x-size,(int)drop.y()-2,size*2,4);
            double verticalSpeed=2*PatrolAircraft.ALTITUDE*t/fall;
            SpriteAssets.projectile(g,SpriteAssets.Effect.BOMB,x,drop.y()-drop.heightAt(age),
                Math.atan2(verticalSpeed,drop.velocity()));
        } else {
            double progress=(age-fall)/SMOKE_SECONDS;
            drawBlastDust(g,x,drop.y(),progress);
            SpriteAssets.impact(g,SpriteAssets.Effect.BOMB,x,drop.y(),progress);
        }
    }

    private static void drawBlastDust(Graphics2D g,double x,double y,double progress) {
        if(progress>=.65) return;
        double spread=Math.min(1,.35+progress*2.6);
        double radius=PatrolAircraft.BOMB_BLAST_RADIUS*spread,depth=radius*GroundRange.ASPECT;
        int alpha=(int)Math.round(57*(1-progress/.65));
        g.setColor(new Color(203,161,105,alpha));
        g.fill(new Ellipse2D.Double(x-radius,y-depth,radius*2,depth*2));
    }
}
