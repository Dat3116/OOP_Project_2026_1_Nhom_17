package entities;

import java.util.List;

public final class Projectile {
    private static final double HIT_RADIUS = 12;

    private double x;
    private double y;
    private final Enemy target;
    private final int damage;
    private final double speed;
    private final double splashRadius;
    private final TowerType type;

    public Projectile(double x, double y, Enemy target, int damage, double speed) {
        this(x, y, target, damage, speed, 0, TowerType.TRENCH_POST);
    }

    public Projectile(double x, double y, Enemy target, int damage, double speed,
        double splashRadius, TowerType type) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || target == null
            || damage <= 0 || !Double.isFinite(speed) || speed <= 0
            || !Double.isFinite(splashRadius) || splashRadius < 0 || type == null) {
            throw new IllegalArgumentException("Invalid projectile");
        }
        this.x = x;
        this.y = y;
        this.target = target;
        this.damage = damage;
        this.speed = speed;
        this.splashRadius = splashRadius;
        this.type = type;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public Enemy getTarget() {
        return target;
    }

    public TowerType getType() {
        return type;
    }

    public double getSplashRadius() {
        return splashRadius;
    }

    public boolean update(double deltaTime) {
        return update(deltaTime, List.of(target));
    }

    public boolean update(double deltaTime, List<Enemy> enemies) {
        if (!Double.isFinite(deltaTime) || deltaTime < 0) {
            throw new IllegalArgumentException("Invalid time");
        }
        if (enemies == null) {
            throw new IllegalArgumentException("Enemies must not be null");
        }
        if (target.isDead() || target.hasReachedEnd()) {
            return true;
        }

        double dx = target.getX() - x;
        double dy = target.getY() - y;
        double distance = Math.hypot(dx, dy);
        double travel = speed * deltaTime;
        if (distance <= travel + HIT_RADIUS) {
            target.takeDamage(damage);
            if (splashRadius > 0) {
                for (Enemy enemy : enemies) {
                    if (enemy != target && !enemy.isDead() && !enemy.hasReachedEnd()
                        && Math.hypot(enemy.getX() - target.getX(), enemy.getY() - target.getY())
                            <= splashRadius) {
                        enemy.takeDamage(damage);
                    }
                }
            }
            return true;
        }
        if (distance > 0) {
            x += dx / distance * travel;
            y += dy / distance * travel;
        }
        return false;
    }
}
