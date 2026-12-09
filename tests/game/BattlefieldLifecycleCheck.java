package game;

import entities.Enemy;
import entities.EnemyType;
import entities.Tower;
import entities.TowerType;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.SwingUtilities;
import map.AmbientScene;
import map.GameMap;
import map.MapManager;
import map.TowerSlot;
import map.maps.PaintedBattlefields;
import ui.BattlefieldArt;

public final class BattlefieldLifecycleCheck {
    public static void main(String[] args) throws Exception {
        MemoryPreferences.install();
        SwingUtilities.invokeAndWait(()-> {
            Game game=new Game(new MapManager());
            CombatModule combat=new CombatModule(game);
            game.addModule(combat);
            game.getTreasureVault().grantPrize(TreasureVault.WheelPrize.GEM_1);
            game.getTreasureVault().grantPrize(TreasureVault.WheelPrize.GEM_1);
            checkSwitching(game,combat);
            checkRadarAndBase(game,combat);
            checkCustomVictory(game,combat);
            checkRevival(game,combat);
        });
        checkAsyncSelection();
        System.out.println("Battlefield assets, loading, night radar, base shield, Custom victory and tower revival passed.");
    }

    private static void checkCustomVictory(Game game,CombatModule combat) {
        game.startGame(Difficulty.CUSTOM);
        try {
            int lastWave=CombatBalance.waveCount(Difficulty.CUSTOM);
            assert lastWave==12;
            field("wave").setInt(combat,8);
            field("spawnedThisWave").setInt(combat,CombatBalance.wave(Difficulty.CUSTOM,8).spawns().size());
            game.update(0);
            assert game.getState()==GameState.PLAYING && game.getBestCups(Difficulty.CUSTOM)==0;
            game.startGame(Difficulty.CUSTOM);
            field("wave").setInt(combat,lastWave);
            field("spawnedThisWave").setInt(combat,CombatBalance.wave(Difficulty.CUSTOM,lastWave).spawns().size());
            game.update(0);
            assert game.getState()==GameState.VICTORY && game.getBestCups(Difficulty.CUSTOM)==3;
        } catch(ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            game.showMainMenu();
        }
    }

    @SuppressWarnings("unchecked")
    private static void checkRevival(Game game,CombatModule combat) {
        game.getTreasureVault().grantPrize(TreasureVault.WheelPrize.REVIVE_1);
        game.startGame(Difficulty.NORMAL);
        try {
            var slot=game.getCurrentMap().getTowerSlots().get(0);
            var towers=(Map<String,Tower>)field("towers").get(combat);
            var original=new Tower(slot,TowerType.MACHINE_GUN);
            assert slot.occupy() && original.upgrade() && original.upgrade();
            towers.put(slot.getId(),original);
            original.takeDamage(original.getHp());
            game.update(0);
            int gold=field("gold").getInt(combat);
            assert !slot.isOccupied() && !towers.containsKey(slot.getId());
            combat.onSlotSelected(slot);
            var revived=towers.get(slot.getId());
            assert revived!=null && revived!=original && slot.isOccupied();
            assert revived.getLevel()==3 && revived.getHp()==revived.getMaxHp();
            assert field("reviveCharges").getInt(combat)==0 && field("gold").getInt(combat)==gold;
        } catch(ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            game.showMainMenu();
        }
    }

    private static void checkAsyncSelection() throws Exception {
        CountDownLatch entered=new CountDownLatch(1);
        AtomicInteger starts=new AtomicInteger();
        Game[] session=new Game[1];
        SwingUtilities.invokeAndWait(()->{
            Game game=new Game(new MapManager());
            session[0]=game;
            game.addModule(new GameModule() {
                @Override public void onMapStarted(GameMap map) {
                    assert map.getAmbientScene()==AmbientScene.CUSTOM;
                    starts.incrementAndGet();
                    entered.countDown();
                }
            });
            game.showLevelSelect();
            game.selectBattle(Difficulty.NORMAL);
            assert game.isLoadingMap()&&game.getCurrentMap()==null;
            game.showMainMenu();
            assert !game.isLoadingMap()&&game.getState()==GameState.MAIN_MENU;
            game.showLevelSelect();
            game.selectBattle(Difficulty.CUSTOM);
        });
        if(!entered.await(15,TimeUnit.SECONDS)) throw new AssertionError("Map loading did not finish");
        SwingUtilities.invokeAndWait(()->{
            assert starts.get()==1&&session[0].getCurrentMap().getAmbientScene()==AmbientScene.CUSTOM;
            assert !session[0].isLoadingMap();
            session[0].showMainMenu();
        });
    }

