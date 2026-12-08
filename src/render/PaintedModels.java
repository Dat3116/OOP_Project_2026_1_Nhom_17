package render;

import entities.EnemyType;
import entities.TowerType;
import java.awt.*;

final class PaintedModels {
    private static final class TankArt {
        static final SpriteAssets.Sprite[] RIG=SpriteAssets.rig("tank");
    }
    private static final class JeepArt {
        static final SpriteAssets.Sprite[] RIG=SpriteAssets.rig("jeep");
    }

    private PaintedModels() {}

    static void tower(Graphics2D g,TowerType type,int x,int y,double heading,double recoil) {
        if(type.isScoutRadar()) {
            ScoutRadarArt.draw(g,x,y,heading);
            return;
        }
        var sprite=SpriteAssets.tower(type.name());
        Point kick=sprite.hasGroundFrames()?new Point():towerKick(heading,recoil);
        int drawX=x+kick.x,drawY=y+kick.y;
        double facing=towerHeading(sprite,heading);
        sprite.draw(g,drawX,drawY,facing);
        if(recoil>.62) {
            Point point=muzzle(type,heading);
            EmplacementArt.flash(g,drawX+point.x,drawY+point.y,type.usesShell()?9:5);
        }
    }

    static void towerShadow(Graphics2D g,TowerType type,int x,int y,double heading) {
        if(type.isScoutRadar()) {
            GroundShadows.tower(g,x,y);
            return;
        }
        var sprite=SpriteAssets.tower(type.name());
        if(sprite.hasGroundFrames()) sprite.drawGroundShadow(g,x,y,towerHeading(sprite,heading));
        else GroundShadows.tower(g,x,y);
    }

    static double towerHeading(SpriteAssets.Sprite sprite,double yaw) {
        if(!sprite.hasGroundFrames()) return screenHeading(yaw);
        return Math.atan2(Math.sin(yaw)*EmplacementArt.SLOPE/TowerGroundArt.MAP_DEPTH,Math.cos(yaw));
    }

    static Point firingMuzzle(TowerType type,double heading) {
        Point point=muzzle(type,heading);
        if(!SpriteAssets.tower(type.name()).hasGroundFrames()) {
            Point kick=towerKick(heading,1);
            point.translate(kick.x,kick.y);
        }
        return point;
    }

    private static Point towerKick(double heading,double recoil) {
        int kick=recoil>.58?2:0;
        return new Point(-(int)Math.round(kick*Math.cos(heading)),
            -(int)Math.round(kick*Math.sin(heading)*EmplacementArt.SLOPE));
    }

    static Point muzzle(TowerType type,double heading) {
        if(type.isScoutRadar()) throw noMuzzle();
        var sprite=SpriteAssets.tower(type.name());
        Point exact=sprite.groundMuzzle(towerHeading(sprite,heading));
        if(exact!=null) return exact;
        int horizontal=switch(type) {
            case MACHINE_GUN -> 39;
            case MORTAR_82 -> 24;
            case ARTILLERY_105 -> 48;
            case RADAR -> 31;
            case SCOUT_RADAR -> throw noMuzzle();
        };
        int vertical=switch(type) {
            case MACHINE_GUN -> -34;
            case MORTAR_82 -> -52;
            case ARTILLERY_105 -> -41;
            case RADAR -> -45;
            case SCOUT_RADAR -> throw noMuzzle();
        };
        boolean rear=Math.sin(heading)<0;
        return new Point(Math.cos(heading)<0?-horizontal:horizontal,vertical-(rear?11:0));
    }

    private static IllegalArgumentException noMuzzle() {
        return new IllegalArgumentException("Support radar has no muzzle");
    }

    static void portrait(Graphics2D g,TowerType type,int x,int y,int size) {
        if(type.isScoutRadar()) {
            ScoutRadarArt.portrait(g,x,y+8);
            return;
        }
        Graphics2D image=(Graphics2D)g.create();
        image.translate(x,y);
        double scale=size/92.0;
        image.scale(scale,scale);
        SpriteAssets.tower(type.name()).draw(image,0,0,.39);
        image.dispose();
    }

    static void enemy(Graphics2D g,EnemyType type,int x,int y,double travel,double heading,double aim) {
        boolean vehicle=type==EnemyType.TANK||type==EnemyType.JEEP;
        if(vehicle) {
            SpriteAssets.Sprite[] rig=type==EnemyType.TANK?TankArt.RIG:JeepArt.RIG;
            x+=rig[0].floorOffsetX(heading);
            y+=rig[0].floorOffsetY(heading);
            Point mount=rig[0].mount(heading);
            rig[0].drawMoving(g,x,y,heading,travel,true);
            rig[1].draw(g,x+mount.x,y+mount.y,aim);
            if(rig.length==3) rig[2].draw(g,x,y,heading);
        } else {
            SpriteAssets.Sprite sprite=SpriteAssets.enemy(type.name());
            if(type.isAirborne()) sprite.draw(g,x,y,heading);
            else sprite.drawMoving(g,x,y,heading,travel,false);
        }
    }

    static Point vehicleMuzzle(EnemyType type,double body,double aim) {
        SpriteAssets.Sprite[] rig=type==EnemyType.TANK?TankArt.RIG:JeepArt.RIG;
        Point point=rig[0].mount(body), tip=rig[1].muzzle(aim);
        point.translate(tip.x+rig[0].floorOffsetX(body),tip.y+rig[0].floorOffsetY(body));
        return point;
    }

    static Point referenceVehicleMuzzle(EnemyType type,double body,double aim) {
        var rig=type==EnemyType.TANK?TankArt.RIG:JeepArt.RIG;
        Point mount=rig[0].referenceMount(body),tip=rig[1].referenceMuzzle(aim);
        mount.translate(tip.x,tip.y);
        return mount;
    }

    static double screenHeading(double yaw) {
        return Math.atan2(Math.sin(yaw)*EmplacementArt.SLOPE,Math.cos(yaw));
    }

}
