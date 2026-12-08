package entities;

import java.awt.geom.Point2D;
import java.util.List;
import java.util.Objects;
import map.Path;

public class Enemy {
    private static final double FRAMES_PER_SECOND = 60.0;

    private final EnemyType type;
    private final int maxHp;
    private final double speed;
    private final int reward;
    private final int attackDamage;
    private final Path path;

    private double x;
    private double y;
    private double distance;
    private int hp;
    private boolean reachedEnd;
    private double detectedUntil;
    private double scanStartX=Double.NaN,scanStartY=Double.NaN;

    public record Modifiers(double health,double speed,double damage) {
        public static final Modifiers BASE=new Modifiers(1,1,1);
    }

    public Enemy(EnemyType type, double x, double y) {
        this(type,x,y,Modifiers.BASE);
    }

    protected Enemy(EnemyType type,double x,double y,Modifiers modifiers) {
        this(type,new Point2D.Double(x,y),null,false,modifiers);
    }

    public Enemy(EnemyType type, Path path) {
        this(type,path,Modifiers.BASE);
    }

    public Enemy(EnemyType type,Path path,Modifiers modifiers) {
        this(type,startOf(path),Objects.requireNonNull(path,"path"),false,modifiers);
    }

    public Enemy(EnemyType type, List<Point2D.Double> waypoints) {
        this(type,startOf(waypoints),pathFrom(waypoints),waypoints.size()==1,Modifiers.BASE);
    }

    private Enemy(EnemyType type,Point2D.Double start,Path path,boolean reachedEnd,Modifiers modifiers) {
        this.type = Objects.requireNonNull(type, "type");
        if (start == null || !Double.isFinite(start.x) || !Double.isFinite(start.y)) {
            throw new IllegalArgumentException("Invalid start point");
        }
        maxHp = (int)Math.round(type.getMaxHp()*modifiers.health());
        hp = maxHp;
        speed = type.getSpeed()*FRAMES_PER_SECOND*modifiers.speed();
        reward = type.getReward();
        attackDamage=(int)Math.round(type.getAttackDamage()*modifiers.damage());
        this.path = path;
        x = start.x;
        y = start.y;
        this.reachedEnd = reachedEnd;
    }

    private static Point2D.Double startOf(Path path) {
        return Objects.requireNonNull(path, "path").getStart();
    }

    private static Point2D.Double startOf(List<Point2D.Double> waypoints) {
        if (waypoints == null || waypoints.isEmpty()) {
            throw new IllegalArgumentException("Path must not be empty");
        }
        Point2D.Double start = waypoints.get(0);
        if (start == null) {
            throw new IllegalArgumentException("Path contains a null point");
        }
        return new Point2D.Double(start.x, start.y);
    }

    private static Path pathFrom(List<Point2D.Double> waypoints) {
        return waypoints.size() == 1 ? null : new Path(waypoints);
    }

    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }
        hp = Math.max(0, hp - damage);
    }

    public boolean isDead() {
        return hp <= 0;
    }

    public boolean isRadarDetected(double simulationTime) {
        return simulationTime<detectedUntil;
    }

    void markRadarDetected(double until) {
        if(until>detectedUntil) detectedUntil=until;
    }

    public void rememberScanPosition() {
        scanStartX=getX();
        scanStartY=getY();
    }

    double scanStartX() { return Double.isNaN(scanStartX)?getX():scanStartX; }
    double scanStartY() { return Double.isNaN(scanStartY)?getY():scanStartY; }

    public EnemyType getType() {
        return type;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getAltitude() {
        return type.isAirborne()?PatrolAircraft.ALTITUDE:0;
    }

    public int getHp() {
        return hp;
    }

    public int getMaxHp() {
        return maxHp;
    }

    public double getSpeed() {
        return speed;
    }

    public double getDistanceTraveled() {
        return distance;
    }

    public int getReward() {
        return reward;
    }

    public int getAttackDamage() { return attackDamage; }

    public double getRouteHeading() {
        return path==null?Double.NaN:path.getForwardHeading(distance);
    }

    public void move(double deltaTime) {
        if (!Double.isFinite(deltaTime) || deltaTime < 0) {
            throw new IllegalArgumentException("Invalid time");
        }
        if (path == null || isDead() || reachedEnd || deltaTime == 0) {
            return;
        }

        distance = Math.min(path.getLength(), distance + speed * deltaTime);
        Point2D.Double position = path.getPointAtDistance(distance);
        x = position.x;
        y = position.y;
        reachedEnd = distance >= path.getLength();
    }

    public boolean hasReachedEnd() {
        return reachedEnd;
    }

    public void update(double deltaTime) {
        move(deltaTime);
    }
}
