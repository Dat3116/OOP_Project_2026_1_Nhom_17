package render;

import entities.EnemyType;
import entities.PatrolAircraft;
import entities.Tower;
import entities.TowerType;
import java.awt.*;
import java.awt.image.BufferedImage;

/** Original Java2D sprites. The image anchor is the model's contact point with the ground. */
public final class BattlefieldArt {
    private static final Color INK=new Color(41,39,29);
    private static final Color HEALTH_FRAME=new Color(35,30,25,235);
    private static final Color HEALTH_FILL=new Color(168,194,95);
    private static final Color HEALTH_LOW=new Color(217,125,72);
    private static final Color NIGHT_HEALTH=new Color(190,230,114);
    private static final Color NIGHT_LOW=new Color(255,145,93);
    private static final Color DETECTED=new Color(250,207,121,220);
    private static final Color HIT=new Color(253,215,124,194);
    private static final Color LEVEL=new Color(240,206,127);
    private static final Color MUZZLE_CORE=new Color(255,239,179);
    private static final Color MUZZLE_SPARK=new Color(243,169,65);

    private BattlefieldArt() {}
    public static void tower(Graphics2D g,TowerType type,int level,int x,int y) {
        tower(g,type,level,x,y,type.isScoutRadar()?Tower.SCAN_START_ANGLE:EmplacementArt.REST,0);
    }

    public static void tower(Graphics2D g,TowerType type,int level,int x,int y,double heading,double recoil) {
        PaintedModels.tower(g,type,x,y,heading,recoil);
        for(int i=0;i<level;i++) {
            int pin=x-2-(level-1)*4+i*8;
            g.setColor(INK);
            g.fillOval(pin-1,y+7,7,7);
            g.setColor(LEVEL);
            g.fillOval(pin,y+8,5,5);
        }
    }

    public static void portrait(Graphics2D g,TowerType type,int x,int y) {
        PaintedModels.portrait(g,type,x,y,58);
    }

    public static BufferedImage popupPortrait(TowerType type,int maxWidth,int maxHeight) {
        BufferedImage source=type.isScoutRadar()?ScoutRadarArt.popupImage(Math.toRadians(66))
            :SpriteAssets.tower(type.name()).popupImage();
        double fit=Math.min(1,Math.min((double)maxWidth/source.getWidth(),(double)maxHeight/source.getHeight()));
        return SpriteScale.resize(source,(int)Math.round(source.getWidth()*fit),(int)Math.round(source.getHeight()*fit));
    }

    public static double aimAngle(double dx,double dy) { return EmplacementArt.angle(dx,dy); }

    public static double groundAspect() { return EmplacementArt.SLOPE; }

    public static void towerShadow(Graphics2D g,TowerType type,int x,int y) {
        towerShadow(g,type,x,y,EmplacementArt.REST);
    }

    public static void towerShadow(Graphics2D g,TowerType type,int x,int y,double heading) {
        PaintedModels.towerShadow(g,type,x,y,heading);
    }

    public static Point muzzle(TowerType type,double angle) { return PaintedModels.muzzle(type,angle); }

    public static Point firingMuzzle(TowerType type,double angle) { return PaintedModels.firingMuzzle(type,angle); }

    public static void enemy(Graphics2D g,EnemyType type,int x,int y,double distance,
                             double heading,int hp,int maxHp,boolean damaged) {
        enemy(g,type,x,y,distance,heading,heading,hp,maxHp,damaged);
    }

    public static void enemy(Graphics2D g,EnemyType type,int x,int y,double distance,
                             double heading,double aim,int hp,int maxHp,boolean damaged) {
        enemyShadow(g,type,x,y,heading);
        enemyBody(g,type,x,y,distance,heading,aim,hp,maxHp,damaged);
    }

    public static void enemyShadow(Graphics2D g,EnemyType type,int x,int y,double heading) {
        GroundShadows.enemy(g,type,x,y,heading);
    }

