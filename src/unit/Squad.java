package unit;

import java.awt.geom.Point2D;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import map.Path;
import map.DefenseSlot;
import map.Trench;
import map.TrenchEntryPoint;

public final class Squad {
    public enum Phase { WAITING,APPROACH,DESCENDING,INSIDE,RELOCATING,RETURNING,GUARD }
    public record UnitPose(int index,Phase phase,Point2D.Double point,double descent,double idleOffset) {}

    private static final double WALK_SPEED=100,LIP_SPEED=48,SPAWN_DELAY=0.90,SLOW_DISTANCE=18;
    private final String id;
    private final Trench trench;
    private final boolean ownsSection;
    private TrenchEntryPoint entry;
    private TrenchEntryPoint target;
    private List<DefenseSlot> targetSlots;
    private final List<Path> transferPaths=new ArrayList<>();
    private double transferTime;
    private boolean stationed;
    private boolean recallRequested,returning;
    private double returnTime;
    private double[] returnStart;
    private TrenchEntryPoint departure;
    private double departureTime;
    private List<DefenseSlot> slots;
    private double elapsed;
    private double settledAt;
    private double approachDuration,descentDuration;

    Squad(String id,Trench trench,TrenchEntryPoint entry,List<DefenseSlot> slots) {
        this(id,trench,entry,slots,true);
    }

    Squad(String id,Trench trench,TrenchEntryPoint entry,List<DefenseSlot> slots,boolean ownsSection) {
        this.id=id;
        this.trench=trench;
        this.entry=entry;
        this.slots=List.copyOf(slots);
        this.ownsSection=ownsSection;
        cacheDurations();
    }

    public String getId() { return id; }
    public String getSourceId() { return entry.sourceId(); }
    public Trench getTrench() { return trench; }
    public TrenchEntryPoint getEntry() { return entry; }
    public TrenchEntryPoint getTransferDestination() { return target; }
    public List<DefenseSlot> getSlots() { return slots; }
    boolean ownsSection() { return ownsSection; }

    public boolean isMoving() { return target!=null; }
    public boolean canRelocate() { return stationed&&!isMoving()&&!recallRequested; }
    public List<Path> debugRoute() {
        if(isMoving()) return List.of(transferPaths.get(0));
        return List.of(entry.access(),entry.descent(),entry.inside());
    }

    public boolean isCovered(UnitPose pose) {
        return pose.phase()==Phase.RELOCATING&&trench.isCovered(pose.point());
    }

    public boolean isReturning() { return recallRequested; }

    boolean isLeaving(TrenchEntryPoint section) {
        return departure!=null&&departure.id().equals(section.id());
    }

    void requestRecall() {
        recallRequested=true;
        if(!isMoving()) startReturn();
    }

    private void startReturn() {
        returning=true;
        departure=entry;
        departureTime=0;
        returnTime=0;
        returnStart=new double[slots.size()];
        for(int i=0;i<slots.size();i++) {
            double arrival=approachTime()+descentTime()+slots.get(i).distance()/WALK_SPEED;
            returnStart[i]=stationed?arrival:Math.min(arrival,elapsed-i*SPAWN_DELAY);
        }
    }

    private void cacheDurations() {
        double length=entry.access().getLength(),slow=Math.min(SLOW_DISTANCE,length);
        approachDuration=(length-slow)/WALK_SPEED+2*slow/(WALK_SPEED+LIP_SPEED);
        descentDuration=2*entry.descent().getLength()/(LIP_SPEED+WALK_SPEED);
    }

    private double approachTime() { return approachDuration; }
    private double descentTime() { return descentDuration; }

    boolean hasReturned() {
        if(!returning) return false;
        for(double start:returnStart) if(start>returnTime) return false;
        return true;
    }

    void releaseDepartureAfter(double seconds,double delay) {
        if(!ownsSection||departure==null) return;
        departureTime+=seconds;
        if(departureTime+1e-9>=delay) {
            trench.release(departure.id(),id);
            departure=null;
        }
    }

    void relocate(TrenchEntryPoint destination) {
        List<DefenseSlot> next=new ArrayList<>(destination.defenseSlots(slots.size()));
        if(slots.get(0).distance()>slots.get(slots.size()-1).distance()) Collections.reverse(next);
        relocate(destination,next);
    }

