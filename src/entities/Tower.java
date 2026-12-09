package entities;

import java.awt.geom.Point2D;
import java.util.List;
import map.TowerSlot;
import map.GroundRange;

public final class Tower {
    private static final int MAX_LEVEL=3,UPGRADE_REFUND_PERCENT=35;
    private static final double REPAIR_COST_SHARE=.32;

    private final TowerSlot slot;
    private final TowerType type;
    private int level = 1;
    private double cooldown;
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
        return fire(deltaTime,targetInRange(enemies,position),launch);
    }

    public Projectile fire(double deltaTime,Enemy target,Point2D launch) {
        return fire(deltaTime,target,launch,1.0,1.0);
    }

    public Projectile fire(double deltaTime,Enemy target,Point2D launch,double damageMultiplier,double splashMultiplier) {
        if (!Double.isFinite(deltaTime) || deltaTime < 0) {
            throw new IllegalArgumentException("Invalid tower update");
        }
        cooldown = Math.max(0, cooldown - deltaTime);
        if (cooldown > 0||target==null) {
            return null;
        }
        cooldown=getFireInterval();
        int dmg=Math.max(1,(int)Math.round(getDamage()*damageMultiplier));
        double splash=getSplashRadius()*splashMultiplier;
        return new Projectile(launch.getX(),launch.getY(),target,dmg,
            type.getProjectileSpeed(),splash,type);
    }

    public Enemy targetInRange(List<Enemy> enemies) {
        return targetInRange(enemies,slot.getPosition());
    }

    public Enemy targetInRange(List<Enemy> enemies,Point2D position) {
        return targetInRange(enemies,position,getRange());
    }

    public Enemy targetInRange(List<Enemy> enemies,Point2D position,double range) {
        double minimum=type.getMinimumRange();
        Enemy target = null;
        double bestPriority=-1;
        boolean prefersJeep=type==TowerType.MORTAR_82;
        for (Enemy enemy : enemies) {
            double dx=enemy.getX()-position.getX(),dy=enemy.getY()-position.getY();
            double distance=GroundRange.distanceSquared(dx,dy);
            if (enemy.isDead() || enemy.hasReachedEnd() || type.damageMultiplier(enemy.getType())==0
                || (type.targetsAir()&&(enemy.getX()<0||enemy.getX()>map.GameMap.WIDTH))
                || distance<minimum*minimum || distance>range*range) {
                continue;
            }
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

    private double priority(Enemy enemy,List<Enemy> enemies) {
        if(type==TowerType.ARTILLERY_105) {
            return type.damageMultiplier(enemy.getType());
        }
        if(type!=TowerType.MORTAR_82) return 0;
        int expected=Math.min(enemy.getHp(),type.damageAgainst(enemy.getType(),getDamage()));
        for(Enemy nearby:enemies) {
            if(nearby!=enemy&&!nearby.isDead()&&!nearby.hasReachedEnd()) {
                expected+=Math.min(nearby.getHp(),Projectile.splashDamage(type,getDamage(),getSplashRadius(),enemy,nearby));
            }
        }
        return expected;
    }
}
