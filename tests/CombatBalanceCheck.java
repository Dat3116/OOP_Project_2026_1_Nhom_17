package game;

import entities.Enemy;
import entities.EnemyType;
import entities.PatrolAircraft;
import entities.Projectile;
import entities.Tower;
import entities.TowerType;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import javax.swing.SwingUtilities;
import map.GroundRange;
import map.MapManager;
import map.TowerSlot;
import ui.BattlefieldArt;

/** Run with assertions enabled against the packaged game classes. */
public final class CombatBalanceCheck {
    private static final TowerSlot SLOT=new TowerSlot("test",100,100,32,false);

    public static void main(String[] args) throws Exception {
        checkTowerRoles();
        checkSplash();
        checkGuardAim();
        checkUpgradeEconomy();
        checkAircraft();
        SwingUtilities.invokeAndWait(CombatBalanceCheck::checkWaveIncome);
        SwingUtilities.invokeAndWait(CombatBalanceCheck::checkBarracks);
        SwingUtilities.invokeAndWait(CombatBalanceCheck::checkTowerGround);
        System.out.println("Combat roles, splash, economy, aircraft, squads and tower-slot artwork passed.");
    }

    private static void checkTowerRoles() {
        var tank=new Enemy(EnemyType.TANK,250,100);
        var jeep=new Enemy(EnemyType.JEEP,179,100);
        var infantry=new Enemy(EnemyType.NORMAL,215,100);
        var plane=new Enemy(EnemyType.AIRCRAFT,300,100);
        var group=List.of(jeep,infantry,tank,plane);
        var machineGun=new Tower(SLOT,TowerType.MACHINE_GUN);
        assert machineGun.targetInRange(List.of(tank,plane))==null;
        assert TowerType.TRENCH_POST.damageAgainst(EnemyType.JEEP,10)==0;
        assert TowerType.TRENCH_POST.damageAgainst(EnemyType.TANK,10)==0;
        assert EnemyType.JEEP.getAttackRange()==140;
        var strayBullet=new Projectile(250,100,tank,99,720,0,TowerType.MACHINE_GUN);
        assert strayBullet.update(1)&&tank.getHp()==tank.getMaxHp();
        assert TowerType.MACHINE_GUN.damageAgainst(EnemyType.JEEP,15)==5;
        assert machineGun.targetInRange(List.of(new Enemy(EnemyType.NORMAL,100,
            100+GroundRange.ASPECT*(machineGun.getRange()+1))))==null;
        assert new Tower(SLOT,TowerType.RADAR).targetInRange(group)==plane;
        var cannon=new Tower(SLOT,TowerType.ARTILLERY_105);
        assert cannon.targetInRange(group)==tank;
        assert cannon.getSplashRadius()==0&&cannon.getType().usesShell();
        Projectile round=cannon.update(0,group);
        assert round.update(1,group);
        assert tank.getHp()==tank.getMaxHp()-169&&infantry.getHp()==infantry.getMaxHp();
    }

    private static void checkSplash() {
        var mortar=new Tower(SLOT,TowerType.MORTAR_82);
        var isolated=new Enemy(EnemyType.NORMAL,360,100);
        var center=new Enemy(EnemyType.NORMAL,222,100);
        var nearby=new Enemy(EnemyType.NORMAL,244,100);
        var far=new Enemy(EnemyType.NORMAL,222,151);
        var tank=new Enemy(EnemyType.TANK,246,103);
        var group=List.of(isolated,center,nearby,far,tank);
        var jeep=new Enemy(EnemyType.JEEP,278,100);
        assert mortar.targetInRange(List.of(center,nearby,far,jeep))==jeep;
        assert TowerType.MORTAR_82.damageAgainst(EnemyType.NORMAL,45)==53;
        assert TowerType.ARTILLERY_105.damageAgainst(EnemyType.NORMAL,119)==112;
        Projectile shell=mortar.update(0,group);
        assert shell!=null&&shell.getTarget()!=isolated;
        var target=shell.getTarget();
        target.takeDamage(target.getMaxHp());
        assert shell.update(1,group)&&shell.hasImpacted();
        assert far.getHp()==far.getMaxHp()&&isolated.getHp()==isolated.getMaxHp();
        assert tank.getHp()<tank.getMaxHp()&&tank.getHp()>tank.getMaxHp()-15;
        assert List.of(center,nearby).stream().allMatch(enemy->enemy.getHp()<enemy.getMaxHp());
    }

