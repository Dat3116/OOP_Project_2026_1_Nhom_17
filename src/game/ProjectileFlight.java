package game;

import entities.Projectile;
import entities.TowerType;
import ui.BattlefieldArt;
import java.awt.*;
import ui.ReviewedArt;
import ui.SkinOverlayArt;
import java.awt.geom.Point2D;

/** Presentation only. Travel time and impact continue to be decided by Projectile. */
final class ProjectileFlight {
    private static final Color SHADOW=new Color(32,30,23,106);
    private static final double MISSILE_BLEND_DISTANCE=56;
    private final double startX,startY,baseX,baseY,arc;
    private final double launchOffsetX,launchOffsetY;
    private final double railHeading;
    private final boolean shell;
    private double distanceTraveled;

    ProjectileFlight(Projectile projectile,Point2D origin,Point muzzle) {
        this(projectile,origin,muzzle,Double.NaN);
    }

    ProjectileFlight(Projectile projectile,Point2D origin,Point muzzle,double railHeading) {
        baseX=origin.getX()+muzzle.x;
        baseY=origin.getY();
        startX=baseX;
        startY=baseY+muzzle.y;
        launchOffsetX=startX-projectile.getX();
        launchOffsetY=startY-projectile.getY();
        this.railHeading=railHeading;
        boolean mortar=projectile.getType()==TowerType.MORTAR_82;
        shell=projectile.getType().usesShell();
        double distance=Point2D.distance(projectile.getX(),projectile.getY(),
            projectile.getTarget().getX(),projectile.getTarget().getY());
        arc=mortar?Math.min(126,42+distance*.26):shell?Math.min(48,10+distance*.085):0;
    }

    void advance(double distance) {
        distanceTraveled+=distance;
    }

    // Blend the rendered missile from the model's muzzle onto its simulated homing path.
    double missileX(double x) { return x+launchOffsetX*launchBlend(); }

    double missileY(double y) { return y+launchOffsetY*launchBlend(); }

    private double launchBlend() {
        double remaining=Math.max(0,1-distanceTraveled/MISSILE_BLEND_DISTANCE);
        return remaining*remaining;
    }

    void draw(Graphics2D graphics,Projectile projectile,SkinTheme theme,double time) {
        double endX=projectile.getTarget().getX(),groundY=projectile.getTarget().getY();
        double endY=groundY-BattlefieldArt.altitude(projectile.getTarget().getType())
            -SkinOverlayArt.projectileBodyOffset(theme,projectile.getType(),projectile.getTarget().getType());
        double remaining=Point2D.distance(projectile.getX(),projectile.getY(),endX,groundY);
        double t=distanceTraveled/Math.max(1,distanceTraveled+remaining);
        double x=lerp(startX,endX,t),y=yAt(endY,t);
        Graphics2D g=(Graphics2D)graphics.create();
        if(shell) {
            double shadowY=lerp(baseY,groundY,t);
            g.setColor(SHADOW);
            g.fillOval((int)lerp(baseX,endX,t)-4,(int)shadowY-2,8,4);
        }
        double vy=endY-startY-4*arc*(1-2*t);
        double heading=Math.atan2(vy,endX-startX);
        double spriteHeading=themedHeading(heading,t);
        if(!SkinOverlayArt.drawThemedProjectile(g,theme,projectile.getType(),x,y,spriteHeading)) {
            double trail=shell?Double.POSITIVE_INFINITY:Math.hypot(x-startX,y-startY)+1;
            ReviewedArt.projectile(g,ReviewedArt.effectFor(projectile.getType()),x,y,heading,trail);
        }
        g.dispose();
    }

    double themedHeading(double tangent, double progress) {
        if (!Double.isFinite(railHeading)) return tangent;
        // Settle from the drawn rail to the existing flight tangent over the first fifth of travel.
        double t=Math.min(1,progress/.20);
        double blend=t*t*(3-2*t);
        return tangent+Math.IEEEremainder(railHeading-tangent,2*Math.PI)*(1-blend);
    }

    private double yAt(double endY,double t) {
        return lerp(startY,endY,t)-4*arc*t*(1-t);
    }

    private static double lerp(double from,double to,double t) { return from+(to-from)*t; }
}
