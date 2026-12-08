package game;

import entities.Enemy;
import entities.EnemyType;
import entities.Projectile;
import entities.TowerType;
import game.RiskConfiguration.Condition;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.SwingUtilities;
import map.GameMap;
import map.MapManager;

public final class BattlefieldModesCheck {
    public static void main(String[] args) throws Exception {
        checkMapsAndWaves();
        checkRisk();
        checkCustomRecords();
        SwingUtilities.invokeAndWait(BattlefieldModesCheck::checkMenuAndReplay);
        System.out.println("Battlefields: layout convergence, Hard lanes, Easy restrictions, all Risk modifiers, replay and Custom ranking passed.");
    }

    private static void checkMapsAndWaves() {
        var maps=new MapManager();
        assert maps.getMaps().size()==4;
        for(Difficulty mode:Difficulty.values()) {
            GameMap map=maps.forDifficulty(mode);
            var paths=map.getPaths();
            int expected=mode==Difficulty.EASY?1:mode==Difficulty.HARD?3:2;
            assert paths.size()==expected;
            assert BattlefieldModesCheck.class.getResource(map.getBackgroundResource())!=null;
            Set<Point2D> entrances=new HashSet<>();
            for(var path:paths) {
                assert entrances.add(path.getStart());
                assert path.getEnd().equals(paths.get(0).getEnd());
                assert path.getPointAtDistance(path.getLength()*.5).distance(path.getStart())>100;
            }
            for(var slot:map.getTowerSlots()) assert map.findSlot(slot.getPosition())==slot;
        }
        var hard=maps.forDifficulty(Difficulty.HARD).getPaths();
        var custom=maps.forDifficulty(Difficulty.CUSTOM).getPaths();
        for(int offset=0;offset<=60;offset+=10) {
            assert hard.get(0).getPointAtDistance(hard.get(0).getLength()-offset)
                .distance(hard.get(2).getPointAtDistance(hard.get(2).getLength()-offset))<.00001;
            assert custom.get(0).getPointAtDistance(custom.get(0).getLength()-offset)
                .distance(custom.get(1).getPointAtDistance(custom.get(1).getLength()-offset))<.00001;
        }
        assert custom.get(0).getWaypoints().stream().anyMatch(p->p.distance(711.6,399.4)<8);
        assert custom.get(1).getWaypoints().stream().noneMatch(p->p.distance(711.6,399.4)<32);
        for(int wave=1;wave<=CombatBalance.waveCount();wave++) {
            assert CombatBalance.wave(Difficulty.EASY,wave).spawns().stream()
                .noneMatch(spawn->spawn.type()==EnemyType.TANK||spawn.type().isAirborne());
        }
        assert CombatBalance.route(Difficulty.HARD,4,0,20,3)!=CombatBalance.route(Difficulty.HARD,4,1,21,3);
        assert CombatBalance.route(Difficulty.HARD,4,1,21,3)!=CombatBalance.route(Difficulty.HARD,4,2,22,3);
    }

    private static RiskConfiguration maximumRisk() {
        RiskConfiguration risk=RiskConfiguration.NONE;
        for(Condition condition:Condition.values()) risk=risk.with(condition,condition.maxLevel());
        return risk.banning(TowerType.MACHINE_GUN);
    }

    private static void checkRisk() {
        RiskConfiguration none=RiskConfiguration.NONE,risk=maximumRisk();
        assert none.score()==0&&risk.score()==17&&RiskConfiguration.MAX_SCORE==17;
        assert none.with(Condition.HEALTH,1).with(Condition.HEALTH,3).score()==3;
        var custom=CombatBalance.settings(Difficulty.CUSTOM);
        assert risk.apply(Condition.START_GOLD,custom.gold())==231
            &&risk.apply(Condition.BASE_HEALTH,custom.baseHp())==8;
        assert risk.apply(Condition.REWARD,21)==17;
        try {
            none.banning(TowerType.RADAR);
            throw new AssertionError("Anti-air radar must stay available");
        } catch(IllegalArgumentException expected) {}
        assert !new BattleConfiguration(Difficulty.CUSTOM,risk).allows(TowerType.MACHINE_GUN);
        assert new BattleConfiguration(Difficulty.NORMAL,risk).allows(TowerType.MACHINE_GUN);
        var wave=CombatBalance.wave(Difficulty.CUSTOM,1);
        var settings=CombatBalance.settings(Difficulty.CUSTOM);
        var modifiers=wave.modifiers(settings,1,risk);
        var normal=wave.modifiers(settings,1);
        assert Math.abs(modifiers.health()/normal.health()-1.60)<1e-9;
        assert Math.abs(modifiers.damage()/normal.damage()-1.30)<1e-9;
        assert Math.abs(modifiers.speed()/normal.speed()-1.20)<1e-9;
        int[] base=damageAtImpact(1),resisted=damageAtImpact(risk.multiplier(Condition.SPLASH));
        assert base[0]==resisted[0]&&resisted[1]<base[1]&&resisted[1]>0;
        assert Math.abs(resisted[1]-.8*base[1])<=1;
        assert RiskConfiguration.decode(risk.encode()).encode().equals(risk.encode());
    }

