package unit;

import game.Game;
import game.GameModule;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import map.*;
import unit.SquadController.Destination;

public final class DebugTools implements GameModule {
    private static final Color[] UNIT_COLORS={Color.YELLOW,Color.CYAN,Color.PINK,Color.WHITE,Color.ORANGE};
    private static final int RANGE=105;
    private final Game game;
    private final List<TowerSlot> towers=new ArrayList<>();
    private List<Destination> choices=List.of();
    private TowerSlot source;
    private boolean choosing,instant;
    private double choiceRefresh;
    private final java.util.Map<TrenchEntryPoint,List<List<DefenseSlot>>> defenseCache=new java.util.HashMap<>();
    private int size=SquadController.DEFAULT_SIZE,serial;
    private Path enemyPath;
    private double enemyDistance;
    private String message="";

    public DebugTools(Game game) { this.game=game; }

    @Override public void onSessionEnded() {
        towers.clear();
        defenseCache.clear();
        choices=List.of();
        source=null;
        choosing=false;
        instant=false;
        enemyPath=null;
        size=SquadController.DEFAULT_SIZE;
        message="";
    }

    @Override public int getEnemyCount() { return enemyPath==null?0:1; }

    @Override public void update(double seconds) {
        if(!game.isDebug()) return;
        choiceRefresh-=seconds;
        if(choosing&&choiceRefresh<=0) {
            choiceRefresh=0.1;
            refreshChoices();
            autoDeploySingle();
        }
        if(enemyPath==null) return;
        enemyDistance+=seconds*85;
        if(enemyDistance>=enemyPath.getLength()) enemyDistance=0;
    }

    @Override public boolean onPointerPressed(Point2D.Double p,int button) {
        if(!game.isDebug()) return false;
        TowerSlot slot=game.getCurrentMap().findSlot(p);
        if(button==MouseEvent.BUTTON3&&slot!=null) {
            if(towers.remove(slot)) slot.release();
            else if(game.getSquads().squadAt(slot)==null&&!game.getSquads().hasPendingOrder(slot)&&slot.occupy()) towers.add(slot);
            return true;
        }
        if(button!=MouseEvent.BUTTON1) return false;
        for(Destination destination:choices) {
            if(destination.entry().inside().distanceTo(p)<20||destination.entry().access().getEnd().distance(p)<18) {
                deploy(destination);
                return true;
            }
        }
        if(slot==null||!slot.canBuildBarracks()) return false;
        source=slot;
        choosing=true;
        refreshChoices();
        autoDeploySingle();
        return true;
    }

    private void refreshChoices() {
        var controller=game.getSquads();
        Squad squad=controller.squadAt(source);
        choices=controller.hasPendingOrder(source)?List.of():squad==null
            ?controller.deploymentChoices(source,size,true):controller.relocationChoices(squad,true);
        message=controller.hasPendingOrder(source)?"Đã đặt lệnh chờ":
            choices.isEmpty()?"Đang chọn trại · Chưa có hào khả dụng":"Chọn hào xanh hoặc hào vàng đang được nhả";
    }

    private void autoDeploySingle() {
        if(choices.size()!=1||game.getSquads().squadAt(source)!=null) return;
        long count=game.getCurrentMap().getTrenches().stream().flatMap(trench->trench.getEntries().stream())
            .filter(entry->entry.sourceId().equals(source.getId())).count();
        Destination destination=choices.get(0);
        if(count==1&&destination.trench().getState(destination.entry().id())==Trench.State.AVAILABLE)
            deploy(destination);
    }

    private void deploy(Destination destination) {
        if(!game.getSquads().order("debug-"+(++serial),source,destination,size)) {
            refreshChoices();
            return;
        }
        message=game.getSquads().hasPendingOrder(source)?"Đã đặt lệnh chờ "+destination.entry().id():
            "Đã nhận lệnh tới "+destination.entry().id();
        choosing=false;
        choices=List.of();
    }

    @Override public boolean onKeyPressed(int key) {
        if(!game.isDebug()) return false;
        if(key==KeyEvent.VK_R) {
            var controller=game.getSquads();
            controller.cancelOrder(source);
            Squad squad=controller.squadAt(source);
            if(squad!=null) controller.recall(squad.getId());
            choosing=false;
            choices=List.of();
            message=squad==null?"Đã hủy chọn":"Toán đang về trại";
        } else if(key==KeyEvent.VK_T) {
            instant=!instant;
            game.getSquads().setDepartureDelay(instant?0:1.25);
            message=instant?"Nhả hào ngay":"Nhả hào sau 1,25 giây";
        } else if(key>=KeyEvent.VK_3&&key<=KeyEvent.VK_5) {
            size=key-KeyEvent.VK_0;
            if(choosing) refreshChoices();
        } else if(key==KeyEvent.VK_E) {
            List<Path> paths=game.getCurrentMap().getPaths();
            int next=enemyPath==null?0:paths.indexOf(enemyPath)+1;
            enemyPath=next<paths.size()?paths.get(next):null;
            enemyDistance=0;
        } else return false;
        return true;
    }

