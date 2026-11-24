package systems;

public class EconomyManager {
    private static final int DEFAULT_GOLD = 200;
    private static final int DEFAULT_BASE_HEALTH = 100;

    private int gold;
    private int baseHealth;

    public EconomyManager() {
        this(DEFAULT_GOLD, DEFAULT_BASE_HEALTH);
    }

    public EconomyManager(int initialGold, int initialBaseHealth) {
        this.gold = Math.max(0, initialGold);
        this.baseHealth = Math.max(0, initialBaseHealth);
    }

    public int getGold() {
        return gold;
    }

    public int getBaseHealth() {
        return baseHealth;
    }

    public void addGold(int amount) {
        if (amount > 0) {
            gold += amount;
        }
    }

    public boolean spendGold(int amount) {
        if (amount < 0 || gold < amount) {
            return false;
        }
        gold -= amount;
        return true;
    }

    public void takeDamage(int damage) {
        if (damage > 0) {
            baseHealth = Math.max(0, baseHealth - damage);
        }
    }

    public boolean isBaseDestroyed() {
        return baseHealth <= 0;
    }
}
