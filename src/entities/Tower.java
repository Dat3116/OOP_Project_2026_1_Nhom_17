package entities;

import java.awt.geom.Point2D;
import java.util.List;
import map.TowerSlot;
import map.GroundRange;
import map.GameMap;

public final class Tower {
    private static final int MAX_LEVEL=3,UPGRADE_REFUND_PERCENT=35;
    private static final double REPAIR_COST_SHARE=.32;
    private static final double FULL_TURN=2*Math.PI;
    public static final double SCAN_HALF_ANGLE=Math.toRadians(TowerType.SCOUT_SCAN_DEGREES/2.0);
    public static final double SCAN_START_ANGLE=-Math.PI/2;

    private final TowerSlot slot;
    private final TowerType type;
    private int level = 1;
    private double cooldown;
    private double scanAngle=SCAN_START_ANGLE;
    private int hp;
    private int invested;

    public Tower(TowerSlot slot, TowerType type) {
        if (slot == null) {
            throw new IllegalArgumentException("Tower slot must not be null");
        }
        if (type == null) {
            throw new IllegalArgumentException("Tower type must not be null");
        }
        this.slot = slot;
        this.type = type;
        hp=getMaxHp();
        invested=type.getCost();
    }

    public TowerSlot getSlot() {
        return slot;
    }

    public TowerType getType() {
        return type;
    }

    public int getLevel() {
        return level;
    }

    public int getHp() { return hp; }
    public int getMaxHp() { return type.stats(level).hp(); }
    public void takeDamage(int amount) { if(amount>0) hp=Math.max(0,hp-amount); }
    public int getRepairCost() { return (int)Math.ceil(REPAIR_COST_SHARE*invested*(getMaxHp()-hp)/getMaxHp()); }
    public int getSellValue() { return type.getCost()/2+(invested-type.getCost())*UPGRADE_REFUND_PERCENT/100; }
    public boolean isMaxLevel() { return level>=MAX_LEVEL; }
    public void repair() { hp=getMaxHp(); }

    public double getFireInterval() {
        return type.stats(level).interval();
    }

    public int getDamage() {
        return type.stats(level).damage();
    }

    public double getRange() {
        return type.stats(level).range();
    }

    public double getNightVisionRange() { return type.nightVisionRange(getRange()); }
    public double getScanAngle() { return scanAngle; }

    public void scan(double seconds,double time,List<Enemy> enemies,Point2D origin) {
        if(!type.isScoutRadar()||hp<=0||seconds<=0) return;
        var stats=type.stats(level);
        double turn=-FULL_TURN*seconds/stats.interval();
        double rangeSquared=stats.range()*stats.range();
        double detectedUntil=time+stats.detectionMemorySeconds();
        for(Enemy enemy:enemies) {
            if(enemy.isDead()||enemy.hasReachedEnd()
                ||enemy.getType().isAirborne()&&!aircraftOnMap(enemy)) continue;
            if(crossesScan(enemy,origin,rangeSquared,turn))
                enemy.markRadarDetected(detectedUntil);
        }
        scanAngle+=turn;
    }

    private boolean crossesScan(Enemy enemy,Point2D origin,double rangeSquared,double turn) {
        double x0=enemy.scanStartX()-origin.getX(),y0=(enemy.scanStartY()-origin.getY())/GroundRange.ASPECT;
        double x1=enemy.getX()-origin.getX(),y1=(enemy.getY()-origin.getY())/GroundRange.ASPECT;
        double radiusSquared=rangeSquared-enemy.getAltitude()*enemy.getAltitude();
        double startDistance=x0*x0+y0*y0,endDistance=x1*x1+y1*y1;
        double start=0,end=1,dx=x1-x0,dy=y1-y0;
        if(startDistance>radiusSquared||endDistance>radiusSquared) {
            // Clip the enemy's movement segment to the portion inside the projected scan radius.
            double lengthSquared=dx*dx+dy*dy;
            if(lengthSquared==0) return false;
            double center=-(x0*dx+y0*dy)/lengthSquared;
            double cross=x0*dy-y0*dx;
            double spanSquared=(radiusSquared-cross*cross/lengthSquared)/lengthSquared;
            if(spanSquared<0) return false;
            double span=Math.sqrt(spanSquared);
            start=Math.max(0,center-span);
            end=Math.min(1,center+span);
            if(start>end) return false;
        }
        double ax=x0+start*dx,ay=y0+start*dy,bx=x0+end*dx,by=y0+end*dy;
        double dot=ax*bx+ay*by,cross=ax*by-ay*bx;
        if(dot<=0&&Math.abs(cross)<1e-8) return true;
        double first=Math.IEEEremainder(Math.atan2(ay,ax)-scanAngle-turn*start,FULL_TURN);
        double last=first+Math.atan2(cross,dot)-turn*(end-start);
        double low=Math.min(first,last)-SCAN_HALF_ANGLE,high=Math.max(first,last)+SCAN_HALF_ANGLE;
        return Math.ceil(low/FULL_TURN)<=Math.floor(high/FULL_TURN);
    }