    void relocate(TrenchEntryPoint destination,List<DefenseSlot> next) {
        List<Point2D.Double> bridge=trench.connectionBetween(entry,destination).getWaypoints();

        transferPaths.clear();
        for(int i=0;i<slots.size();i++) {
            List<Point2D.Double> points=fromEntrance(entry.inside(),slots.get(i));
            Collections.reverse(points);
            points.addAll(bridge);
            points.addAll(fromEntrance(destination.inside(),next.get(i)));
            transferPaths.add(new Path(points));
        }
        targetSlots=List.copyOf(next);
        departure=entry;
        departureTime=0;
        target=destination;
        transferTime=0;
    }

    private List<Point2D.Double> fromEntrance(Path path,DefenseSlot slot) {
        List<Point2D.Double> result=new ArrayList<>();
        Point2D.Double previous=null;
        double distance=0;
        for(Point2D.Double point:path.getWaypoints()) {
            if(previous!=null) distance+=previous.distance(point);
            if(distance>=slot.distance()) break;
            result.add(point);
            previous=point;
        }
        result.add(slot.position());
        return result;
    }

    void update(double seconds) {
        if(returning) { returnTime+=seconds; return; }
        elapsed+=seconds;
        if(isMoving()) {
            transferTime+=seconds;
            if(transferPaths.stream().allMatch(path->path.getLength()<=transferTime*WALK_SPEED)) {
                if(ownsSection) {
                    trench.occupy(target.id(),id);
                    trench.release(entry.id(),id);
                }
                entry=target;
                slots=targetSlots;
                cacheDurations();
                settledAt=elapsed;
                target=null;
                targetSlots=null;
                transferPaths.clear();
                if(recallRequested) startReturn();
            }
        } else if(!stationed&&pose(slots.size()-1).phase()==Phase.GUARD) {
            stationed=true;
            settledAt=elapsed;
            if(ownsSection) trench.occupy(entry.id(),id);
        }
    }

    public UnitPose pose(int index) {
        DefenseSlot slot=slots.get(index);
        if(returning) {
            UnitPose pose=deploymentPose(index,slot,returnStart[index]-returnTime);
            return pose.phase()==Phase.WAITING?pose:
                new UnitPose(index,Phase.RETURNING,pose.point(),pose.descent(),0);
        }
        if(isMoving()) {
            Path path=transferPaths.get(index);
            return new UnitPose(index,Phase.RELOCATING,path.getPointAtDistance(transferTime*WALK_SPEED),1,0);
        }
        if(stationed) return guard(index,slot);
        return deploymentPose(index,slot,elapsed-index*SPAWN_DELAY);
    }

    public UnitPose reinforcementPose(int index,double secondsSinceLeaving) {
        return deploymentPose(index,slots.get(index),secondsSinceLeaving);
    }

    private UnitPose deploymentPose(int index,DefenseSlot slot,double time) {
        if(time<0) return new UnitPose(index,Phase.WAITING,entry.access().getStart(),0,0);
        double length=entry.access().getLength();
        double slowDistance=Math.min(SLOW_DISTANCE,length);
        double fastTime=(length-slowDistance)/WALK_SPEED;
        double slowTime=2*slowDistance/(WALK_SPEED+LIP_SPEED);
        if(time<fastTime)
            return new UnitPose(index,Phase.APPROACH,entry.access().getPointAtDistance(time*WALK_SPEED),0,0);
        time-=fastTime;
        if(time<slowTime) {
            double distance=length-slowDistance+WALK_SPEED*time-(WALK_SPEED-LIP_SPEED)*time*time/(2*slowTime);
            return new UnitPose(index,Phase.APPROACH,entry.access().getPointAtDistance(distance),0,0);
        }
        time-=slowTime;
        double duration=descentTime();
        if(time<duration) {
            double ratio=time/duration;
            double progress=(LIP_SPEED*ratio+(WALK_SPEED-LIP_SPEED)*ratio*ratio/2)
                /((LIP_SPEED+WALK_SPEED)/2);
            return new UnitPose(index,Phase.DESCENDING,entry.descent().getPointAtProgress(progress),progress,0);
        }
        time-=duration;
        double distance=time*WALK_SPEED;
        if(distance<slot.distance())
            return new UnitPose(index,Phase.INSIDE,entry.inside().getPointAtDistance(distance),1,0);
        return guard(index,slot);
    }

    private UnitPose guard(int index,DefenseSlot slot) {
        double arrived=stationed?elapsed-settledAt:
            elapsed-index*SPAWN_DELAY-approachDuration-descentDuration-slot.distance()/WALK_SPEED;
        double fade=Math.max(0,Math.min(1,arrived/0.35));
        return new UnitPose(index,Phase.GUARD,slot.position(),1,Math.sin(elapsed*2.3+index*1.8)*1.2*fade);
    }
}
