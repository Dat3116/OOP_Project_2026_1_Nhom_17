package map;

import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.awt.geom.Point2D;
import java.awt.Shape;
import java.awt.geom.Path2D;

public final class Trench {
    public enum State { AVAILABLE,RESERVED,OCCUPIED }
    private final String id;
    private final List<TrenchEntryPoint> entries;
    private final List<Path> connections;
    private final Shape coveredArea;
    private record Claim(String squadId,State state) {}
    private final Map<String,Claim> claims=new HashMap<>();

    public Trench(String id,List<TrenchEntryPoint> entries) {
        this(id,entries,List.of(),null);
    }

    public Trench(String id,List<TrenchEntryPoint> entries,List<Path> connections,Shape coveredArea) {
        this.id=id;
        this.connections=List.copyOf(connections);
        this.coveredArea=coveredArea==null?null:new Path2D.Double(coveredArea);
        this.entries=List.copyOf(entries);
    }

    public List<Path> getConnections() { return connections; }

    public Path connectionBetween(TrenchEntryPoint from,TrenchEntryPoint to) {
        Point2D start=from.inside().getStart(),end=to.inside().getStart();
        for(Path path:connections) {
            List<Point2D.Double> points=oriented(path,start);
            if(!points.isEmpty()&&points.get(points.size()-1).distance(end)<0.01) return new Path(points);
        }
        for(Path first:connections) {
            List<Point2D.Double> points=oriented(first,start);
            if(points.isEmpty()) continue;
            Point2D middle=points.get(points.size()-1);
            for(Path second:connections) {
                if(first==second) continue;
                List<Point2D.Double> next=oriented(second,middle);
                if(!next.isEmpty()&&next.get(next.size()-1).distance(end)<0.01) {
                    points.addAll(next);
                    return new Path(points);
                }
            }
        }
        return null;
    }

    private List<Point2D.Double> oriented(Path path,Point2D start) {
        List<Point2D.Double> points=new ArrayList<>(path.getWaypoints());
        if(path.getStart().distance(start)<0.01) return points;
        if(path.getEnd().distance(start)>=0.01) return List.of();
        Collections.reverse(points);
        return points;
    }

    public boolean isCovered(Point2D point) {
        return coveredArea!=null&&coveredArea.contains(point);
    }

    public String getId() { return id; }
    public List<TrenchEntryPoint> getEntries() { return entries; }
    public State getState(String section) {
        Claim claim=claims.get(section);
        return claim==null?State.AVAILABLE:claim.state();
    }

    public boolean reserve(String section,String owner) {
        if(owner==null||claims.containsKey(section)||entries.stream().noneMatch(entry->entry.id().equals(section)))
            return false;
        claims.put(section,new Claim(owner,State.RESERVED));
        return true;
    }

    public void occupy(String section,String owner) {
        Claim claim=claims.get(section);
        if(claim!=null&&claim.squadId().equals(owner))
            claims.put(section,new Claim(owner,State.OCCUPIED));
    }

    public void release(String section,String owner) {
        Claim claim=claims.get(section);
        if(claim!=null&&claim.squadId().equals(owner)) claims.remove(section);
    }

    public void releaseAll(String owner) {
        claims.values().removeIf(claim->claim.squadId().equals(owner));
    }
}
