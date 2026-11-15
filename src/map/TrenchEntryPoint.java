package map;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

public record TrenchEntryPoint(String id,String sourceId,Path access,Path descent,Path inside) {

    public TrenchEntryPoint {
        if(access.getEnd().distance(descent.getStart())>0.001
            ||descent.getEnd().distance(inside.getStart())>0.001)
            throw new IllegalArgumentException("Disconnected route "+id);
    }

    public List<DefenseSlot> defenseSlots() { return defenseSlots(4); }

    public List<DefenseSlot> defenseSlots(int size) {
        if(size<3||size>5) return List.of();
        List<Point2D.Double> points=inside.getWaypoints();
        double[] distances=new double[points.size()];
        for(int i=1;i<points.size();i++)
            distances[i]=distances[i-1]+points.get(i-1).distance(points.get(i));
        double first=distances[1],last=inside.getLength();
        List<DefenseSlot> slots=new ArrayList<>();
        for(int i=0;i<size;i++) {
            double distance=size==4&&points.size()==5?distances[4-i]:last-i*(last-first)/(size-1);
            Point2D.Double point=inside.getPointAtDistance(distance);
            slots.add(new DefenseSlot(id+"-"+(i+1),point.x,point.y,distance));
        }
        return List.copyOf(slots);
    }
}
