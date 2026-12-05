package game;

import entities.Enemy;
import entities.EnemyType;
import entities.TowerType;
import java.util.ArrayList;
import java.util.List;

final class CombatBalance {
    static final int CONSTRUCTION_LIMIT=3,HARD_TOWER_LIMIT=8;

    private CombatBalance() {}

    record Settings(int gold,int baseHp,double firstWaveDelay,double intermission,double spawnPace,
                    double enemyHealth,double enemySpeed,double enemyDamage,int airPasses,double tankRange) {}
    record Spawn(EnemyType type,double delayAfter) {}
    record Wave(double health,double damage,int clearGold,List<Spawn> spawns) {
        Enemy.Modifiers modifiers(Settings settings,int wave) {
            double advance=Math.min(1,(wave-1)/4.0);
            double difficultyHealth=settings.enemyHealth();
            double difficultyDamage=settings.enemyDamage();
            if(difficultyHealth>1) difficultyHealth=1+(difficultyHealth-1)*advance;
            if(difficultyDamage>1) difficultyDamage=1+(difficultyDamage-1)*advance;
            double waveSpeed=wave<=3?.85:.95;
            return new Enemy.Modifiers(health*difficultyHealth,settings.enemySpeed()*waveSpeed,damage*difficultyDamage);
        }

        boolean includesAircraft() {
            return spawns.stream().anyMatch(spawn->spawn.type()==EnemyType.AIRCRAFT);
        }
    }
    record SquadStats(int hp,double recoveryPerSecond,double reinforcementSeconds) {}

    private static final List<Wave> WAVES=List.of(
        wave(.91,.90,40,.70,1.92,"NNNS NNS NNS"),
        wave(.95,.95,49,.69,1.88,"NNJ NSS NNE NSJ"),
        wave(1,1,48,.65,1.75,"NNE TSN SNJ NNA SNE"),
        wave(1.05,1.03,53,.60,1.64,"NNNS SNNE NJEN SST SNA"),
        wave(1.10,1.06,57,.57,1.57,"SNNNE NJEN TSES ANNJ TESA"),
        wave(1.15,1.10,62,.55,1.51,"SNSNE JNNES TENJA SSNT NNTEA"),
        wave(1.20,1.14,67,.53,1.48,"NNNES JSSEN TENTS TANJ SEJT NSNA"),
        wave(1.26,1.20,0,.51,1.42,"NNNES NSJEN TTNSE JANET STNSJ ANETA")
    );
    private static final List<SquadStats> SQUADS=List.of(
        new SquadStats(40,10,8.5),new SquadStats(48,12,7.5),new SquadStats(58,14,6.5)
    );
    private static final Settings EASY=new Settings(250,12,7,9,1.17,.86,.94,.76,2,165);
    private static final Settings NORMAL=new Settings(235,10,6,7,1,1,1,1,3,195);
    private static final Settings HARD=new Settings(225,8,5,6,.88,1.13,1.04,1.17,3,230);

    static Settings settings(Difficulty difficulty) {
        return switch(difficulty) {
            case EASY -> EASY;
            case NORMAL -> NORMAL;
            case HARD -> HARD;
        };
    }

    static int waveCount() { return WAVES.size(); }
    static Wave wave(int number) { return WAVES.get(number-1); }
    static SquadStats squad(int level) { return SQUADS.get(level-1); }

    static int towerLimit(Difficulty difficulty,TowerType type) {
        if(difficulty==Difficulty.EASY) return Integer.MAX_VALUE;
        return switch(type) {
            case TRENCH_POST -> 4;
            case MACHINE_GUN -> 3;
            case MORTAR_82,RADAR -> difficulty==Difficulty.HARD?2:3;
            case ARTILLERY_105 -> difficulty==Difficulty.HARD?1:2;
        };
    }

    private static Wave wave(double health,double damage,int clearGold,double withinGroup,double betweenGroups,String groups) {
        List<Spawn> spawns=new ArrayList<>();
        for(String group:groups.split(" ")) {
            for(int i=0;i<group.length();i++) {
                EnemyType type=switch(group.charAt(i)) {
                    case 'N' -> EnemyType.NORMAL;
                    case 'S' -> EnemyType.SCOUT;
                    case 'E' -> EnemyType.ELITE;
                    case 'J' -> EnemyType.JEEP;
                    case 'T' -> EnemyType.TANK;
                    case 'A' -> EnemyType.AIRCRAFT;
                    default -> throw new IllegalArgumentException("Unknown enemy in wave "+group);
                };
                spawns.add(new Spawn(type,i==group.length()-1?betweenGroups:withinGroup));
            }
        }
        return new Wave(health,damage,clearGold,List.copyOf(spawns));
    }
}