    public double getSplashRadius() {
        return type.stats(level).splash();
    }

    public int getUpgradeCost() {
        return type.stats(level).upgradeCost();
    }

    public boolean upgrade() {
        if (isMaxLevel()||hp<=0) {
            return false;
        }
        int oldMaxHp=getMaxHp();
        invested+=getUpgradeCost();
        level++;
        hp+=getMaxHp()-oldMaxHp;
        return true;
    }

    public Projectile update(double deltaTime, List<Enemy> enemies) {
        return update(deltaTime,enemies,slot.getPosition());
    }

    public Projectile update(double deltaTime,List<Enemy> enemies,Point2D position) {
        return update(deltaTime,enemies,position,position);
    }

    public Projectile update(double deltaTime,List<Enemy> enemies,Point2D position,Point2D launch) {
        if(enemies==null) throw new IllegalArgumentException("Missing enemies");
        return fire(deltaTime,targetInRange(enemies,position),launch,position,false,0);
    }

    public Projectile fire(double deltaTime,Enemy target,Point2D launch) {
        return fire(deltaTime,target,launch,slot.getPosition(),false,0);
    }

    public Projectile fire(double deltaTime,Enemy target,Point2D launch,Point2D origin,boolean night,double time) {
        if (!Double.isFinite(deltaTime) || deltaTime < 0) {
            throw new IllegalArgumentException("Invalid tower update");
        }
        cooldown = Math.max(0, cooldown - deltaTime);
        if(cooldown>0||target==null||!canAttack(target,origin,night,time)) {
            return null;
        }
        cooldown=getFireInterval();
        return new Projectile(launch.getX(),launch.getY(),target,getDamage(),
            type.getProjectileSpeed(),getSplashRadius(),type);
    }

    public Enemy targetInRange(List<Enemy> enemies) {
        return targetInRange(enemies,slot.getPosition());
    }

    public Enemy targetInRange(List<Enemy> enemies,Point2D position) {
        return targetInRange(enemies,position,false,0);
    }

    public Enemy targetInRange(List<Enemy> enemies,Point2D position,boolean night,double time) {
        if(type.isScoutRadar()||hp<=0) return null;
        Enemy target = null;
        double bestPriority=-1;
        boolean prefersJeep=type==TowerType.MORTAR_82;
        for (Enemy enemy : enemies) {
            if(!canAttack(enemy,position,night,time)) continue;
            boolean preferred=prefersJeep&&enemy.getType()==EnemyType.JEEP;
            boolean bestPreferred=prefersJeep&&target!=null&&target.getType()==EnemyType.JEEP;
            if(bestPreferred&&!preferred) continue;
            double priority=priority(enemy,enemies);
            if(target==null||preferred&&!bestPreferred||priority>bestPriority
                ||priority==bestPriority&&enemy.getDistanceTraveled()>target.getDistanceTraveled()) {
                target = enemy;
                bestPriority=priority;
            }
        }
        return target;
    }

    private boolean canAttack(Enemy enemy,Point2D origin,boolean night,double time) {
        if(type.isScoutRadar()||hp<=0||enemy.isDead()||enemy.hasReachedEnd()
            ||type.damageMultiplier(enemy.getType())==0||type.targetsAir()&&!aircraftOnMap(enemy)) return false;
        double distance=GroundRange.distanceSquared(enemy.getX()-origin.getX(),enemy.getY()-origin.getY());
        double minimum=type.getMinimumRange(),range=getRange(),vision=getNightVisionRange();
        return distance>=minimum*minimum&&distance<=range*range
            &&(!night||distance<=vision*vision||enemy.isRadarDetected(time));
    }

    private static boolean aircraftOnMap(Enemy enemy) {
        return enemy.getX()>=0&&enemy.getX()<=GameMap.WIDTH;
    }

    private double priority(Enemy enemy,List<Enemy> enemies) {
        if(type==TowerType.ARTILLERY_105) {
            return type.damageMultiplier(enemy.getType());
        }
        if(type!=TowerType.MORTAR_82) return 0;
        double radius=getSplashRadius();
        double radiusSquared=radius*radius;
        int infantryCount=0;
        for(Enemy nearby:enemies) {
            if(nearby.getType().isInfantry()&&!nearby.isDead()&&!nearby.hasReachedEnd()
                &&GroundRange.distanceSquared(nearby.getX()-enemy.getX(),nearby.getY()-enemy.getY())<radiusSquared) {
                infantryCount++;
            }
        }
        return infantryCount;
    }
}
