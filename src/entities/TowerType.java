package entities;

import java.awt.Color;
import java.awt.event.KeyEvent;

public enum TowerType {
    TRENCH_POST("Trại lính", "TL", KeyEvent.VK_1, 65, 520, 0, 3,new Color(153,183,118),
        new Level(24,155,.90,0,122,42),new Level(32,167,.84,0,145,62),new Level(40,178,.78,0,169,0)),
    MACHINE_GUN("Trung liên", "TL", KeyEvent.VK_2, 80, 720, 0, 5,new Color(119,191,170),
        new Level(15,226,.28,0,95,52),new Level(21,244,.26,0,113,74),new Level(28,262,.24,0,133,0)),
    MORTAR_82("Cối 82 mm", "C", KeyEvent.VK_3, 115, 360, 68, 7,new Color(222,169,91),
        new Level(45,311,1.82,72,112,60),new Level(58,328,1.72,80,133,84),new Level(73,345,1.62,88,155,0)),
    ARTILLERY_105("Pháo 105 mm", "P", KeyEvent.VK_4, 160, 420, 98, 9,new Color(205,112,78),
        new Level(119,386,2.90,0,148,76),new Level(154,404,2.75,0,174,101),new Level(194,421,2.56,0,203,0)),
    RADAR("Radar phòng không", "R", KeyEvent.VK_5, 105, 380, 0, 5,new Color(172,183,132),
        new Level(56,425,1.08,0,105,53),new Level(76,449,1.00,0,127,73),new Level(101,473,.92,0,150,0));

    public record Level(int damage,double range,double interval,double splash,int hp,int upgradeCost) {}

    private final String displayName;
    private final String shortName;
    private final int keyCode;
    private final int cost;
    private final double projectileSpeed;
    private final double minimumRange;
    private final Level[] levels;
    private final int buildSeconds;
    private final Color color;

    TowerType(String displayName,String shortName,int keyCode,int cost,double projectileSpeed,
              double minimumRange,int buildSeconds,Color color,Level... levels) {
        this.displayName = displayName;
        this.shortName = shortName;
        this.keyCode = keyCode;
        this.cost = cost;
        this.projectileSpeed = projectileSpeed;
        this.minimumRange=minimumRange;
        this.levels=levels;
        this.buildSeconds = buildSeconds;
        this.color = color;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getShortName() {
        return shortName;
    }

    public int getKeyCode() {
        return keyCode;
    }

    public boolean isBarracks() {
        return this == TRENCH_POST;
    }

    public boolean targetsAir() { return this==RADAR; }

    public boolean usesShell() { return this==MORTAR_82||this==ARTILLERY_105; }

    public Level stats(int level) { return levels[level-1]; }

    public double damageMultiplier(EnemyType enemy) {
        if(targetsAir()) return enemy.isAirborne()?1:0;
        if(enemy.isAirborne()) return 0;
        return switch(this) {
            case TRENCH_POST -> switch(enemy) {
                case TANK,JEEP -> 0;
                case ELITE -> .90;
                default -> 1;
            };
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
            case RADAR -> 0;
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

    public Color getColor() {
        return color;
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
