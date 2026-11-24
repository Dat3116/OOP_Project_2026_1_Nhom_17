package map;
import java.awt.geom.Point2D;
import java.util.ArrayList;

public class GamePath {

    private ArrayList<Point2D.Double> points;

    public GamePath() {
        points = new ArrayList<>();

        // start
        points.add(new Point2D.Double(0, 280));

        // middle
        points.add(new Point2D.Double(200, 270));
        points.add(new Point2D.Double(400, 270));
        points.add(new Point2D.Double(600, 350));
        points.add(new Point2D.Double(500, 500));
        points.add(new Point2D.Double(700, 600));

        // end
        points.add(new Point2D.Double(950, 400));
    }

    public ArrayList<Point2D.Double> getPoints() {
        ArrayList<Point2D.Double> copy = new ArrayList<>();
        for (Point2D.Double point : points) {
            copy.add(new Point2D.Double(point.x, point.y));
        }
        return copy;
    }
}

