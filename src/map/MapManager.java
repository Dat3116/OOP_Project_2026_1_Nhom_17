package map;

import java.util.List;
import map.maps.DienBienPhuMap;

public final class MapManager {
    private final GameMap map=new DienBienPhuMap();
    public List<GameMap> getMaps() { return List.of(map); }
}
