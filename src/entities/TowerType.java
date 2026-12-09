package entities;

import java.awt.Color;
import java.awt.event.KeyEvent;

public enum TowerType {
    MACHINE_GUN("Trung liên", "TL", KeyEvent.VK_1, 80, 720, 0, 5,new Color(119,191,170),
        null,
        new Level(15,226,.28,0,95,52),new Level(21,244,.26,0,113,74),new Level(28,262,.24,0,133,0)),
    MORTAR_82("Cối 82 mm", "C", KeyEvent.VK_2, 115, 360, 68, 7,new Color(222,169,91),
        new ExplosionProfile(.60,.47,.85,1.14,.66,.32),
        new Level(45,311,1.82,72,112,60),new Level(58,328,1.72,80,133,84),new Level(73,345,1.62,88,155,0)),
    ARTILLERY_105("Pháo 105 mm", "P", KeyEvent.VK_3, 160, 420, 98, 9,new Color(205,112,78),
        new ExplosionProfile(.29,.13,.75,1,.82,.58),
        new Level(119,386,2.90,52,148,76),new Level(154,404,2.75,58,174,101),new Level(194,421,2.56,64,203,0)),
    RADAR("Radar phòng không", "R", KeyEvent.VK_4, 105, 380, 0, 5,new Color(172,183,132),
        null,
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
    private final ExplosionProfile explosionProfile;

    TowerType(String displayName,String shortName,int keyCode,int cost,double projectileSpeed,
              double minimumRange,int buildSeconds,Color color,ExplosionProfile explosionProfile,Level... levels) {
        this.displayName = displayName;
        this.shortName = shortName;
        this.keyCode = keyCode;
        this.cost = cost;
        this.projectileSpeed = projectileSpeed;
        this.minimumRange=minimumRange;
        this.levels=levels;
        this.buildSeconds = buildSeconds;
        this.color = color;
        this.explosionProfile=explosionProfile;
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

    public boolean targetsAir() { return this==RADAR; }

    public boolean usesShell() { return explosionProfile!=null; }

    ExplosionProfile explosionProfile() { return explosionProfile; }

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
