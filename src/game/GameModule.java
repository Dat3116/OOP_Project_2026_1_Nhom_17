package game;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import map.GameMap;
import map.TowerSlot;

public interface GameModule {
    default void onMapStarted(GameMap map) {}
    default void onSessionEnded() {}
    default void onMatchFinished(GameState result) {}
    default int getEnemyCount() { return 0; }
    default void update(double deltaSeconds) {}
    default void renderGround(Graphics2D g) {}
    default void renderWorld(Graphics2D g) {}
    default void renderOverlay(Graphics2D g) {}
    default void onSlotSelected(TowerSlot slot) {}
    default boolean onPointerPressed(Point2D.Double point,int button) { return false; }
    default boolean onKeyPressed(int keyCode) { return false; }
}
