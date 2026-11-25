package entities;

import java.awt.Color;
import java.awt.event.KeyEvent;

public enum TowerType {
    TRENCH_POST("Hỏa điểm", "HP", KeyEvent.VK_1, 60, 25, 175, 0.8, 520, 0, 15, 3,
        new Color(153, 183, 118)),
    MACHINE_GUN("Trung liên", "TL", KeyEvent.VK_2, 85, 12, 210, 0.26, 720, 0, 6, 7,
        new Color(119, 191, 170)),
    MORTAR_82("Cối 82 mm", "C", KeyEvent.VK_3, 130, 72, 320, 2.1, 360, 52, 22, 10,
        new Color(222, 169, 91)),
    ARTILLERY_105("Pháo 105 mm", "P", KeyEvent.VK_4, 200, 140, 430, 3.4, 420, 76, 35, 15,
        new Color(205, 112, 78));

    private final String displayName;
    private final String shortName;
    private final int keyCode;
    private final int cost;
    private final int damage;
    private final double range;
    private final double fireInterval;
    private final double projectileSpeed;
    private final double splashRadius;
    private final int upgradeDamage;
    private final int buildSeconds;
    private final Color color;

    TowerType(String displayName, String shortName, int keyCode, int cost, int damage,
        double range, double fireInterval, double projectileSpeed, double splashRadius,
        int upgradeDamage, int buildSeconds, Color color) {
        this.displayName = displayName;
        this.shortName = shortName;
        this.keyCode = keyCode;
        this.cost = cost;
        this.damage = damage;
        this.range = range;
        this.fireInterval = fireInterval;
        this.projectileSpeed = projectileSpeed;
        this.splashRadius = splashRadius;
        this.upgradeDamage = upgradeDamage;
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

    public int getCost() {
        return cost;
    }

    public int getDamage() {
        return damage;
    }

    public double getRange() {
        return range;
    }

    public double getFireInterval() {
        return fireInterval;
    }

    public double getProjectileSpeed() {
        return projectileSpeed;
    }

    public double getSplashRadius() {
        return splashRadius;
    }

    public int getUpgradeDamage() {
        return upgradeDamage;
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
