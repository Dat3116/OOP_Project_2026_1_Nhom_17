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
    private final double startX,startY,baseX,baseY,arc;
    private final boolean shell;
    private double distanceTraveled;

    ProjectileFlight(Projectile projectile,Point2D origin,Point muzzle) {
        baseX=origin.getX()+muzzle.x;
        baseY=origin.getY();
        startX=baseX;
        startY=baseY+muzzle.y;
        boolean mortar=projectile.getType()==TowerType.MORTAR_82;
        shell=projectile.getType().usesShell();
        double distance=Point2D.distance(projectile.getX(),projectile.getY(),
            projectile.getTarget().getX(),projectile.getTarget().getY());
        arc=mortar?Math.min(126,42+distance*.26):shell?Math.min(48,10+distance*.085):0;
    }

    void advance(double distance) {
        distanceTraveled+=distance;
    }

    void draw(Graphics2D graphics,Projectile projectile,SkinTheme theme,double time) {
        double endX=projectile.getTarget().getX(),groundY=projectile.getTarget().getY();
        double endY=groundY-BattlefieldArt.altitude(projectile.getTarget().getType());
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
        if(!SkinOverlayArt.drawThemedProjectile(g,theme,projectile.getType(),x,y,heading,time)) {
            double trail=shell?Double.POSITIVE_INFINITY:Math.hypot(x-startX,y-startY)+1;
            ReviewedArt.projectile(g,ReviewedArt.effectFor(projectile.getType()),x,y,heading,trail);
        }
        g.dispose();
    }

    private double yAt(double endY,double t) {
        return lerp(startY,endY,t)-4*arc*t*(1-t);
    }

    private static double lerp(double from,double to,double t) { return from+(to-from)*t; }
}
