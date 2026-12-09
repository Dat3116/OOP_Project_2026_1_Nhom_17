package game;

import audio.GameAudio.Cue;
import entities.Enemy;
import entities.EnemyType;
import entities.PatrolAircraft;
import entities.Tower;
import java.awt.*;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import map.GameMap;
import map.GroundRange;
import ui.BattlefieldArt;
import ui.AirRaidEffects;
import ui.ReviewedArt;

final class TrenchDefense {
    static final double TANK_MIN_RANGE=38;
    private static final double TOP_FLIGHT_LANE=PatrolAircraft.ALTITUDE+104;
    private final Game game;
    private final Map<Enemy,CounterAim> enemyFire=new IdentityHashMap<>();
    private final List<CounterShot> shots=new ArrayList<>();
    private final List<AirRaid> airRaids=new ArrayList<>();
    private static final class AirRaid {
        private final PatrolAircraft.BombDrop drop;
        private final int damage;
        private boolean impacted;
        private AirRaid(PatrolAircraft.BombDrop drop,int damage) {
            this.drop=drop;
            this.damage=damage;
        }
    }
    private static final double FIRE_FLASH_SECONDS=.18;

    private static final class CounterAim {
        private double heading,cooldown=.5,firedAt=Double.NEGATIVE_INFINITY;

        private CounterAim(double heading) { this.heading=heading; }

        private boolean turn(double desired,double maxStep) {
            double difference=Math.IEEEremainder(desired-heading,2*Math.PI);
            heading=Math.IEEEremainder(heading+Math.max(-maxStep,Math.min(maxStep,difference)),2*Math.PI);
            return Math.abs(difference)<=maxStep;
        }
    }

    private record CounterTarget(Tower tower,Point2D point) {}

    private static final class CounterShot {
        private final double x,y,targetX,targetY,time,travel;
        private final boolean tank;
        private final CounterTarget target;
        private final int damage;
        private boolean landed;

        private CounterShot(double x,double y,double targetY,double time,double travel,
                            boolean tank,CounterTarget target,int damage) {
            this.x=x;
            this.y=y;
            targetX=target.point().getX();
            this.targetY=targetY;
            this.time=time;
            this.travel=travel;
            this.tank=tank;
            this.target=target;
            this.damage=damage;
        }

        private double effectTime() { return tank?.43:.22; }
    }

    TrenchDefense(Game game) { this.game=game; }

    double tankRange() {
        return CombatBalance.settings(game.getDifficulty()).tankRange();
    }

    void reset() {
        enemyFire.clear();
        shots.clear();
        airRaids.clear();
    }

    boolean hasIncomingBombs() {
        for(AirRaid raid:airRaids) if(!raid.impacted) return true;
        return false;
    }

    void update(double seconds,double time,Iterable<Tower> towers,List<Enemy> enemies,boolean towersShielded) {
        updateAircraft(seconds,time,towers,enemies,towersShielded);
        counterFire(seconds,time,enemies,towers);
        resolveCounterShots(time,towersShielded);
    }

    private void updateAircraft(double seconds,double time,Iterable<Tower> towers,List<Enemy> enemies,boolean towersShielded) {
        for(Enemy enemy:enemies) {
            if(enemy instanceof PatrolAircraft plane) {
                plane.fly(seconds,time-seconds,()->planPass(towers),
                    drop->airRaids.add(new AirRaid(drop,plane.getAttackDamage())));
            }
        }
        for(AirRaid raid:airRaids) {
            double age=time-raid.drop.releaseTime();
            if(raid.impacted||age<PatrolAircraft.BOMB_FALL_SECONDS) continue;
            raid.impacted=true;
            double x=raid.drop.xAt(PatrolAircraft.BOMB_FALL_SECONDS),y=raid.drop.y();
            if(!towersShielded) {
                for(Tower tower:towers) {
                    Point2D point=game.getMapRenderer().getPaintedCenter(tower.getSlot());
                    tower.takeDamage(blastDamage(raid.damage,x,y,point));
                }
            }
            play(Cue.IMPACT_ARTILLERY);
        }
        airRaids.removeIf(raid->time-raid.drop.releaseTime()>=PatrolAircraft.BOMB_FALL_SECONDS+AirRaidEffects.SMOKE_SECONDS);
    }

