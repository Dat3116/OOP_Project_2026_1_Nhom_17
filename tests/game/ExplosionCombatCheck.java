package game;

import entities.Enemy;
import entities.EnemyType;
import entities.Projectile;
import entities.TowerType;
import java.awt.geom.Point2D;
import java.lang.reflect.Field;
import java.util.List;
import javax.swing.SwingUtilities;
import map.GroundRange;
import map.MapManager;

public final class ExplosionCombatCheck {
    public static void main(String[] args) throws Exception {
        MemoryPreferences.install();
        for(TowerType type:List.of(TowerType.MORTAR_82,TowerType.ARTILLERY_105)) checkImpact(type);
        SwingUtilities.invokeAndWait(ExplosionCombatCheck::checkBattleRewards);
        System.out.println("Shell impacts, damage falloff, ground geometry, immunity, kills and gold passed.");
    }

    private static void checkImpact(TowerType type) {
        double radius=type.stats(1).splash();
        Enemy target=enemy(EnemyType.TANK,0,0);
        Enemy infantry=enemy(EnemyType.NORMAL,1,0);
        Enemy elite=enemy(EnemyType.ELITE,radius*.25,0);
        Enemy jeep=enemy(EnemyType.JEEP,1,0);
        Enemy tank=enemy(EnemyType.TANK,1,0);
        Enemy airborne=enemy(EnemyType.AIRCRAFT,0,0);
        Enemy shielded=enemy(EnemyType.TANK,1,0);
        Enemy boundary=enemy(EnemyType.NORMAL,radius,0);
        Enemy outside=enemy(EnemyType.NORMAL,radius+1,0);
        Enemy deeper=enemy(EnemyType.NORMAL,0,GroundRange.ASPECT*radius*.5);
        Enemy beyondDepth=enemy(EnemyType.NORMAL,0,GroundRange.ASPECT*(radius+1));
        Enemy escaped=new Enemy(EnemyType.NORMAL,List.of(new Point2D.Double(0,0)));
        var enemies=List.of(target,infantry,elite,jeep,tank,airborne,shielded,boundary,outside,deeper,beyondDepth,escaped);
        int damage=50;
        Projectile shot=new Projectile(-200,0,target,damage,400,radius,type);

        assert !shot.update(.1,enemies);
        assert dealt(target)==0&&dealt(infantry)==0;
        assert shot.update(1,enemies,enemy->enemy!=shielded)&&shot.hasImpacted();
        assert dealt(target)==type.damageAgainst(EnemyType.TANK,damage) : "Primary hit once";
        assert dealt(infantry)>dealt(elite)&&dealt(elite)>dealt(deeper)&&dealt(deeper)>0;
        assert dealt(infantry)>dealt(jeep)&&dealt(jeep)>dealt(tank)&&dealt(tank)>0;
        for(Enemy untouched:List.of(airborne,shielded,boundary,outside,beyondDepth,escaped))
            assert dealt(untouched)==0 : untouched.getType()+" at "+untouched.getX()+","+untouched.getY();
        int infantryDamage=dealt(infantry);
        assert shot.update(1,enemies)&&dealt(infantry)==infantryDamage;
        assert dealt(target)==type.damageAgainst(EnemyType.TANK,damage);

        target.takeDamage(target.getHp());
        var lastShot=new Projectile(0,0,target,damage,400,radius,type);
        Enemy survivor=enemy(EnemyType.NORMAL,5,0);
        assert lastShot.update(0,List.of(target,survivor))&&lastShot.hasImpacted();
        assert dealt(survivor)>0 : "A shell in flight still explodes on a destroyed target";
    }

    private static void checkBattleRewards() {
        Game game=new Game(new MapManager());
        CombatModule combat=new CombatModule(game);
        game.addModule(combat);
        game.startGame(Difficulty.NORMAL);
        try {
            Enemy primary=enemy(EnemyType.JEEP,450,420);
            Enemy nearby=enemy(EnemyType.SCOUT,465,421);
            Enemy farther=enemy(EnemyType.ELITE,475,421);
            Enemy survivor=enemy(EnemyType.TANK,550,420);
            for(Enemy target:List.of(primary,nearby,farther)) target.takeDamage(target.getHp()-1);
            var enemies=list(combat,"enemies",Enemy.class);
            enemies.addAll(List.of(primary,nearby,farther,survivor));
            var projectiles=list(combat,"projectiles",Projectile.class);
            projectiles.add(new Projectile(450,420,primary,119,420,52,TowerType.ARTILLERY_105));
            projectiles.add(new Projectile(450,420,primary,45,360,72,TowerType.MORTAR_82));
            Field gold=field("gold"),kills=field("kills");
            int expectedGold=gold.getInt(combat)+primary.getReward()+nearby.getReward()+farther.getReward();
            game.update(0);
            assert gold.getInt(combat)==expectedGold&&kills.getInt(combat)==3;
            assert enemies.equals(List.of(survivor))&&projectiles.isEmpty()&&dealt(survivor)==0;
            game.update(0);
            assert gold.getInt(combat)==expectedGold&&kills.getInt(combat)==3;
        } catch(ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        } finally {
            game.showMainMenu();
        }
    }

    private static Enemy enemy(EnemyType type,double x,double y) { return new Enemy(type,x,y); }
    private static int dealt(Enemy enemy) { return enemy.getMaxHp()-enemy.getHp(); }

    @SuppressWarnings("unchecked")
    private static <T> List<T> list(CombatModule combat,String name,Class<T> kind)
        throws ReflectiveOperationException {
        return (List<T>)field(name).get(combat);
    }

    private static Field field(String name) throws ReflectiveOperationException {
        Field result=CombatModule.class.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }
}
