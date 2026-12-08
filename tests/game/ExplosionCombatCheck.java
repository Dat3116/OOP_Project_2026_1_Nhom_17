package game;

import entities.Enemy;
import entities.EnemyType;
import entities.Projectile;
import entities.Tower;
import entities.TowerType;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Collection;
import java.util.List;
import javax.swing.SwingUtilities;
import map.GroundRange;
import map.MapManager;
import map.TowerSlot;
import render.ShellImpactEffects;

public final class ExplosionCombatCheck {
    private static final double X=320,Y=240;
    private static final TowerSlot SLOT=new TowerSlot("test",X-160,Y,32);
    private static final TowerType MORTAR=TowerType.MORTAR_82,CANNON=TowerType.ARTILLERY_105;

    public static void main(String[] args) throws Exception {
        checkDamageProfiles();
        checkDistanceAndAltitude();
        checkImpactAccounting();
        checkFootprint();
        SwingUtilities.invokeAndWait(()->{
            for(Difficulty difficulty:Difficulty.values()) checkRewardsAndReplay(difficulty);
        });
        System.out.println("AOE: damage profiles, distance, altitude, upgrades, one-shot impacts, ground effects and all difficulty reward flows passed.");
    }

    private static void checkDamageProfiles() {
        int[] mortarBlastRadii={72,80,88},cannonBlastRadii={52,58,64};
        int[] mortarTankDirect={14,19,23},cannonTankDirect={169,219,275};
        int[] mortarInfantry={52,67,84},cannonInfantry={50,65,81};
        int[] mortarJeep={18,23,29},cannonJeep={28,37,46};
        int[] mortarTank={9,11,14},cannonTank={20,26,33};
        var mortar=new Tower(SLOT,MORTAR);
        var cannon=new Tower(SLOT,CANNON);
        for(int i=0;i<3;i++) {
            checkProfile(mortar,mortarBlastRadii[i],.85,mortarTankDirect[i],mortarInfantry[i],mortarJeep[i],mortarTank[i]);
            checkProfile(cannon,cannonBlastRadii[i],.75,cannonTankDirect[i],cannonInfantry[i],cannonJeep[i],cannonTank[i]);
            var primary=enemy(EnemyType.TANK,0,0);
            double outsideCannon=cannon.getSplashRadius()+4;
            var group=List.of(primary,enemy(EnemyType.NORMAL,outsideCannon,0),enemy(EnemyType.SCOUT,-outsideCannon,0));
            assert fireAtImpact(MORTAR,mortar.getDamage(),mortar.getSplashRadius(),primary,group).hasImpacted();
            assert group.subList(1,3).stream().allMatch(infantry->damageTaken(infantry)>0);
            if(i<2) {
                assert mortar.upgrade()&&cannon.upgrade();
            }
        }
    }

    private static void checkProfile(Tower tower,double blastRadius,double shockShare,int direct,int infantryHit,int jeepHit,int tankHit) {
        var target=enemy(EnemyType.TANK,0,0);
        var infantry=enemy(EnemyType.ELITE,0,0);
        var jeep=enemy(EnemyType.JEEP,0,0);
        var tank=enemy(EnemyType.TANK,0,0);
        var shell=tower.fire(10,target,SLOT.getPosition());
        assert shell!=null&&shell.getSplashRadius()==blastRadius;
        assert shell.getShockwaveRadius()==blastRadius*shockShare;
        var group=List.of(target,infantry,jeep,tank);
        assert !shell.update(0,group)&&!shell.hasImpacted()&&damageTaken(infantry)==0;
        assert shell.update(1,group)&&shell.hasImpacted();
        assert damageTaken(target)==direct;
        assert damageTaken(infantry)==infantryHit;
        assert damageTaken(jeep)==jeepHit;
        assert damageTaken(tank)==tankHit;
    }

    private static void checkDistanceAndAltitude() {
        for(TowerType type:List.of(MORTAR,CANNON)) {
            int baseDamage=type.getDamage();
            double blastRadius=type.getSplashRadius();
            double shockRadius=blastRadius*(type==MORTAR?.85:.75);
            var primary=enemy(EnemyType.TANK,0,0);
            var close=enemy(EnemyType.NORMAL,0,0);
            var middle=enemy(EnemyType.NORMAL,blastRadius/2,0);
            var sameDepth=enemy(EnemyType.NORMAL,0,blastRadius/2*GroundRange.ASPECT);
            var shockEdge=enemy(EnemyType.NORMAL,shockRadius,0);
            var blastEdge=enemy(EnemyType.NORMAL,blastRadius,0);
            var outside=enemy(EnemyType.NORMAL,0,(blastRadius+1)*GroundRange.ASPECT);
            var cruise=enemy(EnemyType.AIRCRAFT,0,0);
            var screenOverlap=enemy(EnemyType.AIRCRAFT,0,cruise.getAltitude());
            var low=aircraft(0,0,blastRadius/2);
            var outsideSlant=aircraft(blastRadius*.8,0,blastRadius*.7);
            var altitudeEdge=aircraft(0,0,blastRadius);
            var leaked=new Enemy(EnemyType.NORMAL,List.of(new Point2D.Double(X,Y)));
            var group=List.of(primary,close,middle,sameDepth,shockEdge,blastEdge,outside,cruise,screenOverlap,
                low,outsideSlant,altitudeEdge,leaked);
            fireAtImpact(type,baseDamage,blastRadius,primary,group);
            assert damageTaken(close)>damageTaken(middle)&&damageTaken(middle)>damageTaken(shockEdge);
            assert damageTaken(middle)==damageTaken(sameDepth);
            assert damageTaken(shockEdge)==(type==MORTAR?5:9):"Only blast remains at the shockwave boundary";
            for(Enemy unaffected:List.of(blastEdge,outside,cruise,screenOverlap,outsideSlant,altitudeEdge,leaked)) {
                assert damageTaken(unaffected)==0;
            }
            assert damageTaken(low)==(type==MORTAR?3:5);
            assert new Tower(SLOT,TowerType.RADAR).targetInRange(List.of(cruise))==cruise;
            assert new Tower(SLOT,type).targetInRange(List.of(low,cruise))==null;
        }
    }