    private static int blastDamage(int damage,double x,double y,Point2D point) {
        double radius=PatrolAircraft.BOMB_BLAST_RADIUS;
        double distanceSquared=GroundRange.distanceSquared(x-point.getX(),y-point.getY());
        if(distanceSquared>radius*radius) return 0;
        double fraction=Math.sqrt(distanceSquared)/radius;
        return (int)Math.round(damage*Math.min(1,1.5-fraction));
    }

    private Point2D.Double planPass(Iterable<Tower> towers) {
        List<List<Point2D.Double>> bands=List.of(new ArrayList<>(),new ArrayList<>(),new ArrayList<>());
        for(Tower tower:towers) {
            if(tower.getHp()>0) addAirTarget(bands,game.getMapRenderer().getPaintedCenter(tower.getSlot()));
        }
        List<Integer> occupied=new ArrayList<>(3);
        for(int i=0;i<bands.size();i++) if(!bands.get(i).isEmpty()) occupied.add(i);
        var random=ThreadLocalRandom.current();
        double bandHeight=GameMap.HEIGHT/(double)bands.size();
        if(occupied.isEmpty()) {
            double lane=bandHeight*(random.nextInt(bands.size())+.5);
            return new Point2D.Double(Double.NaN,Math.max(TOP_FLIGHT_LANE,lane));
        }
        int band=occupied.get(random.nextInt(occupied.size()));
        List<Point2D.Double> targets=bands.get(band);
        Point2D.Double anchor=targets.get(random.nextInt(targets.size()));
        double direction=random.nextDouble(2*Math.PI);
        double offset=random.nextDouble(22,PatrolAircraft.BOMB_BLAST_RADIUS*.72);
        double x=anchor.x+Math.cos(direction)*offset;
        double y=anchor.y+Math.sin(direction)*offset*GroundRange.ASPECT;
        if(band==0) {
            double room=PatrolAircraft.BOMB_BLAST_RADIUS*GroundRange.ASPECT*.60;
            y=Math.max(y,Math.min(TOP_FLIGHT_LANE,anchor.y+room));
        }
        return new Point2D.Double(Math.max(0,Math.min(GameMap.WIDTH,x)),
            Math.max(band*bandHeight,Math.min(Math.nextDown((band+1)*bandHeight),y)));
    }

    private static void addAirTarget(List<List<Point2D.Double>> bands,Point2D.Double point) {
        int band=(int)(point.y*3/GameMap.HEIGHT);
        bands.get(Math.max(0,Math.min(2,band))).add(point);
    }

