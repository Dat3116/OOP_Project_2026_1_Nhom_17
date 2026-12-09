package game;

import entities.Enemy;
import entities.EnemyType;
import entities.TowerType;
import java.util.ArrayList;
import java.util.List;

final class CombatBalance {
    static final int CONSTRUCTION_LIMIT=3,HARD_TOWER_LIMIT=10;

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
            return new Enemy.Modifiers(health*difficultyHealth,settings.enemySpeed(),damage*difficultyDamage);
        }

        boolean includesAircraft() {
            return spawns.stream().anyMatch(spawn->spawn.type()==EnemyType.AIRCRAFT);
        }
    }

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
    private static final List<Wave> EASY_WAVES=List.of(
        wave(.91,.90,40,.80,2.05,"NNNS NNS NNS"),
        wave(.94,.90,49,.79,2,"NNN NSS NNE NSJ"),
        wave(.97,.93,48,.76,1.91,"NNN NSS SNJ SNE"),
        wave(1,.94,53,.74,1.88,"NNNS SNNE NJEN SNJ"),
        wave(1.04,.97,57,.68,1.82,"SNNNE NJEN JSES NNJ"),
        wave(1.07,1,62,.65,1.72,"SNSNE JNNES SENJ SSNJ"),
        wave(1.11,1.03,67,.61,1.69,"NNNES JSSEN JENS SEJJ NSNE"),
        wave(1.16,1.07,0,.58,1.66,"NNNES NSJEN JSNSE JENJ SSNSJ")
    );
    private static final List<Wave> HARD_WAVES=List.of(
        wave(.91,.90,46,.70,1.92,"NNNS NNS NNS"),
        wave(.95,.95,54,.69,1.88,"NNJ NSS NNE NSJ"),
        wave(1,1,55,.51,1.48,"NNSE TSNJ NNA SNE"),
        wave(1.05,1.03,58,.47,1.42,"NNNS SNJE NSTN JNEA"),
        wave(1.10,1.06,66,.45,1.37,"SNNNE JJEN TSEN ANNJ TESA"),
        wave(1.15,1.10,72,.43,1.32,"SNSNE JNNES TEJNA ENJS NNTEA"),
        wave(1.20,1.14,80,.41,1.32,"NNNES JSSEN JENTS TANJ SEJT NSNA"),
        wave(1.26,1.20,0,.40,1.27,"NNNES NSJEN TJNSE JANET STNSJ ANETA")
    );
    private static final List<Wave> CUSTOM_WAVES=List.of(
        wave(1.02,1.02,52,.58,1.76,"NNNS NNE NNS"),
        wave(1.08,1.06,56,.60,1.68,"NNE NSJ NNE NSJ"),
        wave(1.12,1.10,58,.58,1.62,"NNE TSN SNJ NNA SNE"),
        wave(1.18,1.14,62,.54,1.52,"NNNS SNNE NJEN SST SNA"),
        wave(1.24,1.18,66,.51,1.45,"SNNNE NJEN TSES ANNJ TESA"),
        wave(1.30,1.22,72,.49,1.40,"SNSNE JNNES TENJA SSNT NNTEA"),
        wave(1.36,1.26,78,.47,1.35,"NNNES JSSEN TENTS TANJ SEJT NSNA"),
        wave(1.44,1.32,84,.44,1.28,"NNNES NSJEN TTNSE JANET STNSJ ANETA"),
        wave(1.54,1.38,90,.42,1.22,"NNNES JTSEN EJTNS TANJE STNSJ ANETA JTE"),
        wave(1.65,1.44,96,.40,1.16,"ENNES JTSEN TENTS TANJE STNSJ ANETA TJEA"),
        wave(1.76,1.50,104,.38,1.10,"ENNES JTSEN TTNSE JANET STNSJ ANETA TJEAS JT"),
        wave(1.88,1.58,0,.36,1.04,"ENNES JTSEN TTNSE JANET STNSJ ANETA TJEAS JTEA")
    );
    private static final Settings EASY=new Settings(280,15,7,9,1.03,.84,.94,.75,0,165);
    private static final Settings NORMAL=new Settings(235,10,6,7,1,1,1,1,3,195);
    private static final Settings HARD=new Settings(315,10,8,8,.96,1.06,1.04,1.11,3,197);
    private static final Settings CUSTOM=new Settings(310,8,7,7,.90,1.24,1.09,1.22,4,215);

    static Settings settings(Difficulty difficulty) {
        return switch(difficulty) {
            case EASY -> EASY;
            case NORMAL -> NORMAL;
            case HARD -> HARD;
            case CUSTOM -> CUSTOM;
        };
    }

    static int waveCount() { return WAVES.size(); }
    static int waveCount(Difficulty difficulty) {
        return difficulty==Difficulty.CUSTOM?CUSTOM_WAVES.size():WAVES.size();
    }
    static Wave wave(int number) { return WAVES.get(number-1); }
    static Wave wave(Difficulty difficulty,int number) {
        return (switch(difficulty) {
            case EASY -> EASY_WAVES;
            case NORMAL -> WAVES;
            case HARD -> HARD_WAVES;
            case CUSTOM -> CUSTOM_WAVES;
        }).get(number-1);
    }

    static int route(Difficulty difficulty,int wave,int groundIndex,int totalIndex,int paths) {
        if(difficulty==Difficulty.HARD) {
            int lane=wave<3?groundIndex/2:groundIndex%5<3?groundIndex:wave-1;
            return (lane+wave-1)%paths;
        }
        return totalIndex%paths;
    }

    static int towerLimit(Difficulty difficulty,TowerType type) {
        if(difficulty==Difficulty.EASY) return Integer.MAX_VALUE;
        return switch(type) {
            case MACHINE_GUN -> 3;
            case MORTAR_82,RADAR -> difficulty==Difficulty.HARD?2:3;
            case ARTILLERY_105 -> 2;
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
