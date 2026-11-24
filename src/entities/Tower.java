package entities;

import java.awt.geom.Point2D;
import java.util.List;
import map.TowerSlot;

public final class Tower {
    public static final int BUILD_COST = TowerType.TRENCH_POST.getCost();

    private final TowerSlot slot;
    private final TowerType type;
    private int level = 1;
    private int damage;
    private double range;
    private double fireInterval;
    private double splashRadius;
    private double cooldown;

    public Tower(TowerSlot slot) {
        this(slot, TowerType.TRENCH_POST);
    }

    public Tower(TowerSlot slot, TowerType type) {
        if (slot == null) {
            throw new IllegalArgumentException("Tower slot must not be null");
        }
        if (type == null) {
            throw new IllegalArgumentException("Tower type must not be null");
        }
        this.slot = slot;
        this.type = type;
        damage = type.getDamage();
        range = type.getRange();
        fireInterval = type.getFireInterval();
        splashRadius = type.getSplashRadius();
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

    public int getDamage() {
        return damage;
    }

    public double getRange() {
        return range;
    }

    public double getSplashRadius() {
        return splashRadius;
    }

    public int getUpgradeCost() {
        return 45 + (level - 1) * 25;
    }

    public boolean upgrade() {
        if (level >= 3) {
            return false;
        }
        level++;
        damage += type.getUpgradeDamage();
        range += 20;
        fireInterval *= 0.88;
        if (splashRadius > 0) {
            splashRadius += 8;
        }
        return true;
    }

    public Projectile update(double deltaTime, List<Enemy> enemies) {
        if (!Double.isFinite(deltaTime) || deltaTime < 0 || enemies == null) {
            throw new IllegalArgumentException("Invalid tower update");
        }
        cooldown = Math.max(0, cooldown - deltaTime);
        if (cooldown > 0) {
            return null;
        }

        Point2D.Double position = slot.getPosition();
        Enemy target = null;
        for (Enemy enemy : enemies) {
            if (enemy.isDead() || enemy.hasReachedEnd()
                || position.distance(enemy.getX(), enemy.getY()) > range) {
                continue;
            }
            if (target == null || enemy.getDistanceTraveled() > target.getDistanceTraveled()) {
                target = enemy;
            }
        }
        if (target == null) {
            return null;
        }

        cooldown = fireInterval;
        return new Projectile(position.x, position.y, target, damage,
            type.getProjectileSpeed(), splashRadius, type);
    }
}
