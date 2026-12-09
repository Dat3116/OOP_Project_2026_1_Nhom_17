package ui;

import entities.EnemyType;
import entities.TowerType;
import java.awt.*;
import java.awt.image.BufferedImage;

final class PaintedModels {
    private static final BufferedImage CONTACT=contactShadow();
    private static final ReviewedArt.Sprite[] TANK=ReviewedArt.rig("tank");
    private static final ReviewedArt.Sprite[] JEEP=ReviewedArt.rig("jeep");

    private PaintedModels() {}

    static void tower(Graphics2D g,TowerType type,int x,int y,double heading,double recoil) {
        var sprite=ReviewedArt.tower(type.name());
        Point kick=sprite.hasGroundFrames()?new Point():towerKick(type,heading,recoil);
        int drawX=x+kick.x,drawY=y+kick.y;
        double facing=towerHeading(sprite,heading);
        if(!sprite.hasGroundFrames()) contact(g,x,y,68,33);
        sprite.draw(g,drawX,drawY,facing);
        if(recoil>.62) {
            Point point=muzzle(type,heading);
            EmplacementArt.flash(g,drawX+point.x,drawY+point.y,type.usesShell()?9:5);
        }
    }

    static void towerShadow(Graphics2D g,TowerType type,int x,int y,double heading) {
        var sprite=ReviewedArt.tower(type.name());
        sprite.drawGroundShadow(g,x,y,towerHeading(sprite,heading));
    }

    static void seasonalTowerShadow(Graphics2D g,int x,int y) {
        drawContactShadow(g,x,y,68,30);
    }

    private static double towerHeading(ReviewedArt.Sprite sprite,double yaw) {
        if(!sprite.hasGroundFrames()) return screenHeading(yaw);
        return Math.atan2(Math.sin(yaw)*EmplacementArt.SLOPE/TowerGroundArt.MAP_DEPTH,Math.cos(yaw));
    }

    static Point firingMuzzle(TowerType type,double heading) {
        Point point=muzzle(type,heading);
        if(!ReviewedArt.tower(type.name()).hasGroundFrames()) {
            Point kick=towerKick(type,heading,1);
            point.translate(kick.x,kick.y);
        }
        return point;
    }

    private static Point towerKick(TowerType type,double heading,double recoil) {
        int kick=recoil>.58?2:0;
        return new Point(-(int)Math.round(kick*Math.cos(heading)),
            -(int)Math.round(kick*Math.sin(heading)*EmplacementArt.SLOPE));
    }

    static Point muzzle(TowerType type,double heading) {
        var sprite=ReviewedArt.tower(type.name());
        Point exact=sprite.groundMuzzle(towerHeading(sprite,heading));
        if(exact!=null) return exact;
        int horizontal=switch(type) {
            case MACHINE_GUN -> 39;
            case MORTAR_82 -> 24;
            case ARTILLERY_105 -> 48;
            case RADAR -> 31;
            default -> 0;
        };
        int vertical=switch(type) {
            case MACHINE_GUN -> -34;
            case MORTAR_82 -> -52;
            case ARTILLERY_105 -> -41;
            case RADAR -> -45;
            default -> 0;
        };
        boolean rear=Math.sin(heading)<0;
        return new Point(Math.cos(heading)<0?-horizontal:horizontal,vertical-(rear?11:0));
    }

    static void portrait(Graphics2D g,TowerType type,int x,int y,int size) {
        Graphics2D image=(Graphics2D)g.create();
        image.translate(x,y);
        double scale=size/92.0;
        image.scale(scale,scale);
        ReviewedArt.tower(type.name()).draw(image,0,0,.39);
        image.dispose();
    }

    static void enemy(Graphics2D g,EnemyType type,int x,int y,double travel,double heading,double aim) {
        boolean vehicle=type==EnemyType.TANK||type==EnemyType.JEEP;
        if(!type.isAirborne()) {
            int width=type==EnemyType.TANK?89:type==EnemyType.JEEP?72:19;
            contact(g,x,y,width,Math.max(9,width/2));
        }
        if(vehicle) {
            ReviewedArt.Sprite[] rig=type==EnemyType.TANK?TANK:JEEP;
            Point mount=rig[0].mount(heading);
            rig[0].drawMoving(g,x,y,heading,travel,true);
            rig[1].draw(g,x+mount.x,y+mount.y,aim);
            if(rig.length==3) rig[2].draw(g,x,y,heading);
        } else {
            ReviewedArt.Sprite sprite=ReviewedArt.enemy(type.name());
            if(type.isAirborne()) sprite.draw(g,x,y,heading);
            else sprite.drawMoving(g,x,y,heading,travel,false);
        }
    }

    static Point vehicleMuzzle(EnemyType type,double body,double aim) {
        ReviewedArt.Sprite[] rig=type==EnemyType.TANK?TANK:JEEP;
        Point point=rig[0].mount(body), tip=rig[1].muzzle(aim);
        point.translate(tip.x,tip.y);
        return point;
    }

    static void soldier(Graphics2D g,int x,int y,double heading,double gait) {
        contact(g,x,y,18,9);
        ReviewedArt.Sprite sprite=ReviewedArt.sprite("defender");
        sprite.drawMoving(g,x,y,screenHeading(heading),gait,false);
    }

    static void guard(Graphics2D g,int x,int y,double heading,double progress) {
        contact(g,x,y,18,9);
        if(progress<1) {
            int dip=(int)Math.round(Math.sin(progress*Math.PI)*2);
            float blend=(float)Math.max(0,Math.min(1,(progress-.20)/.65));
            g.setComposite(AlphaComposite.SrcOver.derive(1-blend));
            ReviewedArt.sprite("defender").draw(g,x,y+dip,heading);
            g.setComposite(AlphaComposite.SrcOver.derive(blend));
            ReviewedArt.sprite("defender-guard").draw(g,x,y+dip,heading);
            g.setComposite(AlphaComposite.SrcOver);
        } else {
            ReviewedArt.sprite("defender-guard").draw(g,x,y,heading);
        }
    }

    static double screenHeading(double yaw) {
        return Math.atan2(Math.sin(yaw)*EmplacementArt.SLOPE,Math.cos(yaw));
    }

    private static void contact(Graphics2D g,int x,int y,int width,int height) {
        drawContactShadow(g,x+2,y+2,width,height);
    }

    private static void drawContactShadow(Graphics2D g,int x,int y,int width,int height) {
        g.drawImage(CONTACT,x-width/2,y-height/2,width,height,null);
    }

    private static BufferedImage contactShadow() {
        BufferedImage image=new BufferedImage(52,52,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=image.createGraphics();
        g.setPaint(new RadialGradientPaint(26,26,26,new float[]{0,.55f,1},
            new Color[]{new Color(27,23,14,146),new Color(27,23,14,70),new Color(27,23,14,0)}));
        g.fillRect(0,0,52,52);
        g.dispose();
        return image;
    }

}
