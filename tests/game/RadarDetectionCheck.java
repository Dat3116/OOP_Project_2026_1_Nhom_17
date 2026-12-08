package game;

import entities.Enemy;
import entities.EnemyType;
import entities.Tower;
import entities.TowerType;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import javax.swing.SwingUtilities;
import map.GroundRange;
import map.MapManager;
import map.TowerSlot;
import render.BattlefieldArt;

public final class RadarDetectionCheck {
    private static final Point2D.Double ORIGIN=new Point2D.Double(480,320);
    private static final TowerSlot SLOT=new TowerSlot("radar-test",ORIGIN.x,ORIGIN.y,32);
    private static final TowerType RADAR=TowerType.SCOUT_RADAR;

    public static void main(String[] args) throws Exception {
        visibilityAndDamage();
        sweepAndAircraft();
        scanBoundaries();
        temporaryTracking();
        overlappingAndUpgrade();
        frames();
        SwingUtilities.invokeAndWait(()->{
            operationalLifecycle();
            combatNightTransitions();
        });
        System.out.println("Scout radar: visibility, moving sweeps, expiry, aircraft, AOE, forward frame loop, fan geometry, pause and lifecycle passed.");
    }

    @SuppressWarnings("unchecked")
    private static void combatNightTransitions() {
        try {
            var game=new Game(new MapManager(),new RecordStore(null));
            var combat=new CombatModule(game);
            game.addModule(combat);
            game.getTutorial().disable();
            game.startGame(Difficulty.NORMAL);
            fanGeometry(combat);
            var slot=game.getCurrentMap().getTowerSlots().get(8);
            var center=game.getMapRenderer().getPaintedCenter(slot);
            var enemies=(List<Enemy>)field("enemies",combat).get(combat);
            var far=new Enemy(EnemyType.ELITE,center.getX()+195,center.getY());
            field("firstWaveCountdown",combat).setDouble(combat,1000);
            combat.onSlotSelected(slot);
            assert combat.onKeyPressed(KeyEvent.VK_1);
            game.update(5.01);
            enemies.add(far);
            for(int i=0;i<6;i++) game.update(.05);
            int hpAfterDay=far.getHp();
            assert hpAfterDay<far.getMaxHp()&&((List<?>)field("projectiles",combat).get(combat)).isEmpty();

            field("wave",combat).setInt(combat,2);
            var close=new Enemy(EnemyType.NORMAL,center.getX()-120,center.getY());
            enemies.add(close);
            for(int i=0;i<14;i++) game.update(.05);
            assert far.getHp()==hpAfterDay&&close.getHp()<close.getMaxHp();
            enemies.remove(close);
            field("wave",combat).setInt(combat,3);
            for(int i=0;i<13;i++) game.update(.05);
            assert far.getHp()<hpAfterDay;
        } catch(ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static void fanGeometry(CombatModule combat) throws ReflectiveOperationException {
        var range=CombatModule.class.getDeclaredMethod("setRangeEllipse",double.class,double.class,double.class);
        var fan=CombatModule.class.getDeclaredMethod("drawScanFan",Graphics2D.class,double.class);
        range.setAccessible(true);
        fan.setAccessible(true);
        for(int level=1;level<=3;level++) {
            double angle=-37,radius=RADAR.stats(level).range();
            range.invoke(combat,ORIGIN.x,ORIGIN.y,radius);
            var image=new BufferedImage(960,640,BufferedImage.TYPE_INT_ARGB);
            var graphics=image.createGraphics();
            try {
                fan.invoke(combat,graphics,Math.toRadians(angle));
            } finally {
                graphics.dispose();
            }
            int rim=alphaAt(image,polar(angle,radius-3));
            assert rim>0&&alphaAt(image,polar(angle,radius*.5))>rim;
            assert alphaAt(image,polar(angle,radius+3))==0;
            assert alphaAt(image,polar(angle-57,radius-3))>0;
            assert alphaAt(image,polar(angle+57,radius-3))>0;
            assert alphaAt(image,polar(angle-63,radius-3))==0;
            assert alphaAt(image,polar(angle+63,radius-3))==0;
        }
    }

    private static int alphaAt(BufferedImage image,Point2D.Double p) {
        return image.getRGB((int)Math.round(p.x),(int)Math.round(p.y))>>>24;
    }

    private static void visibilityAndDamage() {
        var radar=new Tower(SLOT,RADAR);
        var gun=new Tower(SLOT,TowerType.MACHINE_GUN);
        var nearby=enemy(EnemyType.NORMAL,-80,120);
        var hidden=enemy(EnemyType.NORMAL,-18,192);
        var detected=enemy(EnemyType.NORMAL,-104,197);
        var tooFar=enemy(EnemyType.NORMAL,-104,245);
        assert target(gun,hidden,false,0)==hidden;
        assert target(gun,hidden,true,0)==null;
        assert target(gun,nearby,true,0)==nearby;
        assert target(gun,detected,true,0)==null;
        radar.scan(.22,.22,List.of(detected,hidden,tooFar),ORIGIN);
        assert target(gun,detected,true,.22)==detected;
        assert target(gun,hidden,true,.22)==null;
        assert tooFar.isRadarDetected(.22)&&target(gun,tooFar,true,.22)==null;
        assert gun.getRange()==226&&gun.getNightVisionRange()==226*.6;
        assert target(radar,nearby,false,.22)==null&&radar.fire(1,nearby,ORIGIN)==null;

        var projectile=gun.fire(0,detected,ORIGIN,ORIGIN,true,.22);
        assert projectile!=null;
        assert gun.fire(0,detected,ORIGIN,ORIGIN,true,.22)==null;
        double expired=.22+RADAR.stats(1).detectionMemorySeconds();
        assert target(gun,detected,true,expired)==null;
        assert gun.fire(6,detected,ORIGIN,ORIGIN,true,expired)==null;
        assert gun.fire(0,nearby,ORIGIN,ORIGIN,true,expired)!=null;
        assert target(gun,detected,false,expired)==detected;
        projectile.update(1,List.of(detected));
        assert projectile.hasImpacted()&&detected.getHp()<detected.getMaxHp();

        var mortar=new Tower(SLOT,TowerType.MORTAR_82);
        var primary=enemy(EnemyType.ELITE,-34,230);
        var splash=new Enemy(EnemyType.ELITE,primary.getX()+42,primary.getY());
        var insideDeadZone=enemy(EnemyType.NORMAL,-101,55);
        var tracker=new Tower(SLOT,RADAR);
        tracker.scan(.22,.22,List.of(primary,splash,insideDeadZone),ORIGIN);
        assert primary.isRadarDetected(.22)&&!splash.isRadarDetected(.22);
        assert target(mortar,insideDeadZone,true,.22)==null;
        var shell=mortar.fire(0,primary,ORIGIN,ORIGIN,true,.22);
        assert shell!=null&&shell.update(1,List.of(primary,splash));
        assert splash.getHp()<splash.getMaxHp()&&!splash.isRadarDetected(expired);
    }

    private static void sweepAndAircraft() {
        var radar=new Tower(SLOT,RADAR);
        var acrossWest=enemy(EnemyType.NORMAL,172,210);
        radar.scan(.32,.32,List.of(acrossWest),ORIGIN);
        assert !acrossWest.isRadarDetected(.32);
        radar.scan(.82,1.14,List.of(acrossWest),ORIGIN);
        assert acrossWest.isRadarDetected(1.14);
        radar.scan(4,5.14,List.of(acrossWest),ORIGIN);
        assert acrossWest.isRadarDetected(6);
        var second=new Tower(SLOT,RADAR);
        second.scan(4,9.14,List.of(acrossWest),ORIGIN);
        assert acrossWest.isRadarDetected(10);
        radar.takeDamage(radar.getHp());
        radar.scan(4,13.14,List.of(acrossWest),ORIGIN);
        assert !acrossWest.isRadarDetected(13.14);

        var moving=new MovingEnemy(-65,365);
        moving.rememberScanPosition();
        moving.position=polar(-140,365);
        new Tower(SLOT,RADAR).scan(.1,.1,List.of(moving),ORIGIN);
        assert moving.isRadarDetected(.1):"An enemy crossed the beam while both endpoints were outside range";

        var plane=enemy(EnemyType.AIRCRAFT,-94,310);
        var outsideSlant=enemy(EnemyType.AIRCRAFT,-94,330);
        second.scan(.1,9.24,List.of(plane,outsideSlant),ORIGIN);
        assert plane.isRadarDetected(9.24)&&!outsideSlant.isRadarDetected(9.24);
        var antiAir=new Tower(SLOT,TowerType.RADAR);
        assert target(antiAir,plane,true,9.24)==plane;
        assert target(antiAir,outsideSlant,true,9.24)==outsideSlant;
        assert target(new Tower(SLOT,TowerType.ARTILLERY_105),plane,true,9.24)==null;
        assert target(antiAir,acrossWest,true,9.24)==null;
        double angle=second.getScanAngle();
        assert second.upgrade()&&second.getRange()==395&&second.getScanAngle()==angle;
    }

    private static void scanBoundaries() {
        var radar=new Tower(SLOT,RADAR);
        var antiAir=new Tower(SLOT,TowerType.RADAR);
        for(int level=1;level<=3;level++) {
            double range=radar.getRange();
            double angle=Math.toDegrees(radar.getScanAngle());
            var port=enemy(EnemyType.NORMAL,angle-59,range-1);
            var starboard=enemy(EnemyType.NORMAL,angle+59,range-1);
            var outsidePort=enemy(EnemyType.NORMAL,angle-61,range-1);
            var outsideStarboard=enemy(EnemyType.NORMAL,angle+61,range-1);
            var outsideRadius=enemy(EnemyType.NORMAL,angle,range+1);
            double step=.005;
            radar.scan(step,level,List.of(port,starboard,outsidePort,outsideStarboard,outsideRadius),ORIGIN);
            assert port.isRadarDetected(level)&&starboard.isRadarDetected(level);
            assert !outsidePort.isRadarDetected(level)&&!outsideStarboard.isRadarDetected(level);
            assert !outsideRadius.isRadarDetected(level);
            double expectedTurn=360*step/RADAR.stats(level).interval();
            assert Math.abs(angle-Math.toDegrees(radar.getScanAngle())-expectedTurn)<1e-9;

            double airRange=antiAir.getRange();
            var aircraft=enemy(EnemyType.AIRCRAFT,0,airRange-1);
            assert target(antiAir,aircraft,false,level)==aircraft;
            assert target(antiAir,aircraft,true,level)==aircraft&&!aircraft.isRadarDetected(level);
            assert antiAir.fire(2,aircraft,ORIGIN,ORIGIN,true,level)!=null;
            assert target(antiAir,enemy(EnemyType.AIRCRAFT,0,airRange+1),true,level)==null;
            assert target(antiAir,port,true,level)==null;
            if(level<3) assert radar.upgrade()&&antiAir.upgrade();
        }
    }

    private static void temporaryTracking() {
        double[] ranges={340,395,450},memories={1.5,1.8,2.1},periods={4,3.8,3.6};
        var radar=new Tower(SLOT,RADAR);
        for(int level=1;level<=3;level++) {
            var stats=RADAR.stats(level);
            double period=periods[level-1],memory=memories[level-1];
            assert radar.getRange()==ranges[level-1]&&stats.interval()==period&&stats.detectionMemorySeconds()==memory;
            var stationary=enemy(EnemyType.NORMAL,Math.toDegrees(radar.getScanAngle()),145);
            boolean seen=false;
            int loss=0,longestLoss=0,reacquisitions=0;
            double step=.005;
            for(int tick=1;tick*step<=3*period;tick++) {
                double time=tick*step;
                radar.scan(step,time,List.of(stationary),ORIGIN);
                if(stationary.isRadarDetected(time)) {
                    seen=true;
                    if(loss>0) {
                        longestLoss=Math.max(longestLoss,loss);
                        reacquisitions++;
                    }
                    loss=0;
                } else if(seen) loss++;
            }
            double idealGap=period*2/3-memory;
            assert reacquisitions>=2&&Math.abs(longestLoss*step-idealGap)<.016:
                "Level "+level+" dark interval "+longestLoss*step+" expected "+idealGap;
            if(level<3) assert radar.upgrade();
        }

        var map=new MapManager().getMaps().get(0);
        var route=map.getPaths().get(0);
        var entering=new Enemy(EnemyType.NORMAL,route);
        var entrance=new Point2D.Double(25,entering.getY());
        var entranceRadar=new Tower(SLOT,RADAR);
        boolean spotted=false,expiredBeyondCoverage=false;
        for(int tick=1;tick<=4000;tick++) {
            entering.rememberScanPosition();
            entering.move(.02);
            double time=tick*.02;
            entranceRadar.scan(.02,time,List.of(entering),entrance);
            spotted|=entering.isRadarDetected(time);
            double distance=GroundRange.distanceSquared(entering.getX()-entrance.x,entering.getY()-entrance.y);
            if(distance>490*490&&!entering.hasReachedEnd()) {
                expiredBeyondCoverage=!entering.isRadarDetected(time);
                break;
            }
        }
        assert spotted&&expiredBeyondCoverage;
    }

    private static void overlappingAndUpgrade() {
        var high=new Tower(SLOT,RADAR);
        var low=new Tower(SLOT,RADAR);
        var victim=enemy(EnemyType.NORMAL,-90,150);
        high.scan(.01,.01,List.of(victim),ORIGIN);
        assert high.upgrade()&&high.upgrade();
        assert !victim.isRadarDetected(1.51):"An upgrade extended a previous tag";
        high.scan(.01,2,List.of(victim),ORIGIN);
        low.scan(.01,2.1,List.of(victim),ORIGIN);
        assert victim.isRadarDetected(4.09)&&!victim.isRadarDetected(4.1);
        var farSide=enemy(EnemyType.NORMAL,90,150);
        high.scan(.01,2.2,List.of(farSide),ORIGIN);
        assert !farSide.isRadarDetected(2.2):"Radius alone renewed a tag";
    }

    private static void frames() throws Exception {
        var index=Class.forName("render.ScoutRadarArt").getDeclaredMethod("frameIndex",double.class);
        index.setAccessible(true);
        assert (int)index.invoke(null,Math.PI/2)==0;
        assert (int)index.invoke(null,0d)==9;
        assert (int)index.invoke(null,-Math.PI)==25;
        var radar=new Tower(SLOT,RADAR);
        var fingerprints=new HashSet<Integer>();
        int[] base=null;
        int last=-1,rollovers=0;
        for(int sample=0;sample<=1600;sample++) {
            double angle=radar.getScanAngle();
            radar.scan(.005,(sample+1)*.005,List.of(),ORIGIN);
            assert radar.getScanAngle()<angle;
            int frame=(int)index.invoke(null,angle);
            if(frame==last) continue;
            assert last<0||frame==(last+1)%32:"Unexpected step "+last+" to "+frame;
            if(last==31) rollovers++;
            last=frame;
            if(sample>800) continue;
            var image=new BufferedImage(160,150,BufferedImage.TYPE_INT_ARGB);
            var g=image.createGraphics();
            BattlefieldArt.tower(g,RADAR,0,80,110,angle,0);
            g.dispose();
            int[] currentBase=image.getRGB(32,88,96,31,null,0,96);
            if(base==null) base=currentBase;
            assert Arrays.equals(base,currentBase):"Lower assembly shifted in frame "+frame;
            fingerprints.add(Arrays.hashCode(image.getRGB(0,0,160,150,null,0,160)));
        }
        assert fingerprints.size()==32&&rollovers==2;
    }

    @SuppressWarnings("unchecked")
    private static void operationalLifecycle() {
        try {
            var game=new Game(new MapManager(),new RecordStore(null));
            var combat=new CombatModule(game);
            game.addModule(combat);
            game.getTutorial().disable();
            game.startGame(Difficulty.NORMAL);
            var slot=game.getCurrentMap().getTowerSlots().get(0);
            var center=game.getMapRenderer().getPaintedCenter(slot);
            var enemy=new Enemy(EnemyType.NORMAL,center.getX(),center.getY()-120*GroundRange.ASPECT);
            var enemies=(List<Enemy>)field("enemies",combat).get(combat);
            enemies.add(enemy);
            field("firstWaveCountdown",combat).setDouble(combat,1000);
            combat.onSlotSelected(slot);
            assert combat.onKeyPressed(KeyEvent.VK_5);
            game.update(5.9);
            assert !enemy.isRadarDetected(5.9);
            game.update(.11);
            assert !enemy.isRadarDetected(6.01);
            game.update(.02);
            assert enemy.isRadarDetected(6.03);
            var towers=(Map<String,Tower>)field("towers",combat).get(combat);
            Tower radar=towers.get(slot.getId());
            double angle=radar.getScanAngle();
            game.pause();
            game.update(20);
            assert Math.abs(field("visualTime",combat).getDouble(combat)-6.03)<1e-8;
            assert radar.getScanAngle()==angle;
            game.resume();
            combat.onSlotSelected(slot);
            assert combat.onKeyPressed(KeyEvent.VK_X);
            game.update(1.4);
            assert enemy.isRadarDetected(7.43);
            game.update(.2);
            assert !enemy.isRadarDetected(7.63)&&!slot.isOccupied();
        } catch(ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static java.lang.reflect.Field field(String name,CombatModule combat) throws ReflectiveOperationException {
        var field=combat.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Enemy target(Tower tower,Enemy enemy,boolean night,double time) {
        return tower.targetInRange(List.of(enemy),ORIGIN,night,time);
    }

    private static Point2D.Double polar(double degrees,double distance) {
        double angle=Math.toRadians(degrees);
        return new Point2D.Double(ORIGIN.x+distance*Math.cos(angle),ORIGIN.y+distance*GroundRange.ASPECT*Math.sin(angle));
    }

    private static Enemy enemy(EnemyType type,double degrees,double distance) {
        var p=polar(degrees,distance);
        return new Enemy(type,p.x,p.y);
    }

    private static final class MovingEnemy extends Enemy {
        private Point2D.Double position;

        MovingEnemy(double degrees,double distance) {
            super(EnemyType.SCOUT,0,0);
            position=polar(degrees,distance);
        }

        @Override public double getX() { return position.x; }
        @Override public double getY() { return position.y; }
    }
}
