package ui;

import entities.EnemyType;
import entities.PatrolAircraft;
import entities.TowerType;
import game.SkinTheme;
import java.awt.*;
import unit.Squad;

/** Original Java2D sprites. The image anchor is the model's contact point with the ground. */
public final class BattlefieldArt {
    private static volatile SkinTheme activeSkin = SkinTheme.DEFAULT;
    private static volatile SkinTheme allyWeaponSkin = SkinTheme.DEFAULT;
    private static volatile double skinTime;

    public static void setActiveSkin(SkinTheme theme) {
        SeasonalModels.prepare(theme);
        activeSkin = theme == null ? SkinTheme.DEFAULT : theme;
    }

    public static SkinTheme getActiveSkin() { return activeSkin; }

    public static void setAllyWeaponSkin(SkinTheme theme) {
        SeasonalModels.prepare(theme);
        ReviewedArt.prepareSeasonalEffects(theme);
        allyWeaponSkin = theme == null ? SkinTheme.DEFAULT : theme;
    }

    public static SkinTheme getAllyWeaponSkin() { return allyWeaponSkin; }

    /** Effective skin for ally towers: equipped Christmas/Halloween weapon skin overrides map skin! */
    public static SkinTheme effectiveAllySkin() {
        return allyWeaponSkin != SkinTheme.DEFAULT ? allyWeaponSkin : activeSkin;
    }

    public static void setSkinTime(double time) { skinTime = time; }
    public static final double GUARD_READY_SECONDS=.28;
    private static final double GUARD_STEP=Math.PI/8;
    private static final Color INK=new Color(41,39,29);
    private static final Color HEALTH_FRAME=new Color(35,30,25,235);
    private static final Color HEALTH_FILL=new Color(168,194,95);
    private static final Color HEALTH_LOW=new Color(217,125,72);
    private static final Color HIT=new Color(253,215,124,194);
    private static final Color LEVEL=new Color(240,206,127);
    private static final Color MUZZLE_CORE=new Color(255,239,179);
    private static final Color MUZZLE_SPARK=new Color(243,169,65);

    private BattlefieldArt() {}
    public static void tower(Graphics2D g,TowerType type,int level,int x,int y) {
        tower(g,type,level,x,y,EmplacementArt.REST,0);
    }

    public static void tower(Graphics2D g,TowerType type,int level,int x,int y,double heading,double recoil) {
        SkinTheme theme=effectiveAllySkin();
        var model=SeasonalModels.tower(theme,type);
        if(model!=null) {
            model.draw(g,x,y,heading,recoil,type);
        } else {
            PaintedModels.tower(g,type,x,y,heading,recoil);
            SkinOverlayArt.drawTowerSkin(g,theme,type,x,y,skinTime);
        }
        for(int i=0;i<level;i++) {
            int pin=x-2-(level-1)*4+i*8;
            g.setColor(INK);
            g.fillOval(pin-1,y+7,7,7);
            g.setColor(LEVEL);
            g.fillOval(pin,y+8,5,5);
        }
    }

    static void portrait(Graphics2D g,TowerType type,int x,int y) {
        var model=SeasonalModels.tower(effectiveAllySkin(),type);
        if(model!=null) model.portrait(g,x,y,58);
        else PaintedModels.portrait(g,type,x,y,58);
    }

    public static double aimAngle(double dx,double dy) { return EmplacementArt.angle(dx,dy); }

    public static double groundAspect() { return EmplacementArt.SLOPE; }

    public static boolean hasContactShadow(TowerType type) {
        return SeasonalModels.tower(effectiveAllySkin(),type)!=null || ReviewedArt.tower(type.name()).hasGroundFrames();
    }

    public static void towerShadow(Graphics2D g,TowerType type,int x,int y) {
        towerShadow(g,type,x,y,EmplacementArt.REST);
    }

    public static void towerShadow(Graphics2D g,TowerType type,int x,int y,double heading) {
        if(SeasonalModels.tower(effectiveAllySkin(),type)!=null) PaintedModels.seasonalTowerShadow(g,x,y);
        else PaintedModels.towerShadow(g,type,x,y,heading);
    }

    public static Point muzzle(TowerType type,double angle) {
        var model=SeasonalModels.tower(effectiveAllySkin(),type);
        return model==null?PaintedModels.muzzle(type,angle):model.muzzle(angle);
    }

    public static Point firingMuzzle(TowerType type,double angle) {
        var model=SeasonalModels.tower(effectiveAllySkin(),type);
        return model==null?PaintedModels.firingMuzzle(type,angle):model.muzzle(angle);
    }

    /** Screen-space launch rail direction, when the equipped projectile art uses one. */
    public static double projectileLaunchHeading(TowerType type, double angle) {
        if (getAllyWeaponSkin() != SkinTheme.HALLOWEEN || type != TowerType.ARTILLERY_105) return Double.NaN;
        var model = SeasonalModels.tower(effectiveAllySkin(), type);
        return model == null ? Double.NaN : model.railHeading(angle);
    }

