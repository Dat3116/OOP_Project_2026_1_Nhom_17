package map;

import game.Difficulty;
import java.util.EnumMap;
import java.util.List;
import map.maps.DienBienPhuMap;
import map.maps.PaintedBattlefields;

public final class MapManager {
    private final EnumMap<Difficulty,GameMap> maps=new EnumMap<>(Difficulty.class);

    public List<GameMap> getMaps() {
        return List.of(forDifficulty(Difficulty.EASY),forDifficulty(Difficulty.NORMAL),
            forDifficulty(Difficulty.HARD),forDifficulty(Difficulty.CUSTOM));
    }

    public synchronized GameMap forDifficulty(Difficulty difficulty) {
        return maps.computeIfAbsent(difficulty,mode->switch(mode) {
            case EASY -> PaintedBattlefields.easy();
            case NORMAL -> new DienBienPhuMap();
            case HARD -> PaintedBattlefields.winter();
            case CUSTOM -> PaintedBattlefields.custom();
        });
    }
}
