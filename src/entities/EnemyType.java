package entities;
public enum EnemyType {

    NORMAL(77,1.72,7,5,1.55,73),
    SCOUT(51,2.95,8,4,1.38,64),
    ELITE(144,1.58,11,8,1.68,82),
    TANK(318,.94,23,18,2.05,0),
    JEEP(123,2.38,13,11,.99,140),
    AIRCRAFT(106,2.9,18,21,0,0);

    private final int maxHp;
    private final double speed;
    private final int reward;
    private final int attackDamage;
    private final double attackInterval,attackRange;

    EnemyType(int maxHp,double speed,int reward,int attackDamage,double attackInterval,double attackRange) {
        this.maxHp = maxHp;
        this.speed = speed;
        this.reward = reward;
        this.attackDamage=attackDamage;
        this.attackInterval=attackInterval;
        this.attackRange=attackRange;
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

    public int getAttackDamage() { return attackDamage; }
    public double getAttackInterval() { return attackInterval; }
    public double getAttackRange() { return attackRange; }

    public boolean isAirborne() { return this==AIRCRAFT; }

    public boolean isInfantry() { return this==NORMAL||this==SCOUT||this==ELITE; }
}
