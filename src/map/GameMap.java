package map;

import java.awt.geom.Point2D;
import java.util.Collections;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public abstract class GameMap {
    public static final int WIDTH=1280,HEIGHT=720;
    private final String id,backgroundResource;
    private final List<Path> paths;
    private final List<TowerSlot> towerSlots;

    protected GameMap(String id,String backgroundResource,
        List<Path> paths,List<TowerSlot> towerSlots) {
        this.id=id;
        this.backgroundResource=backgroundResource;
        this.paths=Collections.unmodifiableList(new ArrayList<>(paths));
        this.towerSlots=Collections.unmodifiableList(new ArrayList<>(towerSlots));
        validateLayout();
    }

    public String getId() { return id; }
    public String getBackgroundResource() { return backgroundResource; }
    public List<Path> getPaths() { return paths; }
    public List<TowerSlot> getTowerSlots() { return towerSlots; }

    public TowerSlot findSlot(Point2D point) {
        for(TowerSlot slot:towerSlots) if(slot.contains(point)) return slot;
        return null;
    }

    public void resetSlots() { for(TowerSlot slot:towerSlots) slot.release(); }

    private void validateLayout() {
        if(paths.isEmpty()) throw new IllegalArgumentException("Map needs a path");
        Set<String> slotIds=new HashSet<>();
        for(TowerSlot slot:towerSlots)
            if(!slotIds.add(slot.getId())) throw new IllegalArgumentException("Duplicate slot ID");
    }
}
