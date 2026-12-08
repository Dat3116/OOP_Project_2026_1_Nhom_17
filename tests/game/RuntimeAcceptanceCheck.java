package game;

import entities.Enemy;
import entities.EnemyType;
import entities.Tower;
import entities.TowerType;
import java.awt.event.KeyEvent;
import java.awt.geom.Ellipse2D;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import map.MapManager;
import ui.BattleHud;

public final class RuntimeAcceptanceCheck {
    private static Field field(String name) throws Exception {
        var field=CombatModule.class.getDeclaredField(name);field.setAccessible(true);return field;
    }

    public static void main(String[] args) throws Exception {
        var ready=new CountDownLatch(1);
        var failure=new AtomicReference<Throwable>();
        var holder=new Game[1];
        long started=System.nanoTime();
        SwingUtilities.invokeAndWait(()->{
            var game=new Game(new MapManager(),new RecordStore(null));holder[0]=game;
            game.addModule(new CombatModule(game));
            long request=System.nanoTime();
            game.requestStartGame(Difficulty.NORMAL);
            assert game.getState()==GameState.LOADING;
            System.out.printf(java.util.Locale.ROOT,"Difficulty request returned in %.3f ms%n",(System.nanoTime()-request)/1e6);
            var heartbeat=new Timer(10,null);
            heartbeat.addActionListener(event->{
                if(game.getState()==GameState.PLAYING) { heartbeat.stop();ready.countDown(); }
            });
            heartbeat.start();
        });
        assert ready.await(30,TimeUnit.SECONDS):"Asynchronous resource loading did not finish";
        System.out.printf(java.util.Locale.ROOT,"Constructor + async load + first game ready: %.1f ms%n",(System.nanoTime()-started)/1e6);
        SwingUtilities.invokeAndWait(()->{
            try {
                holder[0].showMainMenu();
                for(var difficulty:Difficulty.values()) checkDifficulty(difficulty);
                checkTowerTypes();
                checkViewport();
            } catch(Throwable error) { failure.set(error); }
        });
        if(failure.get()!=null) throw new AssertionError(failure.get());
        System.out.println("Runtime: every slot, allowed tower lifecycle, both menu inputs, mode rosters, defeat, victory, pause and replay passed.");
    }

