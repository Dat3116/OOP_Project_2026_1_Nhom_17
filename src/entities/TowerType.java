package entities;

import java.awt.event.KeyEvent;

public enum TowerType {
    MACHINE_GUN("Trung liên", KeyEvent.VK_1, 80, 720, 0, 5,
        null,new Level(15,226,.28,0,95,52),new Level(21,244,.26,0,113,74),new Level(28,262,.24,0,133,0)),
    MORTAR_82("Cối 82 mm", KeyEvent.VK_2, 115, 360, 68, 7,
        new ExplosionProfile(.60,.47,.85,1.14,.66,.32,.25),
        new Level(45,311,1.82,72,112,60),new Level(58,328,1.72,80,133,84),new Level(73,345,1.62,88,155,0)),
    ARTILLERY_105("Pháo 105 mm", KeyEvent.VK_3, 160, 420, 98, 9,
        new ExplosionProfile(.29,.13,.75,1,.82,.58,.30),
        new Level(119,386,2.90,52,148,76),new Level(154,404,2.75,58,174,101),new Level(194,421,2.56,64,203,0)),
    RADAR("Radar phòng không", KeyEvent.VK_4, 105, 380, 0, 5,
        null,new Level(56,425,1.08,0,105,53),new Level(76,449,1.00,0,127,73),new Level(101,473,.92,0,150,0)),
    SCOUT_RADAR("Radar trinh sát", KeyEvent.VK_5, 95, 0, 0, 6,
        null,new Level(0,340,4.0,0,95,52,1.5),new Level(0,395,3.8,0,115,75,1.8),new Level(0,450,3.6,0,138,0,2.1));

    public record Level(int damage,double range,double interval,double splash,int hp,int upgradeCost,
                        double detectionMemorySeconds) {
        public Level(int damage,double range,double interval,double splash,int hp,int upgradeCost) {
            this(damage,range,interval,splash,hp,upgradeCost,0);
        }
    }

    public static final int SCOUT_SCAN_DEGREES=120;
    private static final double NIGHT_VISION_MULTIPLIER=.60;

    private final String displayName;
    private final int keyCode;
    private final int cost;
    private final double projectileSpeed;
    private final double minimumRange;
    private final Level[] levels;
    private final int buildSeconds;
    private final ExplosionProfile explosion;

    TowerType(String displayName,int keyCode,int cost,double projectileSpeed,
              double minimumRange,int buildSeconds,ExplosionProfile explosion,Level... levels) {
        this.displayName = displayName;
        this.keyCode = keyCode;
        this.cost = cost;
        this.projectileSpeed = projectileSpeed;
        this.minimumRange=minimumRange;
        this.levels=levels;
        this.buildSeconds = buildSeconds;
        this.explosion = explosion;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean targetsAir() { return this==RADAR; }

    public boolean isScoutRadar() { return this==SCOUT_RADAR; }

    public double nightVisionRange(double attackRange) {
        return targetsAir()?attackRange:attackRange*NIGHT_VISION_MULTIPLIER;
    }

    public boolean usesShell() { return explosion!=null; }

    ExplosionProfile explosionProfile() { return explosion; }

    public Level stats(int level) { return levels[level-1]; }

    public double damageMultiplier(EnemyType enemy) {
        if(targetsAir()) return enemy.isAirborne()?1:0;
        if(enemy.isAirborne()) return 0;
        return switch(this) {
            case MACHINE_GUN -> switch(enemy) {
                case TANK -> 0;
                case JEEP -> .32;
                case ELITE -> .88;
                default -> 1;
            };
            case MORTAR_82 -> switch(enemy) {
                case NORMAL -> 1.18;
                case SCOUT -> 1.28;
                case ELITE -> 1.14;
                case TANK -> .32;
                case JEEP -> .74;
                default -> 1;
            };
            case ARTILLERY_105 -> switch(enemy) {
                case TANK -> 1.42;
                case JEEP -> 1.18;
                case SCOUT -> 1.00;
                case ELITE -> 1.08;
                default -> .94;
            };
            case RADAR,SCOUT_RADAR -> 0;
        };
    }

    public int damageAgainst(EnemyType enemy,double damage) {
        return (int)Math.round(damage*damageMultiplier(enemy));
    }
    public int getCost() {
        return cost;
    }

    public int getDamage() {
        return stats(1).damage();
    }

    public double getRange() {
        return stats(1).range();
    }

    public double getMinimumRange() {
        return minimumRange;
    }

    public double getFireInterval() {
        return stats(1).interval();
    }

    public double getProjectileSpeed() {
        return projectileSpeed;
    }

    public double getSplashRadius() {
        return stats(1).splash();
    }

    public int getBuildSeconds() {
        return buildSeconds;
    }

    public static TowerType forKey(int keyCode) {
        for (TowerType type : values()) {
            if (type.keyCode == keyCode) {
                return type;
            }
        }
        return null;
    }
}