    @Override public void renderWorld(Graphics2D g) {
        if(!game.isDebug()) return;
        for(Trench trench:game.getCurrentMap().getTrenches()) {
            for(Path link:trench.getConnections()) MapRenderer.drawPath(g,link,new Color(255,145,65),false);
            for(TrenchEntryPoint entry:trench.getEntries()) {
                if(source!=null&&trench.getEntries().stream().anyMatch(e->e.sourceId().equals(source.getId()))
                    &&!entry.sourceId().equals(source.getId())) continue;
                boolean chosen=choices.contains(new Destination(trench,entry));
                Color color=!chosen?new Color(120,180,215):trench.getState(entry.id())==Trench.State.AVAILABLE
                    ?new Color(95,255,165):new Color(255,210,85);
                MapRenderer.drawPath(g,entry.access(),color,true);
                MapRenderer.drawPath(g,entry.descent(),color,true);
                MapRenderer.drawPath(g,entry.inside(),color,false);
                MapRenderer.label(g,trench.getId()+"/"+entry.id()+" "+trench.getState(entry.id()),entry.access().getEnd(),color);
                for(DefenseSlot slot:defenseCache.computeIfAbsent(entry,
                    key->List.of(key.defenseSlots(3),key.defenseSlots(4),key.defenseSlots(5)))
                    .get((game.getSquads().squadAt(source)==null?size:
                        game.getSquads().squadAt(source).getSlots().size())-3)) MapRenderer.mark(g,slot.position(),color,3);
            }
        }
        for(TowerSlot tower:towers) {
            Point2D.Double p=tower.getPosition();
            g.setColor(new Color(120,210,235,48));
            g.fillOval((int)p.x-RANGE,(int)p.y-RANGE,RANGE*2,RANGE*2);
            g.setColor(Color.CYAN);
            g.drawOval((int)p.x-RANGE,(int)p.y-RANGE,RANGE*2,RANGE*2);
            g.fillRect((int)p.x-8,(int)p.y-13,16,13);
            if(enemyPath!=null&&p.distance(enemyPath.getPointAtDistance(enemyDistance))<=RANGE)
                MapRenderer.label(g,"Trong tầm",p,Color.YELLOW);
        }
        if(enemyPath!=null) MapRenderer.mark(g,enemyPath.getPointAtDistance(enemyDistance),Color.RED,9);
        Squad selectedSquad=game.getSquads().squadAt(source);
        if(selectedSquad!=null) {
            for(Path segment:selectedSquad.debugRoute())
                MapRenderer.drawPath(g,segment,new Color(243,117,224),false);
        }
        for(Squad squad:game.getSquads().getSquads()) {
            if(!squad.getId().startsWith("debug-")) continue;
            for(int i=0;i<squad.getSlots().size();i++) {
                Squad.UnitPose pose=squad.pose(i);
                if(!squad.isCovered(pose)) drawUnit(g,pose,0.75);
            }
        }
    }

    private void drawUnit(Graphics2D g,Squad.UnitPose pose,double scale) {
        if(pose.phase()==Squad.Phase.WAITING) return;
        double x=pose.point().x,y=pose.point().y+pose.idleOffset();
        Graphics2D sprite=(Graphics2D)g.create();
        sprite.translate(x,y);
        sprite.scale(scale,scale);
        int localX=0,localY=0;
        sprite.clipRect(localX-10,localY-23,20,23-(int)(pose.descent()*6));
        sprite.setColor(new Color(28,32,23));
        sprite.fillRoundRect(localX-6,localY-14,12,14,5,5);
        sprite.setColor(UNIT_COLORS[pose.index()]);
        sprite.fillOval(localX-4,localY-19,8,8);
        sprite.fillRect(localX-4,localY-10,8,8);
        sprite.dispose();
    }

    @Override public void renderOverlay(Graphics2D g) {
        if(!game.isDebug()) return;
        MapRenderer.label(g,Game.ROUTE_BUILD+" · Xanh: trại ↔ hào | Cam: chuyển hào | Hồng: tuyến toán đang chọn",
            new Point2D.Double(8,28),Color.WHITE);
        MapRenderer.label(g,"F3 Debug | Trái: trại / chọn hào | Phải: tháp thử | E: enemy | R: về trại | T: đổi độ trễ | 3–5: "+size,
            new Point2D.Double(8,692),Color.WHITE);
        MapRenderer.label(g,message,new Point2D.Double(8,714),Color.WHITE);
    }
}