    private static void checkImpactAccounting() {
        var primary=enemy(EnemyType.TANK,0,0);
        var jeep=enemy(EnemyType.JEEP,0,0);
        var group=List.of(primary,jeep);
        var mortar=fireAtImpact(MORTAR,45,72,primary,group);
        var cannon=fireAtImpact(CANNON,119,52,primary,group);
        assert damageTaken(primary)==14+169&&damageTaken(jeep)==18+28;
        assert mortar.update(1,group)&&cannon.update(1,group);
        assert damageTaken(primary)==14+169&&damageTaken(jeep)==18+28;

        primary.takeDamage(primary.getHp());
        assert fireAtImpact(CANNON,119,52,primary,group).hasImpacted();
        assert damageTaken(jeep)==18+28+28;
    }

    private static void checkFootprint() {
        var image=new BufferedImage(220,220,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        try {
            var effects=new ShellImpactEffects();
            effects.draw(g,110,110,72,61.2,.7,true);
            assert image.getRGB(110,110)!=0;
            assert image.getRGB(180,110)!=0&&image.getRGB(110,149)!=0;
            assert image.getRGB(185,110)==0&&image.getRGB(110,153)==0;
        } finally {
            g.dispose();
        }
    }

    private static void checkRewardsAndReplay(Difficulty difficulty) {
        var game=new Game(new MapManager(),new RecordStore(null));
        var combat=new CombatModule(game);
        game.addModule(combat);
        game.getTutorial().disable();
        game.startGame(difficulty);
        try {
            int startingGold=field("gold").getInt(combat);
            int baseHealth=field("baseHealth").getInt(combat);
            var modifiers=CombatBalance.wave(1).modifiers(CombatBalance.settings(difficulty),1);
            var primary=new Enemy(EnemyType.TANK,X,Y,modifiers) {};
            var secondary=new Enemy(EnemyType.SCOUT,X,Y,modifiers) {};
            var survivor=new Enemy(EnemyType.TANK,X,Y,modifiers) {};
            primary.takeDamage(primary.getHp()-1);
            secondary.takeDamage(secondary.getHp()-1);
            addEntries(combat,"enemies",List.of(primary,secondary,survivor));
            var shell=new Tower(SLOT,CANNON).fire(0,primary,new Point2D.Double(X,Y));
            var secondShell=new Tower(SLOT,MORTAR).fire(0,primary,new Point2D.Double(X,Y));
            addEntries(combat,"projectiles",List.of(shell,secondShell));
            game.pause();
            game.update(.1);
            assert !shell.hasImpacted()&&!secondShell.hasImpacted()&&!secondary.isDead();
            game.resume();
            game.update(.1);
            int gold=startingGold+primary.getReward()+secondary.getReward();
            assert shell.hasImpacted()&&secondShell.hasImpacted()&&combat.getEnemyCount()==1;
            assert damageTaken(survivor)==29;
            var scene=new BufferedImage(1280,720,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=scene.createGraphics();
            try {
                game.render(g);
                game.update(.2);
                game.render(g);
                game.update(.3);
            } finally {
                g.dispose();
            }
            assert damageTaken(survivor)==29;
            assert field("gold").getInt(combat)==gold&&field("kills").getInt(combat)==2;
            game.finishGame(GameState.GAME_OVER);
            var result=game.getRecords().getLastRun();
            assert result.score()==RecordStore.calculateScore(false,2,baseHealth,gold);
            if(difficulty==Difficulty.CUSTOM) {
                assert game.getRecords().getCustomVictories().isEmpty();
                assert game.getRecords().getLatestCustom().score()==result.score();
            } else assert game.getRecords().getBest(difficulty).score()==result.score();
            game.startGame(difficulty);
            assert combat.getEnemyCount()==0&&field("kills").getInt(combat)==0;
            assert field("gold").getInt(combat)==startingGold&&game.getRecords().getLastRun()==null;
        } catch(ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static Projectile fireAtImpact(TowerType type,int damage,double radius,Enemy primary,List<Enemy> group) {
        var shell=new Projectile(primary.getX(),primary.getY(),primary,damage,type.getProjectileSpeed(),radius,type);
        assert shell.update(0,group)&&shell.hasImpacted();
        return shell;
    }

    private static Enemy enemy(EnemyType type,double dx,double dy) {
        return new Enemy(type,X+dx,Y+dy);
    }

    private static Enemy aircraft(double dx,double dy,double altitude) {
        return new Enemy(EnemyType.AIRCRAFT,X+dx,Y+dy) {
            @Override public double getAltitude() { return altitude; }
        };
    }

    private static int damageTaken(Enemy enemy) { return enemy.getMaxHp()-enemy.getHp(); }

    private static java.lang.reflect.Field field(String name) throws ReflectiveOperationException {
        var field=CombatModule.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    @SuppressWarnings("unchecked")
    private static void addEntries(CombatModule combat,String name,List<?> values) throws ReflectiveOperationException {
        ((Collection<Object>)field(name).get(combat)).addAll(values);
    }
}