    public static void enemyBody(Graphics2D g,EnemyType type,int x,int y,double distance,
                                double heading,double aim,int hp,int maxHp,boolean damaged) {
        enemyBody(g,type,x,y,distance,heading,aim,damaged);
        enemyHealth(g,type,x,y,hp,maxHp,false);
    }

    public static void enemyBody(Graphics2D g,EnemyType type,int x,int y,double distance,
                                double heading,double aim,boolean damaged) {
        int altitude=altitude(type);
        PaintedModels.enemy(g,type,x,y-altitude,distance,heading,aim);
        y-=altitude;
        if(damaged) {
            g.setColor(HIT);
            g.drawLine(x-10,y-19,x-14,y-22);
            g.drawLine(x+11,y-14,x+15,y-16);
        }
    }

    public static void enemyHealth(Graphics2D g,EnemyType type,int x,int y,int hp,int maxHp,boolean night) {
        if(hp>0&&hp<maxHp) {
            y-=altitude(type);
            int width=healthWidth(type);
            int yBar=y-healthOffset(type);
            g.setColor(HEALTH_FRAME);
            g.fillRoundRect(x-width/2,yBar,width,6,5,5);
            g.setColor(hp*3<maxHp?(night?NIGHT_LOW:HEALTH_LOW):(night?NIGHT_HEALTH:HEALTH_FILL));
            g.fillRoundRect(x-width/2+1,yBar+1,Math.max(1,(width-2)*hp/maxHp),4,4,4);
        }
    }

    public static void enemyDetection(Graphics2D g,EnemyType type,int x,int y) {
        int px=x+healthWidth(type)/2+2,py=y-altitude(type)-healthOffset(type);
        g.setColor(HEALTH_FRAME);
        g.fillOval(px,py-1,8,8);
        g.setColor(DETECTED);
        g.fillOval(px+2,py+1,4,4);
    }

    private static int healthWidth(EnemyType type) { return type==EnemyType.TANK?38:24; }

    private static int healthOffset(EnemyType type) {
        return switch(type) {
            case TANK -> 69;
            case JEEP -> 78;
            case AIRCRAFT -> 33;
            default -> 42;
        };
    }

    public static int altitude(EnemyType type) { return type.isAirborne()?PatrolAircraft.ALTITUDE:0; }

    public static Point vehicleMuzzle(EnemyType type,double heading,double aim) {
        return PaintedModels.vehicleMuzzle(type,heading,aim);
    }

    /** Original game-unit offset for the combat clock, independent of display scale and registration. */
    public static Point referenceVehicleMuzzle(EnemyType type,double heading,double aim) {
        return PaintedModels.referenceVehicleMuzzle(type,heading,aim);
    }

    public static void vehicleFlash(Graphics2D g,EnemyType type,int x,int y,double heading,double aim,double flash) {
        Point muzzle=vehicleMuzzle(type,heading,aim);
        int px=x+muzzle.x,py=y+muzzle.y;
        boolean tank=type==EnemyType.TANK;
        int size=tank?12:7;
        int vx=(int)Math.round(Math.cos(aim)*size),vy=(int)Math.round(Math.sin(aim)*size);
        if(tank) {
            g.setColor(new Color(163,150,126,(int)(116*flash)));
            int radius=(int)(4+12*(1-flash));
            g.fillOval(px+vx-radius,py+vy/2-radius/2,radius*2,radius);
        }
        if(flash>.45) {
            int extent=1+(int)(size*flash);
            EmplacementArt.flash(g,px,py,extent);
            g.setColor(MUZZLE_SPARK);
            g.drawLine(px-vy/4,py+vx/4,px+vx,py+vy);
            g.drawLine(px+vy/4,py-vx/4,px+vx,py+vy);
            g.setColor(MUZZLE_CORE);
            g.drawLine(px,py,px+vx*2/3,py+vy*2/3);
        }
    }
}