    private static void checkSwitching(Game game,CombatModule combat) {
        var renderer=game.getMapRenderer();
        var image=new BufferedImage(GameMap.WIDTH,GameMap.HEIGHT,BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();
        try {
            GameMap hard=PaintedBattlefields.hard();
            GameMap winter=game.getMapManager().forDifficulty(Difficulty.HARD);
            assert !hard.getId().equals(winter.getId())&&hard.getAmbientScene()==AmbientScene.HARD;
            assert winter.getAmbientScene()==AmbientScene.WINTER;
            assert hard.getBackgroundResource().equals(winter.getBackgroundResource());
            assert hard.getPaths().get(0).getWaypoints().equals(winter.getPaths().get(0).getWaypoints());
            assert hard.getTowerSlots().get(0)!=winter.getTowerSlots().get(0);
            renderer.drawPreview(g,hard,0,0,GameMap.WIDTH,GameMap.HEIGHT);
            var ids=new HashSet<String>();
            for(Difficulty difficulty:Difficulty.values()) {
                game.startGame(difficulty);
                GameMap map=game.getCurrentMap();
                assert ids.add(map.getId());
                assert map.getAmbientScene().getSkin()==BattlefieldArt.getActiveSkin();
                for(var path:map.getPaths()) {
                    assert path.getStart().x<1&&path.getLength()>1000;
                    assert path.getEnd().distance(map.getBasePosition())<45;
                }
                for(TowerSlot slot:map.getTowerSlots()) {
                    assert map.findSlot(renderer.getPaintedCenter(slot))==slot : slot.getId();
                }
                if(difficulty==Difficulty.EASY||difficulty==Difficulty.HARD) {
                    assert combat.onKeyPressed(difficulty==Difficulty.HARD?KeyEvent.VK_ENTER:KeyEvent.VK_ESCAPE);
                }
                var slot=map.getTowerSlots().get(0);
                Point2D center=renderer.getPaintedCenter(slot);
                renderer.drawPreview(g,hard,0,0,GameMap.WIDTH,GameMap.HEIGHT);
                assert renderer.getPaintedCenter(slot).equals(center);
                combat.onSlotSelected(slot);
                assert combat.onKeyPressed(KeyEvent.VK_1)&&slot.isOccupied();
                game.update(5.01);
                game.updatePresentation(.2);
                game.render(g);
                game.showMainMenu();
                assert game.getCurrentMap()==null&&!slot.isOccupied();
                assert BattlefieldArt.getActiveSkin()==SkinTheme.DEFAULT;
                game.startGame(difficulty);
                assert game.getCurrentMap()==map&&map.getTowerSlots().stream().noneMatch(TowerSlot::isOccupied);
            }
        } finally {
            game.showMainMenu();
            g.dispose();
        }
    }

    @SuppressWarnings("unchecked")
    private static void checkRadarAndBase(Game game,CombatModule combat) {
        game.startGame(Difficulty.NORMAL);
        try {
            var map=game.getCurrentMap();
            assert map.getPaths().size()==2;
            assert map.getPaths().get(0).getEnd().equals(map.getPaths().get(1).getEnd());
            Method range=CombatModule.class.getDeclaredMethod(
                "effectiveRange",TowerType.class,double.class,Point2D.class);
            range.setAccessible(true);
            var slot=map.getTowerSlots().get(0);
            var origin=game.getMapRenderer().getPaintedCenter(slot);
            TowerType type=TowerType.MACHINE_GUN;
            field("wave").setInt(combat,3);
            game.update(2.1);
            assert (double)range.invoke(combat,type,type.getRange(),origin)<type.getRange();
            var towers=(Map<String,Tower>)field("towers").get(combat);
            towers.put(slot.getId(),new Tower(slot,TowerType.RADAR));
            assert (double)range.invoke(combat,type,type.getRange(),origin)==type.getRange();
            game.click(map.getBasePosition(),MouseEvent.BUTTON1);
            assert field("baseShields").getInt(combat)==1;
            var enemies=(List<Enemy>)field("enemies").get(combat);
            int hp=field("baseHealth").getInt(combat);
            enemies.add(new Enemy(EnemyType.NORMAL,List.of(map.getPaths().get(0).getEnd())));
            game.update(0);
            assert field("baseShields").getInt(combat)==0&&field("baseHealth").getInt(combat)==hp;
            field("baseHealth").setInt(combat,1);
            enemies.add(new Enemy(EnemyType.NORMAL,List.of(map.getPaths().get(0).getEnd())));
            game.update(0);
            assert game.getState()==GameState.GAME_OVER;

            game.startGame(Difficulty.NORMAL);
            int finalWave=CombatBalance.waveCount(Difficulty.NORMAL);
            field("wave").setInt(combat,finalWave);
            field("spawnedThisWave").setInt(combat,CombatBalance.wave(finalWave).spawns().size());
            game.update(0);
            assert game.getState()==GameState.VICTORY;
        } catch(ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            game.showMainMenu();
        }
    }

    private static Field field(String name) throws ReflectiveOperationException {
        Field field=CombatModule.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
