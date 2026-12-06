package game;

import audio.GameAudio.Cue;
import entities.Enemy;
import entities.EnemyType;
import entities.PatrolAircraft;
import entities.Projectile;
import entities.Tower;
import java.awt.*;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import map.DefenseSlot;
import map.GameMap;
import map.GroundRange;
import map.TowerSlot;
import map.Trench;
import ui.BattlefieldArt;
import ui.BattleHud;
import ui.AirRaidEffects;
import ui.ReviewedArt;
import unit.Squad;
import unit.SquadController.Destination;

final class TrenchDefense {
    private static final int TEAM_SIZE=4;
    static final double TANK_MIN_RANGE=38;
    private static final double TOP_FLIGHT_LANE=PatrolAircraft.ALTITUDE+104;
    private static final double MARKER_RADIUS=25;
    private static final Color TAG=new Color(44,48,30,232);
    private static final Color ACTIVE=new Color(186,208,130);
    private static final Color ROUTE=new Color(211,217,143,190);
    private static final Stroke PATH_STROKE=new BasicStroke(2,BasicStroke.CAP_ROUND,
        BasicStroke.JOIN_ROUND,10,new float[]{5,5},0);
    private final Game game;
    private final Map<TowerSlot,Team> teams=new HashMap<>();
    private final Map<Enemy,CounterAim> enemyFire=new IdentityHashMap<>();
    private final List<Defender> defenders=new ArrayList<>();
    private final List<Defender> visibleDefenders=new ArrayList<>();
    private final List<CounterShot> shots=new ArrayList<>();
    private final List<AirRaid> airRaids=new ArrayList<>();
    private int nextTeam;

    record Defender(Soldier soldier,Squad.UnitPose pose,Team team) {
        boolean visible() { return soldier.hp>0 && soldier.squad!=null; }

        void draw(Graphics2D g,map.MapRenderer mapRenderer) {
            boolean underBridge=pose.phase()==Squad.Phase.RELOCATING && mapRenderer.nearBridge(pose.point());
            Graphics2D layer=g;
            if(underBridge) {
                layer=(Graphics2D)g.create();
                mapRenderer.clipBelowBridge(layer);
            }
            BattlefieldArt.defender(layer,pose,soldier.walked,soldier.angle,soldier.guardHeading,
                soldier.readySeconds,pose.phase()==Squad.Phase.GUARD && soldier.flash>0,
                soldier.hp/(double)team.stats.hp());
            if(underBridge) layer.dispose();
        }
    }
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

