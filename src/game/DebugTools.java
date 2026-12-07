package game;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import map.MapRenderer;
import map.Path;
import map.TowerSlot;

public final class DebugTools implements GameModule {
    private static final int RANGE=105;
    private final Game game;
    private final Set<TowerSlot> markers=new HashSet<>();
    private Path enemyPath;
    private double enemyDistance;

    public DebugTools(Game game) { this.game=game; }

    @Override public void onSessionEnded() {
        markers.clear();
        enemyPath=null;
    }

    @Override public int getEnemyCount() { return enemyPath==null?0:1; }

    @Override public void update(double seconds) {
        if(!game.isDebug()) return;
        if(enemyPath==null) return;
        enemyDistance+=seconds*85;
        if(enemyDistance>=enemyPath.getLength()) enemyDistance=0;
    }

    @Override public boolean onPointerPressed(Point2D.Double point,int button) {
        if(!game.isDebug()||button!=MouseEvent.BUTTON3) return false;
        TowerSlot slot=game.getCurrentMap().findSlot(point);
        if(slot==null||slot.isOccupied()) return false;
        if(!markers.remove(slot)) markers.add(slot);
        return true;
    }

    @Override public boolean onKeyPressed(int key) {
        if(!game.isDebug()||key!=KeyEvent.VK_E) return false;
        List<Path> paths=game.getCurrentMap().getPaths();
        int next=enemyPath==null?0:paths.indexOf(enemyPath)+1;
        enemyPath=next<paths.size()?paths.get(next):null;
        enemyDistance=0;
        return true;
    }

    @Override public void renderWorld(Graphics2D g) {
        if(!game.isDebug()) return;
        Point2D.Double enemy=enemyPath==null?null:enemyPath.getPointAtDistance(enemyDistance);
        for(TowerSlot slot:markers) {
            if(slot.isOccupied()) continue;
            Point2D.Double p=slot.getPosition();
            int x=(int)p.x,y=(int)p.y;
            g.setColor(new Color(120,210,235,48));
            g.fillOval(x-RANGE,y-RANGE,RANGE*2,RANGE*2);
            g.setColor(Color.CYAN);
            g.drawOval(x-RANGE,y-RANGE,RANGE*2,RANGE*2);
            g.fillRect(x-8,y-13,16,13);
            if(enemy!=null&&p.distance(enemy)<=RANGE) MapRenderer.label(g,"Trong tầm",p,Color.YELLOW);
        }
        if(enemy!=null) MapRenderer.mark(g,enemy,Color.RED,9);
    }

    @Override public void renderOverlay(Graphics2D g) {
        if(!game.isDebug()) return;
        MapRenderer.label(g,"F3: bố trí bản đồ và FPS  |  E: chạy thử tuyến địch  |  Chuột phải: đặt dấu tầm bắn",
            new Point2D.Double(8,692),Color.WHITE);
    }
}