    private void counterFire(double seconds,double time,List<Enemy> enemies,Iterable<Tower> towers) {
        enemyFire.keySet().retainAll(enemies);
        for(Enemy enemy:enemies) {
            if(enemy.isDead()||enemy.getType().isAirborne()) continue;
            boolean jeep=enemy.getType()==EnemyType.JEEP,tank=enemy.getType()==EnemyType.TANK;
            boolean vehicle=jeep||tank;
            double route=enemy.getRouteHeading(),body=Double.isFinite(route)?route:0;
            CounterAim aim=enemyFire.computeIfAbsent(enemy,unused->new CounterAim(body));
            aim.cooldown=Math.max(0,aim.cooldown-seconds);
            if(!vehicle&&aim.cooldown>0) continue;
            if(vehicle&&time-aim.firedAt<FIRE_FLASH_SECONDS) continue;
            CounterTarget target=findCounterTarget(enemy,towers,tank);
            double turnSpeed=(tank?3.9:8.0)*seconds;
            if(target==null) {
                if(time-aim.firedAt>.25) aim.turn(body,turnSpeed);
                continue;
            }
            double dx=target.point().getX()-enemy.getX(),dy=target.point().getY()-enemy.getY();
            boolean aligned=aim.turn(Math.atan2(dy,dx),turnSpeed);
            if(aim.cooldown>0||vehicle&&!aligned) continue;
            aim.firedAt=time;
            aim.cooldown=enemy.getType().getAttackInterval();
            int damage=enemy.getAttackDamage();
            Point muzzle=vehicle?BattlefieldArt.vehicleMuzzle(enemy.getType(),body,aim.heading):new Point(0,-12);
            double x=enemy.getX()+muzzle.x,y=enemy.getY()+muzzle.y;
            double hitY=target.point().getY()-(tank?0:12);
            double travel=tank?Math.max(.14,Point2D.distance(x,y,target.point().getX(),hitY)/490):.11;
            shots.add(new CounterShot(x,y,hitY,time,travel,tank,target,damage));
            if(vehicle) play(tank?Cue.FIRE_TANK:Cue.FIRE_JEEP);
        }
    }

    private CounterTarget findCounterTarget(Enemy enemy,Iterable<Tower> towers,boolean tank) {
        double maximum=tank?tankRange():enemy.getType().getAttackRange();
        double nearest=maximum*maximum;
        double minimum=tank?TANK_MIN_RANGE*TANK_MIN_RANGE:0;
        CounterTarget target=null;
        if(tank) {
            for(Tower tower:towers) {
                if(tower.getHp()==0) continue;
                Point2D point=game.getMapRenderer().getPaintedCenter(tower.getSlot());
                double distance=counterDistance(enemy,point,tank);
                if(distance>=minimum&&distance<nearest) {
                    nearest=distance;
                    target=new CounterTarget(tower,point);
                }
            }
        }
        return target;
    }

    private static double counterDistance(Enemy enemy,Point2D point,boolean elliptical) {
        double dx=point.getX()-enemy.getX(),dy=point.getY()-enemy.getY();
        return elliptical?GroundRange.distanceSquared(dx,dy):dx*dx+dy*dy;
    }

    private void resolveCounterShots(double time,boolean towersShielded) {
        for(CounterShot shot:shots) {
            if(shot.landed||time-shot.time<shot.travel) continue;
            shot.landed=true;
            CounterTarget target=shot.target;
            if(target.tower()!=null&&!towersShielded) {
                target.tower().takeDamage(shot.damage);
            }
            if(shot.tank) play(Cue.IMPACT_TANK);
        }
        shots.removeIf(shot->time-shot.time>=shot.travel+shot.effectTime());
    }

    private void play(Cue cue) {
        game.getAudioSettings().getPlayback().play(cue);
    }


    void draw(Graphics2D g,double time) {
        for(CounterShot shot:shots) {
            double age=time-shot.time;
            var effect=shot.tank?ReviewedArt.Effect.TANK:ReviewedArt.Effect.TRACER;
            if(age<shot.travel) {
                double t=age/shot.travel,dx=shot.targetX-shot.x,dy=shot.targetY-shot.y;
                ReviewedArt.projectile(g,effect,shot.x+dx*t,shot.y+dy*t,Math.atan2(dy,dx));
            } else {
                ReviewedArt.impact(g,effect,shot.targetX,shot.targetY,(age-shot.travel)/shot.effectTime());
            }
        }
        for(AirRaid raid:airRaids) AirRaidEffects.draw(g,raid.drop,time);
    }

    double weaponHeading(Enemy enemy,double bodyHeading) {
        CounterAim aim=enemyFire.get(enemy);
        return aim==null?bodyHeading:aim.heading;
    }

    double weaponFlash(Enemy enemy,double time) {
        CounterAim aim=enemyFire.get(enemy);
        return aim==null?0:Math.max(0,1-(time-aim.firedAt)/FIRE_FLASH_SECONDS);
    }
}
