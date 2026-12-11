package map;

import java.awt.geom.Point2D;
import java.util.Collections;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public abstract class GameMap {
    public static final int WIDTH=1280,HEIGHT=720;
    private final String id;
    private final AmbientScene scene;
    private final Point2D.Double basePosition;
    private final List<Path> paths;
    private final List<TowerSlot> towerSlots;
    private final List<Trench> trenches;

    protected GameMap(String id,AmbientScene scene,
        List<Path> paths,List<TowerSlot> towerSlots,List<Trench> trenches,Point2D.Double basePosition) {
        this.id=id;
        this.scene=scene;
        this.paths=Collections.unmodifiableList(new ArrayList<>(paths));
        this.towerSlots=Collections.unmodifiableList(new ArrayList<>(towerSlots));
        this.trenches=Collections.unmodifiableList(new ArrayList<>(trenches));
        validateLayout();
        Point2D.Double end=paths.get(0).getEnd();
        this.basePosition=basePosition==null?new Point2D.Double(end.x+10,end.y-18)
            :new Point2D.Double(basePosition.x,basePosition.y);
    }

    public String getId() { return id; }
    public String getBackgroundResource() { return scene.getBackgroundResource(); }
    public AmbientScene getAmbientScene() { return scene; }
    public Point2D.Double getBasePosition() { return new Point2D.Double(basePosition.x,basePosition.y); }
    public List<Path> getPaths() { return paths; }
    public List<TowerSlot> getTowerSlots() { return towerSlots; }
    public List<Trench> getTrenches() { return trenches; }

    public TowerSlot findSlot(Point2D point) {
        for(TowerSlot slot:towerSlots) if(slot.contains(point)) return slot;
        return null;
    }

    public Trench findTrench(String trenchId) {
        for(Trench trench:trenches) if(trench.getId().equals(trenchId)) return trench;
        return null;
    }

    public void resetSlots() { for(TowerSlot slot:towerSlots) slot.release(); }

    private void validateLayout() {
        if(paths.isEmpty()) throw new IllegalArgumentException("Map needs a path");
        Set<String> trenchIds=new HashSet<>();
        for(Trench trench:trenches) if(!trenchIds.add(trench.getId())) throw new IllegalArgumentException("Duplicate trench ID");
        Set<String> slotIds=new HashSet<>();
        for(TowerSlot slot:towerSlots)
            if(!slotIds.add(slot.getId())) throw new IllegalArgumentException("Duplicate slot ID");
        for(Trench trench:trenches)
            for(TrenchEntryPoint entry:trench.getEntries())
                if(towerSlots.stream().noneMatch(slot->slot.canBuildBarracks()&&slot.getId().equals(entry.sourceId())))
                    throw new IllegalArgumentException("Unknown barracks for "+entry.id());
    }
}
