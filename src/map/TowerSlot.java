package map;

import java.awt.geom.Point2D;

public final class TowerSlot {
    private final String id;
    private final double x,y,radius;
    private final boolean barracks;
    private boolean occupied;

    public TowerSlot(String id,double x,double y,double radius,boolean barracks) {
        if(id==null||id.trim().isEmpty()||!Double.isFinite(x)||!Double.isFinite(y)
            ||!Double.isFinite(radius)||radius<=0) throw new IllegalArgumentException("Invalid slot");
        this.id=id;
        this.x=x;
        this.y=y;
        this.radius=radius;
        this.barracks=barracks;
    }

    public String getId() { return id; }
    public Point2D.Double getPosition() { return new Point2D.Double(x,y); }
    public double getRadius() { return radius; }
    public boolean canBuildBarracks() { return barracks; }
    public boolean isOccupied() { return occupied; }
    public boolean contains(Point2D point) { return point!=null&&Math.pow((point.getX()-x)/radius,2)+Math.pow((point.getY()-y)/(radius*0.62),2)<=1; }
    public boolean occupy() {
        if(occupied) return false;
        occupied=true;
        return true;
    }
    public void release() { occupied=false; }
}
