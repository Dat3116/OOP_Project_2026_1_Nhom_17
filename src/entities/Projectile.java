package entities;

import java.util.List;
import map.GroundRange;

public final class Projectile {
    private static final double HIT_RADIUS = 12;
    private static final double MISSILE_TURN_RATE = 2.55;
    private static final double MISSILE_LIFETIME = 3.1;

    private double x;
    private double y;
    private final Enemy target;
    private final int damage;
    private final double speed;
    private final double splashRadius;
    private final TowerType type;
    private double heading, previousTargetX, missileAge;
    private boolean impacted;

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
        if (type.targetsAir()) {
            previousTargetX = target.getX();
            heading = Math.atan2(getTargetY() - y, previousTargetX - x);
        }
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

    public double getTargetY() {
        return target.getY()-(type.targetsAir()?PatrolAircraft.ALTITUDE:0);
    }

    public double getHeading() {
        return type.targetsAir() ? heading : Math.atan2(getTargetY() - y, target.getX() - x);
    }

    public TowerType getType() {
        return type;
    }

    public double getSplashRadius() {
        return splashRadius;
    }

    public boolean hasImpacted() { return impacted; }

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
        if (target.hasReachedEnd()||target.isDead()&&splashRadius==0) {
            return true;
        }
        if (type.targetsAir()) {
            return updateMissile(deltaTime);
        }

        double dx = target.getX() - x;
        double dy = getTargetY() - y;
        double distance = Math.hypot(dx, dy);
        double travel = speed * deltaTime;
        if (distance <= travel + HIT_RADIUS) {
            impacted=true;
            target.takeDamage(type.damageAgainst(target.getType(),damage));
            if (splashRadius > 0) {
                for (Enemy enemy : enemies) {
                    if (enemy!=target&&!enemy.isDead()&&!enemy.hasReachedEnd()) {
                        enemy.takeDamage(splashDamage(type,damage,splashRadius,target,enemy));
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

    static int splashDamage(TowerType type,int damage,double radius,Enemy center,Enemy enemy) {
        double distance=GroundRange.distanceSquared(enemy.getX()-center.getX(),enemy.getY()-center.getY());
        if(distance>radius*radius) return 0;
        double fraction=Math.sqrt(distance)/radius;
        return type.damageAgainst(enemy.getType(),damage*(.80-.32*fraction));
    }

    private boolean updateMissile(double deltaTime) {
        double targetX = target.getX();
        double dx = targetX - x, dy = getTargetY() - y;
        double step = Math.min(deltaTime, MISSILE_LIFETIME - missileAge);
        double targetSpeed = deltaTime == 0 ? 0 : (targetX - previousTargetX) / deltaTime;
        targetSpeed = Math.max(-target.getSpeed(), Math.min(target.getSpeed(), targetSpeed));
        previousTargetX = targetX;

        double lookAhead = Math.min(.6, .55 * Math.hypot(dx, dy) / speed);
        double desired = Math.atan2(dy, dx + targetSpeed * lookAhead);
        double difference = Math.IEEEremainder(desired - heading, 2 * Math.PI);
        double adjustment = difference * -Math.expm1(-12 * step);
        double maxTurn = MISSILE_TURN_RATE * step;
        double turn = Math.max(-maxTurn, Math.min(maxTurn, adjustment));
        double travelHeading = heading + turn / 2;
        heading = Math.IEEEremainder(heading + turn, 2 * Math.PI);

        double vx = Math.cos(travelHeading), vy = Math.sin(travelHeading);
        double travel = speed * step;
        double closest = Math.max(0, Math.min(travel, dx * vx + dy * vy));
        if (Math.hypot(dx - vx * closest, dy - vy * closest) <= HIT_RADIUS) {
            impacted=true;
            target.takeDamage(type.damageAgainst(target.getType(),damage));
            return true;
        }
        x += vx * travel;
        y += vy * travel;
        missileAge += step;
        return missileAge >= MISSILE_LIFETIME;
    }
}
