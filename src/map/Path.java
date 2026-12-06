package map;

import java.awt.geom.FlatteningPathIterator;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

public final class Path {
    private final List<Point2D.Double> points=new ArrayList<>();
    private final double[] distances;
    private final double[] headings;
    private final double length;
    private final Path2D.Double shape=new Path2D.Double();

    public Path(List<Point2D.Double> waypoints) {
        if(waypoints==null||waypoints.size()<2) throw new IllegalArgumentException("Need at least two points");
        for(Point2D.Double point:waypoints) {
            if(point==null||!Double.isFinite(point.x)||!Double.isFinite(point.y))
                throw new IllegalArgumentException("Invalid point");
            if(points.isEmpty()||points.get(points.size()-1).distance(point)>0.000001)
                points.add(new Point2D.Double(point.x,point.y));
        }
        if(points.size()<2) throw new IllegalArgumentException("Path must have positive length");
        distances=new double[points.size()];
        headings=new double[points.size()];
        for(int i=1;i<points.size();i++) {
            Point2D.Double start=points.get(i-1),end=points.get(i);
            distances[i]=distances[i-1]+start.distance(end);
            headings[i]=Math.atan2(end.y-start.y,end.x-start.x);
        }
        length=distances[distances.length-1];
        shape.moveTo(points.get(0).x,points.get(0).y);
        for(int i=1;i<points.size();i++) shape.lineTo(points.get(i).x,points.get(i).y);
    }

    public static Path smooth(double... xy) {
        if(xy.length<4||xy.length%2!=0) throw new IllegalArgumentException("Need x,y pairs");
        for(double value:xy) if(!Double.isFinite(value)) throw new IllegalArgumentException("Invalid coordinate");
        Path2D.Double curve=new Path2D.Double();
        curve.moveTo(xy[0],xy[1]);
        double startHeading=headingAt(xy,0);
        for(int i=0;i<xy.length-2;i+=2) {
            double x=xy[i],y=xy[i+1],endX=xy[i+2],endY=xy[i+3];
            double endHeading=headingAt(xy,i+2);
            double handle=Math.hypot(endX-x,endY-y)/3;
            curve.curveTo(x+handle*Math.cos(startHeading),y+handle*Math.sin(startHeading),
                endX-handle*Math.cos(endHeading),endY-handle*Math.sin(endHeading),endX,endY);
            startHeading=endHeading;
        }
        FlatteningPathIterator iterator=new FlatteningPathIterator(curve.getPathIterator(null),0.2);
        List<Point2D.Double> samples=new ArrayList<>();
        double[] values=new double[6];
        while(!iterator.isDone()) {
            int type=iterator.currentSegment(values);
            if(type==PathIterator.SEG_MOVETO||type==PathIterator.SEG_LINETO)
                samples.add(new Point2D.Double(values[0],values[1]));
            iterator.next();
        }
        return new Path(samples);
    }

    private static double headingAt(double[] xy,int i) {
        int before=Math.max(0,i-2),after=Math.min(xy.length-2,i+2);
        if(i==before) return Math.atan2(xy[after+1]-xy[i+1],xy[after]-xy[i]);
        double incoming=Math.atan2(xy[i+1]-xy[before+1],xy[i]-xy[before]);
        if(i==after) return incoming;
        double outgoing=Math.atan2(xy[after+1]-xy[i+1],xy[after]-xy[i]);
        return incoming+Math.IEEEremainder(outgoing-incoming,2*Math.PI)/2;
    }

    public double getLength() { return length; }
    public Point2D.Double getStart() { return copy(points.get(0)); }
    public Point2D.Double getEnd() { return copy(points.get(points.size()-1)); }

    public Point2D.Double getPointAtProgress(double progress) {
        if(!Double.isFinite(progress)) throw new IllegalArgumentException("Invalid progress");
        return getPointAtDistance(Math.max(0,Math.min(1,progress))*length);
    }

    public Point2D.Double getPointAtDistance(double distance) {
        if(!Double.isFinite(distance)) throw new IllegalArgumentException("Invalid distance");
        if(distance<=0) return getStart();
        if(distance>=length) return getEnd();
        int i=segmentAt(distance);
        double ratio=(distance-distances[i-1])/(distances[i]-distances[i-1]);
        Point2D.Double a=points.get(i-1),b=points.get(i);
        return new Point2D.Double(a.x+(b.x-a.x)*ratio,a.y+(b.y-a.y)*ratio);
    }

    private int segmentAt(double distance) {
        int low=1,high=distances.length-1;
        while(low<high) {
            int middle=(low+high)/2;
            if(distances[middle]<distance) low=middle+1;
            else high=middle;
        }
        return low;
    }

    public double getDirectionAtDistance(double distance) {
        Point2D.Double before=getPointAtDistance(distance-5),after=getPointAtDistance(distance+5);
        return Math.atan2(after.y-before.y,after.x-before.x);
    }

    public void draw(java.awt.Graphics2D graphics) { graphics.draw(shape); }

    /** Heading from the current position toward the next waypoint. */
    public double getForwardHeading(double distance) {
        int segment=segmentAt(distance);
        if(segment<headings.length-1&&distances[segment]==distance) segment++;
        return headings[segment];
    }

    public double distanceTo(Point2D point) {
        double best=Double.MAX_VALUE;
        for(int i=1;i<points.size();i++) {
            Point2D.Double a=points.get(i-1),b=points.get(i);
            best=Math.min(best,java.awt.geom.Line2D.ptSegDist(a.x,a.y,b.x,b.y,point.getX(),point.getY()));
        }
        return best;
    }

    public List<Point2D.Double> getWaypoints() {
        List<Point2D.Double> result=new ArrayList<>();
        for(Point2D.Double point:points) result.add(copy(point));
        return java.util.Collections.unmodifiableList(result);
    }

    public Path2D.Double toShape() {
        return (Path2D.Double)shape.clone();
    }

    private Point2D.Double copy(Point2D.Double point) { return new Point2D.Double(point.x,point.y); }
}
