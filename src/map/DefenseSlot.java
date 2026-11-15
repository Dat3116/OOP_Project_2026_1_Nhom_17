package map;

import java.awt.geom.Point2D;

public record DefenseSlot(String id,double x,double y,double distance) {
    public Point2D.Double position() { return new Point2D.Double(x,y); }
}
