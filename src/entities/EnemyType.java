package entities;
public enum EnemyType {

    NORMAL(100, 2.0, 10), // linh thong thuong 
    SCOUT(60, 4.0, 15), // trinh sat
    ELITE(180,2.0,20), // tinh nhue
    TANK(300, 1.0, 30); // Tank 

    private final int maxHp;
    private final double speed;
    private final int reward;

    EnemyType(int maxHp, double speed, int reward) {
        this.maxHp = maxHp;
        this.speed = speed;
        this.reward = reward;
    }

    public int getMaxHp() {
        return maxHp;
    }

    public double getSpeed() {
        return speed;
    }

    public int getReward() {
        return reward;
    }
}