    private static void checkGuardAim() {
        double heading=BattlefieldArt.selectGuardHeading(0,Double.NaN);
        assert BattlefieldArt.selectGuardHeading(.37,heading)==heading;
        assert BattlefieldArt.selectGuardHeading(.62,heading)!=heading;
        for(int i=0;i<16;i++) {
            double screen=i*Math.PI/8;
            double ground=BattlefieldArt.aimAngle(Math.cos(screen),Math.sin(screen));
            var tip=BattlefieldArt.firingMuzzle(TowerType.MACHINE_GUN,ground);
            assert tip.distance(BattlefieldArt.muzzle(TowerType.MACHINE_GUN,ground))<=3;
            assert BattlefieldArt.rifleMuzzle(screen).y<0;
        }
    }

    private static void checkUpgradeEconomy() {
        Tower tower=new Tower(SLOT,TowerType.MACHINE_GUN);
        assert tower.getMaxHp()==95&&tower.getSellValue()==40&&tower.getUpgradeCost()==52;
        tower.takeDamage(47);
        assert tower.getRepairCost()==13;
        assert tower.upgrade()&&tower.getHp()==66&&tower.getMaxHp()==113;
        assert tower.getSellValue()==58&&tower.getUpgradeCost()==74;
        int repair=tower.getRepairCost();
        tower.repair();
        assert repair==18&&tower.getRepairCost()==0&&tower.getHp()==113;
        assert tower.upgrade()&&tower.isMaxLevel()&&!tower.upgrade();
        assert tower.getSellValue()==84;
        assert CombatBalance.squad(3).hp()>CombatBalance.squad(1).hp();
        assert CombatBalance.squad(3).reinforcementSeconds()<CombatBalance.squad(1).reinforcementSeconds();
    }

    private static void checkAircraft() {
        var aircraft=new PatrolAircraft(300,false,Enemy.Modifiers.BASE,2);
        var bombs=new java.util.ArrayList<PatrolAircraft.BombDrop>();
        aircraft.takeDamage(5);
        aircraft.fly(40,0,()->new Point2D.Double(640,300),bombs::add);
        assert aircraft.hasDeparted()&&!aircraft.hasReachedEnd();
        assert aircraft.getHp()==aircraft.getMaxHp()-5&&bombs.size()==2;
        assert bombs.stream().allMatch(bomb->Math.abs(bomb.xAt(PatrolAircraft.BOMB_FALL_SECONDS)-640)<1e-7);
    }

