package game;

import entities.TowerType;
import java.util.List;
import java.util.Objects;

public record BattleConfiguration(Difficulty difficulty,RiskConfiguration risk) {
    private static final List<TowerType> EASY_TOWERS=List.of(TowerType.MACHINE_GUN,TowerType.MORTAR_82);
    private static final List<TowerType> ALL_TOWERS=List.of(TowerType.values());

    public BattleConfiguration {
        Objects.requireNonNull(difficulty);
        Objects.requireNonNull(risk);
        if(difficulty!=Difficulty.CUSTOM) risk=RiskConfiguration.NONE;
    }

    public boolean allows(TowerType type) {
        return type!=null&&type!=risk.bannedTower()&&(difficulty!=Difficulty.EASY||EASY_TOWERS.contains(type));
    }

    public List<TowerType> availableTowers() {
        if(difficulty==Difficulty.EASY) return EASY_TOWERS;
        return risk.bannedTower()==null?ALL_TOWERS:ALL_TOWERS.stream().filter(this::allows).toList();
    }
}