    private record CounterTarget(Tower tower,Defender defender,Point2D point) {}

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
        for(Team team:teams.values()) {
            for(Destination goal:team.claims) goal.trench().release(goal.entry().id(),team.id);
        }
        teams.clear();
        enemyFire.clear();
        defenders.clear();
        visibleDefenders.clear();
        shots.clear();
        airRaids.clear();
        nextTeam=0;
    }


    void addBarracks(TowerSlot slot) {
        Team team=new Team("barracks-"+(++nextTeam));
        for(var trench:game.getCurrentMap().getTrenches()) {
            for(var entry:trench.getEntries()) {
                if(!entry.sourceId().equals(slot.getId())) continue;
                List<DefenseSlot> positions=entry.defenseSlots(TEAM_SIZE);
                if(positions.size()==TEAM_SIZE) team.routes.put(new Destination(trench,entry),positions);
            }
        }
        teams.put(slot,team);
    }

    boolean hasBarracks(TowerSlot slot) { return teams.containsKey(slot); }

    void upgradeBarracks(Tower tower) {
        Team team=teams.get(tower.getSlot());
        if(team==null) return;
        var improved=CombatBalance.squad(tower.getLevel());
        int extraHp=improved.hp()-team.stats.hp();
        for(Soldier soldier:team.soldiers) if(soldier.hp>0) soldier.hp+=extraHp;
        team.respawn*=improved.reinforcementSeconds()/team.stats.reinforcementSeconds();
        team.stats=improved;
    }

    boolean hasIncomingBombs() {
        for(AirRaid raid:airRaids) if(!raid.impacted) return true;
        return false;
    }

    void removeBarracks(TowerSlot slot) {
        Team team=teams.get(slot);
        if(team==null) return;
        team.removed=true;
        recall(slot);
    }

    boolean recall(TowerSlot slot) {
        Team team=teams.get(slot);
        if(team==null) return false;
        boolean recalled=team.destination!=null;
        team.destination=null;
        for(Soldier soldier:team.soldiers) {
            if(soldier.squad!=null) recalled|=game.getSquads().recall(soldier.squad.getId());
        }
        team.releaseUnusedSections();
        return recalled;
    }

    boolean canRecall(TowerSlot slot) {
        Team team=teams.get(slot);
        return team!=null&&team.destination!=null;
    }

    List<Destination> choices(TowerSlot slot) {
        Team team=teams.get(slot);
        if(team==null||team.removed||team.alive()==0) return List.of();
        List<Destination> result=new ArrayList<>();
        for(Destination goal:team.routes.keySet()) {
            if(!goal.equals(team.destination)
                &&(team.claims.contains(goal)||goal.trench().getState(goal.entry().id())==Trench.State.AVAILABLE)) {
                result.add(goal);
            }
        }
        return result;
    }

    boolean order(TowerSlot slot,Destination goal) {
        if(!choices(slot).contains(goal)) return false;
        Team team=teams.get(slot);
        if(!team.claims.contains(goal)) {
            if(!goal.trench().reserve(goal.entry().id(),team.id)) return false;
            team.claims.add(goal);
        }
        team.destination=goal;
        for(Soldier soldier:team.soldiers) applyOrder(team,soldier);
        team.releaseUnusedSections();
        return true;
    }

    private void applyOrder(Team team,Soldier soldier) {
        Destination goal=team.destination;
        if(goal==null||soldier.hp<=0) return;
        var controller=game.getSquads();
        DefenseSlot position=team.routes.get(goal).get(soldier.index);
        if(soldier.squad==null) {
            soldier.squad=controller.deployIndividual(team.id+"-"+soldier.index,goal,position);
            soldier.previous=null;
            soldier.walked=0;
            soldier.readySeconds=0;
        } else if(soldier.squad.canRelocate()&&soldier.squad.getEntry()!=goal.entry()) {
            if(soldier.squad.getTrench()==goal.trench()
                &&goal.trench().connectionBetween(soldier.squad.getEntry(),goal.entry())!=null) {
                controller.relocateIndividual(soldier.squad,goal,position);
            } else {
                controller.recall(soldier.squad.getId());
            }
        }
    }

    List<BattleHud.TroopRow> roster(Tower tower) {
        Team team=teams.get(tower.getSlot());
        if(team==null) return List.of();
        List<BattleHud.TroopRow> rows=new ArrayList<>(TEAM_SIZE);
        for(Soldier soldier:team.soldiers) {
            double progress=soldier.hp==0&&team.replacing==soldier.index
                ?1-team.respawn/team.stats.reinforcementSeconds():0;
            rows.add(new BattleHud.TroopRow(soldier.hp,team.stats.hp(),damage(tower,soldier.index),progress));
        }
        return rows;
    }

    private static int damage(Tower tower,int index) {
        return tower.getDamage()/TEAM_SIZE+(index<tower.getDamage()%TEAM_SIZE?1:0);
    }


    Destination destinationAt(TowerSlot slot,Point2D pointer) {
        if(pointer==null) return null;
        Destination nearest=null;
        double distance=MARKER_RADIUS;
        for(Destination goal:choices(slot)) {
            double next=goal.entry().inside().distanceTo(pointer);
            if(next<distance) {
                nearest=goal;
                distance=next;
            }
        }
        return nearest;
    }

    void drawDestinations(Graphics2D g,TowerSlot slot,Point2D pointer) {
        Destination hovered=destinationAt(slot,pointer);
        g.setStroke(PATH_STROKE);
        for(Destination goal:choices(slot)) {
            Point2D point=goal.entry().inside().getPointAtProgress(.66);
            int x=(int)point.getX(),y=(int)point.getY();
            g.setColor(goal.equals(hovered)?Color.WHITE:ROUTE);
            goal.entry().inside().draw(g);
            if(goal.equals(hovered)) {
                goal.entry().access().draw(g);
                goal.entry().descent().draw(g);
            }
            g.setColor(TAG);
            g.fillOval(x-8,y-8,16,16);
            g.setColor(goal.equals(hovered)?Color.WHITE:ACTIVE);
            g.fillPolygon(new int[]{x,x+5,x,x-5},new int[]{y-5,y,y+5,y},4);
        }
    }


    int alive(TowerSlot slot) {
        Team team=teams.get(slot);
        return team==null?0:team.alive();
    }

    void update(double seconds,double time,Iterable<Tower> towers,List<Enemy> enemies,BiConsumer<Projectile,Point> shoot) {
        var controller=game.getSquads();
        var active=controller.getSquads();
        defenders.clear();
        visibleDefenders.clear();
        for(Team team:teams.values()) {
            for(Soldier soldier:team.soldiers) {
                if(soldier.squad!=null&&!active.contains(soldier.squad)) {
                    soldier.squad=null;
                    soldier.previous=null;
                }
                if(soldier.squad==null&&soldier.hp>0&&soldier.hp<team.stats.hp()&&team.destination==null) {
                    soldier.heal+=seconds*team.stats.recoveryPerSecond();
                    int recovered=(int)soldier.heal;
                    soldier.heal-=recovered;
                    soldier.hp=Math.min(team.stats.hp(),soldier.hp+recovered);
                }
                if(!team.removed) applyOrder(team,soldier);
                if(soldier.squad==null||soldier.hp<=0) continue;
                Squad.UnitPose pose=soldier.squad.pose(0);
                if(pose.phase()==Squad.Phase.GUARD) {
                    var section=soldier.squad.getEntry();
                    soldier.squad.getTrench().occupy(section.id(),team.id);
                }
                soldier.updatePose(pose,seconds);
                if(pose.phase()!=Squad.Phase.WAITING) {
                    var defender=new Defender(soldier,pose,team);
                    boolean covered=soldier.squad.isCovered(pose);
                    if(!covered) defenders.add(defender);
                    if(!covered||game.getMapRenderer().hasBridgeMask()) visibleDefenders.add(defender);
                }
            }
            if(!team.removed) team.replenish(seconds);
            team.releaseUnusedSections();
        }
        teams.values().removeIf(team->team.removed&&team.claims.isEmpty());
        for(Tower tower:towers) {
            if(!tower.getType().isBarracks()) continue;
            Team team=teams.get(tower.getSlot());
            for(Defender defender:defenders) {
                if(defender.team!=team) continue;
                Soldier soldier=defender.soldier;
                soldier.flash=Math.max(0,soldier.flash-seconds);
                soldier.cooldown=Math.max(0,soldier.cooldown-seconds);
                if(defender.pose.phase()!=Squad.Phase.GUARD||soldier.squad.isReturning()) continue;
                Point2D.Double origin=defender.pose.point();
                Enemy target=target(origin,tower.getRange(),enemies);
                if(target==null) continue;
                double aim=BattlefieldArt.aimAngle(target.getX()-origin.x,target.getY()-origin.y);
                double turn=Math.atan2(Math.sin(aim-soldier.angle),Math.cos(aim-soldier.angle));
                soldier.angle+=Math.max(-11*seconds,Math.min(11*seconds,turn));
                soldier.guardHeading=BattlefieldArt.selectGuardHeading(soldier.angle,soldier.guardHeading);
                if(soldier.cooldown>0||soldier.readySeconds<BattlefieldArt.GUARD_READY_SECONDS
                    ||Math.abs(turn)>.14+11*seconds) continue;
                soldier.cooldown=tower.getFireInterval();
                soldier.flash=.105;
                shoot.accept(new Projectile(origin.x,origin.y,target,damage(tower,soldier.index),
                    tower.getType().getProjectileSpeed(),0,tower.getType()),
                    BattlefieldArt.rifleMuzzle(soldier.guardHeading));
            }
        }
        updateAircraft(seconds,time,towers,enemies);
        counterFire(seconds,time,enemies,towers);
        resolveCounterShots(time);
        for(Team team:teams.values()) {
            for(Soldier soldier:team.soldiers) {
                if(soldier.hp>0||soldier.squad==null) continue;
                controller.removeIndividual(soldier.squad);
                soldier.squad=null;
                soldier.heal=0;
            }
            team.releaseUnusedSections();
        }
    }

    private void updateAircraft(double seconds,double time,Iterable<Tower> towers,List<Enemy> enemies) {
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
            for(Tower tower:towers) {
                Point2D point=game.getMapRenderer().getPaintedCenter(tower.getSlot());
                tower.takeDamage(blastDamage(raid.damage,x,y,point));
            }
            for(Defender defender:defenders) {
                double exposure=defender.pose.descent()>.7?.32:.64;
                int damage=blastDamage((int)Math.round(raid.damage*exposure),x,y,defender.pose.point());
                Soldier soldier=defender.soldier;
                soldier.hp=Math.max(0,soldier.hp-damage);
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
        for(Defender defender:defenders) {
            if(defender.soldier.hp>0) addAirTarget(bands,defender.pose.point());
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
            double travel=.11;
            if(tank) {
                Point origin=BattlefieldArt.referenceVehicleMuzzle(enemy.getType(),body,aim.heading);
                travel=Math.max(.14,Point2D.distance(enemy.getX()+origin.x,enemy.getY()+origin.y,
                    target.point().getX(),hitY)/490);
            }
            shots.add(new CounterShot(x,y,hitY,time,travel,tank,target,damage));
            if(vehicle) play(tank?Cue.FIRE_TANK:Cue.FIRE_JEEP);
        }
    }

    private CounterTarget findCounterTarget(Enemy enemy,Iterable<Tower> towers,boolean tank) {
        double maximum=tank?tankRange():enemy.getType().getAttackRange();
        double nearest=maximum*maximum;
        double minimum=tank?TANK_MIN_RANGE*TANK_MIN_RANGE:0;
        CounterTarget target=null;
        for(Defender defender:defenders) {
            if(defender.soldier.hp==0||defender.pose.phase()==Squad.Phase.RETURNING) continue;
            Point2D point=defender.pose.point();
            double distance=counterDistance(enemy,point,tank);
            if(distance>=minimum&&distance<nearest) {
                nearest=distance;
                target=new CounterTarget(null,defender,point);
            }
        }
        if(tank) {
            for(Tower tower:towers) {
                if(tower.getHp()==0) continue;
                Point2D point=game.getMapRenderer().getPaintedCenter(tower.getSlot());
                double distance=counterDistance(enemy,point,tank);
                if(distance>=minimum&&distance<nearest) {
                    nearest=distance;
                    target=new CounterTarget(tower,null,point);
                }
            }
        }
        return target;
    }

    private static double counterDistance(Enemy enemy,Point2D point,boolean elliptical) {
        double dx=point.getX()-enemy.getX(),dy=point.getY()-enemy.getY();
        return elliptical?GroundRange.distanceSquared(dx,dy):dx*dx+dy*dy;
    }

    private void resolveCounterShots(double time) {
        for(CounterShot shot:shots) {
            if(shot.landed||time-shot.time<shot.travel) continue;
            shot.landed=true;
            CounterTarget target=shot.target;
            if(target.tower()!=null) {
                target.tower().takeDamage(shot.damage);
            } else {
                for(Defender defender:defenders) {
                    if(defender.soldier()!=target.defender().soldier()
                        ||defender.pose().point().distanceSq(target.point())>24*24) continue;
                    int damage=defender.pose().descent()>.7?(shot.damage+1)/2:shot.damage;
                    defender.soldier().hp=Math.max(0,defender.soldier().hp-damage);
                    break;
                }
            }
            if(shot.tank) play(Cue.IMPACT_TANK);
        }
        shots.removeIf(shot->time-shot.time>=shot.travel+shot.effectTime());
    }

    private void play(Cue cue) {
        game.getAudioSettings().getPlayback().play(cue);
    }


    private static Enemy target(Point2D origin,double range,List<Enemy> enemies) {
        Enemy front=null;
        for(Enemy enemy:enemies) {
            if(enemy.isDead()||enemy.hasReachedEnd()||!enemy.getType().isInfantry()
                ||origin.distance(enemy.getX(),enemy.getY())>range) continue;
            if(front==null||enemy.getDistanceTraveled()>front.getDistanceTraveled()) front=enemy;
        }
        return front;
    }

    Iterable<Defender> fieldDefenders() { return visibleDefenders; }

    void drawEffects(Graphics2D g,double time) {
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


    private static final class Team {
        private final String id;
        private final Map<Destination,List<DefenseSlot>> routes=new LinkedHashMap<>();
        private CombatBalance.SquadStats stats=CombatBalance.squad(1);
        private final Soldier[] soldiers=new Soldier[TEAM_SIZE];
        private final List<Destination> claims=new ArrayList<>();
        private Destination destination;
        private boolean removed;
        private int replacing=-1;
        private double respawn;

        private Team(String id) {
            this.id=id;
            for(int i=0;i<soldiers.length;i++) soldiers[i]=new Soldier(i,stats.hp());
        }

        private int alive() {
            int count=0;
            for(Soldier soldier:soldiers) if(soldier.hp>0) count++;
            return count;
        }

        private void replenish(double seconds) {
            double remaining=seconds;
            if(replacing<0) startReplacement();
            while(replacing>=0&&remaining>=respawn) {
                remaining-=respawn;
                Soldier soldier=soldiers[replacing];
                soldier.hp=stats.hp();
                soldier.cooldown=.25;
                startReplacement();
            }
            if(replacing>=0) respawn-=remaining;
        }

        private void startReplacement() {
            replacing=-1;
            for(Soldier soldier:soldiers) {
                if(soldier.hp>0) continue;
                replacing=soldier.index;
                break;
            }
            respawn=replacing<0?0:stats.reinforcementSeconds();
        }

        private void releaseUnusedSections() {
            claims.removeIf(goal->{
                if(goal.equals(destination)) return false;
                for(Soldier soldier:soldiers) {
                    if(soldier.squad!=null
                        &&soldier.squad.getTrench()==goal.trench()&&(soldier.squad.getEntry()==goal.entry()
                        ||soldier.squad.getTransferDestination()==goal.entry())) return false;
                }
                goal.trench().release(goal.entry().id(),id);
                return true;
            });
        }
    }


    private static final class Soldier {
        private final int index;
        private int hp;
        private double cooldown,flash,heal,angle=-Math.PI/4,guardHeading,readySeconds,walked;
        private Squad squad;
        private Point2D.Double previous;

        private Soldier(int i,int hp) {
            index=i;
            this.hp=hp;
            cooldown=i*.12;
        }

        private void updatePose(Squad.UnitPose pose,double seconds) {
            Point2D.Double point=pose.point();
            if(pose.phase()==Squad.Phase.GUARD) {
                if(readySeconds==0) guardHeading=BattlefieldArt.selectGuardHeading(angle,Double.NaN);
                readySeconds=Math.min(BattlefieldArt.GUARD_READY_SECONDS,readySeconds+seconds);
            } else {
                readySeconds=0;
                flash=0;
                if(previous!=null&&previous.distanceSq(point)>.0025) {
                    walked+=previous.distance(point);
                    angle=BattlefieldArt.aimAngle(point.x-previous.x,point.y-previous.y);
                }
            }
            previous=point;
        }
    }
}