    private static void checkWaveIncome() {
        Game game=new Game(new MapManager());
        CombatModule combat=new CombatModule(game);
        game.addModule(combat);
        start(game,combat);
        try {
            Field spawned=field("spawnedThisWave"),gold=field("gold"),wave=field("wave");
            spawned.setInt(combat,CombatBalance.wave(1).spawns().size());
            int expected=gold.getInt(combat)+CombatBalance.wave(1).clearGold();
            game.update(0);
            game.update(0);
            assert gold.getInt(combat)==expected;
            game.update(CombatBalance.settings(Difficulty.NORMAL).intermission());
            assert wave.getInt(combat)==2&&gold.getInt(combat)==expected;
            assert CombatBalance.wave(1).spawns().stream().noneMatch(s->s.type()==EnemyType.TANK);
            assert !CombatBalance.wave(2).includesAircraft()&&CombatBalance.wave(3).includesAircraft();
        } catch(ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    @SuppressWarnings("unchecked")
    private static void checkBarracks() {
        Game game=new Game(new MapManager());
        CombatModule combat=new CombatModule(game);
        game.addModule(combat);
        start(game,combat);
        try {
            field("firstWaveCountdown").setDouble(combat,600);
            TowerSlot slot=game.getCurrentMap().getTowerSlots().stream()
                .filter(candidate->candidate.getId().equals("A")).findFirst().orElseThrow();
            combat.onSlotSelected(slot);
            combat.onKeyPressed(KeyEvent.VK_1);
            game.update(3.1);
            var towers=(java.util.Map<String,Tower>)field("towers").get(combat);
            Tower tower=towers.get(slot.getId());
            var trench=(TrenchDefense)field("trenchDefense").get(combat);
            combat.onSlotSelected(slot);
            combat.onKeyPressed(KeyEvent.VK_U);
            assert tower.getLevel()==2;
            assert trench.roster(tower).stream().allMatch(soldier->soldier.hp()==48&&soldier.damage()==8);
            assert trench.order(slot,trench.choices(slot).get(0));
            for(int i=0;i<300;i++) game.update(1.0/60);
            assert game.getSquads().getSquads().size()==4;
            assert trench.recall(slot);
            for(int i=0;i<300;i++) game.update(1.0/60);
            assert game.getSquads().getSquads().isEmpty();
            assert trench.alive(slot)==4&&!trench.canRecall(slot);
            int gold=field("gold").getInt(combat);
            combat.onSlotSelected(slot);
            combat.onKeyPressed(KeyEvent.VK_X);
            assert towers.isEmpty();
            assert field("gold").getInt(combat)==gold+tower.getSellValue();
        } catch(ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    /** Starts a Normal match with the beginner tips off, since an open tip holds the wave clock. */
    private static void start(Game game,CombatModule combat) {
        game.startGame(Difficulty.NORMAL);
        try {
            ((Tutorial)field("tutorial").get(combat)).disable();
        } catch(ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static Field field(String name) throws ReflectiveOperationException {
        Field field=CombatModule.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void checkTowerGround() {
        Game game=new Game(new MapManager());
        CombatModule combat=new CombatModule(game);
        game.addModule(combat);
        start(game,combat);
        TowerSlot slot=game.getCurrentMap().getTowerSlots().stream()
            .filter(candidate->candidate.getId().equals("T06")).findFirst().orElseThrow();
        Point2D center=game.getMapRenderer().getPaintedCenter(slot);
        int x=(int)Math.round(center.getX()),y=(int)Math.round(center.getY());
        BufferedImage image=new BufferedImage(1280,720,BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();
        try {
            game.renderBackground(g);
            int[] empty=image.getRGB(x-30,y-16,60,32,null,0,60);
            combat.renderGround(g);
            assert Arrays.equals(empty,image.getRGB(x-30,y-16,60,32,null,0,60));

            combat.onSlotSelected(slot);
            assert combat.onKeyPressed(KeyEvent.VK_4)&&slot.isOccupied();
            combat.renderGround(g);
            assert Arrays.equals(empty,image.getRGB(x-30,y-16,60,32,null,0,60))
                : "Construction should retain the map's painted slot";

            combat.onSlotSelected(slot);
            assert combat.onPointerPressed(slot.getPosition(),MouseEvent.BUTTON3)&&!slot.isOccupied();
            combat.renderGround(g);
            assert Arrays.equals(empty,image.getRGB(x-30,y-16,60,32,null,0,60));

            combat.onSlotSelected(slot);
            assert combat.onKeyPressed(KeyEvent.VK_4);
            game.update(TowerType.ARTILLERY_105.getBuildSeconds()+.01);
            combat.renderGround(g);
            assert !Arrays.equals(empty,image.getRGB(x-30,y-16,60,32,null,0,60))
                : "A completed tower should cover its slot with earth";

            assert combat.onPointerPressed(slot.getPosition(),MouseEvent.BUTTON3)&&!slot.isOccupied();
            game.renderBackground(g);
            combat.renderGround(g);
            assert Arrays.equals(empty,image.getRGB(x-30,y-16,60,32,null,0,60))
                : "Selling should reveal the original slot";

            combat.onSlotSelected(slot);
            assert combat.onKeyPressed(KeyEvent.VK_2);
            game.update(TowerType.MACHINE_GUN.getBuildSeconds()+.01);
            @SuppressWarnings("unchecked")
            var towers=(java.util.Map<String,Tower>)field("towers").get(combat);
            Tower tower=towers.get(slot.getId());
            assert tower!=null;
            tower.takeDamage(tower.getHp());
            game.update(0);
            assert !slot.isOccupied();
            game.renderBackground(g);
            combat.renderGround(g);
            assert Arrays.equals(empty,image.getRGB(x-30,y-16,60,32,null,0,60))
                : "Destroying a tower should reveal the original slot";
        } catch(ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        } finally {
            g.dispose();
        }
    }
}