    @SuppressWarnings("unchecked")
    private static void checkDifficulty(Difficulty difficulty) throws Exception {
        var game=new Game(new MapManager(),new RecordStore(null));
        game.getTutorial().disable();
        var combat=new CombatModule(game);game.addModule(combat);game.startGame(difficulty);
        field("gold").setInt(combat,100000);
        field("firstWaveCountdown").setDouble(combat,10000);
        var towers=(Map<String,Tower>)field("towers").get(combat);
        var image=new BufferedImage(1280,720,BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();
        try {
            var hud=(BattleHud)field("hud").get(combat);
            var slots=game.getCurrentMap().getTowerSlots();
            int expectedSlots=switch(difficulty) {
                case EASY -> 11;
                case NORMAL -> 13;
                case HARD -> 16;
                case CUSTOM -> 35;
            };
            assert slots.size()==expectedSlots;
            for(var slot:slots) for(var type:TowerType.values()) {
                Point2D.Double point=slot.getPosition();
                int key=KeyEvent.VK_1+type.ordinal();
                int budget=field("gold").getInt(combat);

                tap(game,point.x,point.y);
                assert !combat.onKeyPressed(KeyEvent.VK_6);
                game.keyPressed(key);
                if(difficulty==Difficulty.EASY&&type!=TowerType.MACHINE_GUN&&type!=TowerType.MORTAR_82) {
                    assert !slot.isOccupied()&&field("gold").getInt(combat)==budget&&towers.isEmpty();
                    continue;
                }
                assert slot.isOccupied()&&field("gold").getInt(combat)==budget-type.getCost();
                tap(game,point.x,point.y);
                game.keyPressed(KeyEvent.VK_X);
                assert !slot.isOccupied()&&field("gold").getInt(combat)==budget;
                assert towers.isEmpty();

                tap(game,point.x,point.y);
                var card=cards(hud)[type.ordinal()];
                var cardCenter=new Point2D.Double(card.getCenterX(),card.getCenterY());
                assert hud.towerAt(cardCenter)==type;
                tap(game,cardCenter.x,cardCenter.y);
                assert slot.isOccupied();
                game.update(type.getBuildSeconds()+.01);
                Tower tower=towers.get(slot.getId());
                assert tower!=null&&tower.getType()==type&&slot.isOccupied();
                tap(game,point.x,point.y);
                game.keyPressed(KeyEvent.VK_U);
                assert tower.getLevel()==2;
                tower.takeDamage(20);
                int gold=field("gold").getInt(combat),repair=tower.getRepairCost();
                var repairBounds=BattleHud.class.getDeclaredField("repair");
                repairBounds.setAccessible(true);
                var button=(java.awt.Rectangle)repairBounds.get(hud);
                tap(game,button.getCenterX(),button.getCenterY());
                assert tower.getHp()==tower.getMaxHp()&&field("gold").getInt(combat)==gold-repair;
                game.keyPressed(KeyEvent.VK_U);
                assert tower.getLevel()==3;
                if(slot==slots.get(0)) game.render(g);
                int balance=field("gold").getInt(combat);
                game.keyPressed(KeyEvent.VK_X);
                assert towers.isEmpty()&&!slot.isOccupied();
                assert field("gold").getInt(combat)==balance+tower.getSellValue();

                tap(game,point.x,point.y);
                game.keyPressed(key);
                game.update(type.getBuildSeconds()+.01);
                tower=towers.get(slot.getId());
                assert tower!=null;
                int beforeDestruction=field("gold").getInt(combat);
                tower.takeDamage(tower.getHp());
                game.update(0);
                assert towers.isEmpty()&&!slot.isOccupied();
                assert field("gold").getInt(combat)==beforeDestruction;
            }
            game.pause();assert game.getState()==GameState.PAUSED;game.render(g);
            game.showSettings();assert game.getState()==GameState.SETTINGS;game.render(g);
            game.closeSettings();assert game.getState()==GameState.PAUSED;
            game.requestMainMenu();assert game.isConfirming();game.render(g);
            game.cancelConfirmation();assert game.getState()==GameState.PAUSED&&!game.isConfirming();
            game.resume();assert game.getState()==GameState.PLAYING;
            game.exit();assert game.isConfirming();game.cancelConfirmation();game.resume();
            var enemies=(List<Enemy>)field("enemies").get(combat);
            var path=game.getCurrentMap().getPaths().get(0);
            var intruder=new Enemy(EnemyType.NORMAL,path);
            intruder.move(1000);
            enemies.add(intruder);
            field("baseHealth").setInt(combat,1);
            game.update(.1);
            assert game.getState()==GameState.GAME_OVER;
            game.render(g);
            game.updatePresentation(1);
            tap(game,520,452);
            if(game.getState()==GameState.LOADING) game.startGame(difficulty);
            assert game.getState()==GameState.PLAYING&&game.getDifficulty()==difficulty;
            field("firstWaveCountdown").setDouble(combat,0);
            var seen=EnumSet.noneOf(EnemyType.class);
            for(int i=0;i<16000&&game.getState()==GameState.PLAYING;i++) {
                for(var enemy:enemies) {
                    seen.add(enemy.getType());
                    enemy.takeDamage(1000000);
                }
                game.update(.1);
                if(i%100==0) game.render(g);
            }
            assert game.getState()==GameState.VICTORY:"Wave progression "+difficulty;
            assert field("wave").getInt(combat)==8;
            var expectedEnemies=EnumSet.allOf(EnemyType.class);
            if(difficulty==Difficulty.EASY) {
                expectedEnemies.remove(EnemyType.TANK);
                expectedEnemies.remove(EnemyType.AIRCRAFT);
                assert field("nightFactor").getDouble(combat)==0;
            }
            assert seen.equals(expectedEnemies);
            game.render(g);
            game.requestMainMenu();game.confirmAction();
            assert game.getState()==GameState.MAIN_MENU&&game.getCurrentMap()==null;
            game.showLevelSelect();game.render(g);game.keyPressed(KeyEvent.VK_ESCAPE);
            assert game.getState()==GameState.MAIN_MENU;
        } finally { g.dispose(); }
    }

    private static Ellipse2D[] cards(BattleHud hud) throws Exception {
        var cards=BattleHud.class.getDeclaredField("cards");
        cards.setAccessible(true);
        var bounds=(Ellipse2D[])cards.get(hud);
        assert bounds.length==5;
        return bounds;
    }

    private static void checkTowerTypes() {
        var types=TowerType.values();
        assert Arrays.equals(types,new TowerType[]{TowerType.MACHINE_GUN,TowerType.MORTAR_82,
            TowerType.ARTILLERY_105,TowerType.RADAR,TowerType.SCOUT_RADAR});
        for(int i=0;i<types.length;i++) assert TowerType.forKey(KeyEvent.VK_1+i)==types[i];
        assert TowerType.forKey(KeyEvent.VK_6)==null;
    }

    private static void tap(Game game,double x,double y) {
        var point=new Point2D.Double(x,y);game.click(point,MouseEvent.BUTTON1);game.releasePointer(point,MouseEvent.BUTTON1);
    }

    private static void checkViewport() {
        for(int[] size:new int[][]{{1280,720},{1600,900},{800,600}}) {
            var viewport=new Viewport(size[0],size[1]);
            var screen=viewport.toScreen(400,300);var world=viewport.toGame(screen.x,screen.y);
            assert world!=null&&world.distance(400,300)<1e-7;
            assert viewport.getScale()>0&&viewport.toGame(-1,-1)==null;
        }
    }
}