    private static int[] damageAtImpact(double scale) {
        var first=new Enemy(EnemyType.TANK,150,150);
        var second=new Enemy(EnemyType.TANK,155,150);
        var projectile=new Projectile(150,150,first,105,420,60,TowerType.ARTILLERY_105);
        assert projectile.update(0,List.of(first,second),scale);
        return new int[]{first.getMaxHp()-first.getHp(),second.getMaxHp()-second.getHp()};
    }

    private static void checkCustomRecords() throws Exception {
        var file=Files.createTempFile("custom-records-check",".properties");
        try {
            Files.writeString(file,"normal.score=789\nnormal.wave=8\nnormal.cleared=true\n");
            var records=new RecordStore(file);
            records.pendingIO().join();
            var base=new BattleConfiguration(Difficulty.CUSTOM,RiskConfiguration.NONE);
            var risk=new BattleConfiguration(Difficulty.CUSTOM,maximumRisk());
            records.record(base,true,8,8,200,10,100);
            records.clearLastRun();
            records.record(risk,true,8,8,100,2,10);
            records.clearLastRun();
            records.record(risk,true,8,8,130,2,10);
            records.clearLastRun();
            records.record(risk,false,6,8,300,0,10);
            records.pendingIO().join();
            var reopened=new RecordStore(file);
            reopened.pendingIO().join();
            var victories=reopened.getCustomVictories();
            assert victories.size()==3&&victories.get(0).risk().score()==17
                &&victories.get(0).score()>victories.get(1).score()&&victories.get(2).risk().score()==0;
            assert !reopened.getLatestCustom().victory()&&reopened.getLatestCustom().risk().score()==17;
            assert reopened.getBest(Difficulty.NORMAL).score()==789;
        } finally { Files.deleteIfExists(file); }
    }

    private static void checkMenuAndReplay() {
        var game=new Game(new MapManager(),new RecordStore(null));
        game.addModule(new CombatModule(game));
        game.getTutorial().disable();
        game.showLevelSelect();
        tap(game,1020,336);
        assert game.getState()==GameState.RISK_SELECT;
        game.keyPressed(KeyEvent.VK_DOWN);
        game.keyPressed(KeyEvent.VK_RIGHT);
        game.keyPressed(KeyEvent.VK_ESCAPE);
        assert game.getState()==GameState.LEVEL_SELECT;
        var config=new BattleConfiguration(Difficulty.CUSTOM,maximumRisk());
        game.startGame(config);
        assert game.getCurrentMap().getId().equals("custom");
        var slot=game.getCurrentMap().getTowerSlots().get(0);
        tap(game,slot.getPosition().x,slot.getPosition().y);
        game.keyPressed(KeyEvent.VK_1);
        assert !slot.isOccupied();
        game.keyPressed(KeyEvent.VK_2);
        assert slot.isOccupied();
        game.startGame(config);
        assert !slot.isOccupied()&&game.getBattle().risk().score()==17;
        game.startGame(Difficulty.NORMAL);
        assert game.getBattle().risk().score()==0&&game.getBattle().allows(TowerType.MACHINE_GUN);
    }

    private static void tap(Game game,double x,double y) {
        var point=new Point2D.Double(x,y);
        game.click(point,MouseEvent.BUTTON1);
        game.releasePointer(point,MouseEvent.BUTTON1);
    }
}