    /** The launch point used by homing physics for every skin. */
    public static Point missileOrigin(double angle) {
        return PaintedModels.muzzle(TowerType.RADAR,angle);
    }

    public static void enemy(Graphics2D g,EnemyType type,int x,int y,double distance,
                             double heading,int hp,int maxHp,boolean damaged) {
        enemy(g,type,x,y,distance,heading,heading,hp,maxHp,damaged);
    }

    public static void enemy(Graphics2D g,EnemyType type,int x,int y,double distance,
                             double heading,double aim,int hp,int maxHp,boolean damaged) {
        int altitude=altitude(type);
        if(altitude>0) {
            g.setColor(new Color(28,26,17,43));
            g.fillOval(x-24,y-5,48,10);
        }
        PaintedModels.enemy(g,type,x,y-altitude,distance,heading,aim);
        y-=altitude;
        SkinOverlayArt.drawEnemySkin(g,activeSkin,type,x,y,skinTime);
        if(damaged) {
            g.setColor(HIT);
            g.drawLine(x-10,y-19,x-14,y-22);
            g.drawLine(x+11,y-14,x+15,y-16);
        }
        if(hp<maxHp) {
            int width=type==EnemyType.TANK?38:24;
            int yBar=y-switch(type) {
                case TANK -> 69;
                case JEEP -> 78;
                case AIRCRAFT -> 33;
                default -> 42;
            };
            g.setColor(HEALTH_FRAME);
            g.fillRoundRect(x-width/2,yBar,width,6,5,5);
            g.setColor(hp*3<maxHp?HEALTH_LOW:HEALTH_FILL);
            g.fillRoundRect(x-width/2+1,yBar+1,Math.max(1,(width-2)*hp/maxHp),4,4,4);
        }
    }

    public static int altitude(EnemyType type) { return type.isAirborne()?PatrolAircraft.ALTITUDE:0; }

    static int groundTargetBodyHeight(EnemyType type) {
        return switch(type) {
            case TANK -> 33;
            case JEEP -> 36;
            case ELITE -> 22;
            case NORMAL, SCOUT -> 17;
            case AIRCRAFT -> 0;
        };
    }

    public static Point vehicleMuzzle(EnemyType type,double heading,double aim) {
        return PaintedModels.vehicleMuzzle(type,heading,aim);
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

    public static void defender(Graphics2D g,Squad.UnitPose pose,double time) {
        defender(g,pose,time,pose.phase()==Squad.Phase.RETURNING?Math.PI:0,false);
    }

    public static void defender(Graphics2D g,Squad.UnitPose pose,double time,double angle,boolean firing) {
        defender(g,pose,time,angle,firing,1);
    }

    public static void defender(Graphics2D g,Squad.UnitPose pose,double time,double angle,boolean firing,double health) {
        defender(g,pose,time*90+pose.index()*2,angle,selectGuardHeading(angle,Double.NaN),GUARD_READY_SECONDS,firing,health);
    }

    public static void defender(Graphics2D g,Squad.UnitPose pose,double gait,double angle,double guardHeading,
                                double readySeconds,boolean firing,double health) {
        if(pose.phase()==Squad.Phase.WAITING) return;
        boolean guard=pose.phase()==Squad.Phase.GUARD;
        int x=(int)Math.round(pose.point().x);
        int y=(int)Math.round(pose.point().y+(guard?0:pose.idleOffset()));
        Graphics2D unit=(Graphics2D)g.create();
        unit.clipRect(x-24,y-(guard?43:44),48,(guard?47:50)-(int)(pose.descent()*8));
        if(guard) {
            PaintedModels.guard(unit,x,y,guardHeading,Math.min(1,readySeconds/GUARD_READY_SECONDS));
            if(firing) {
                Point muzzle=rifleMuzzle(guardHeading);
                EmplacementArt.flash(unit,x+muzzle.x,y+muzzle.y,4);
            }
        } else {
            PaintedModels.soldier(unit,x,y,angle,gait);
        }
        SkinOverlayArt.drawDefenderSkin(unit,effectiveAllySkin(),x,y,skinTime);
        unit.dispose();
        if(health<1) {
            g.setColor(HEALTH_FRAME);
            g.fillRoundRect(x-9,y-37,18,4,4,4);
            g.setColor(health>.35?HEALTH_FILL:HEALTH_LOW);
            g.fillRect(x-8,y-36,(int)Math.ceil(16*health),2);
        }
    }

    public static double selectGuardHeading(double angle,double previous) {
        double heading=PaintedModels.screenHeading(angle);
        if(Double.isFinite(previous)&&Math.abs(Math.IEEEremainder(heading-previous,2*Math.PI))<=GUARD_STEP*.68) {
            return previous;
        }
        return Math.round(heading/GUARD_STEP)*GUARD_STEP;
    }

    public static Point rifleMuzzle(double guardHeading) {
        return ReviewedArt.sprite("defender-guard").muzzle(guardHeading);
    }

}
