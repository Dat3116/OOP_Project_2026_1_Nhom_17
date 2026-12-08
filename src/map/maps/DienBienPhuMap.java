package map.maps;

import java.awt.geom.Point2D;
import java.util.List;
import map.*;

public final class DienBienPhuMap extends GameMap {
    public DienBienPhuMap() {
        super("dien-bien","/resources/maps/map.png", roads(),slots());
    }

    private static List<Path> roads() {
        // Midpoints measured across the dirt road in the 1672 × 941 background painting.
        double[] shared={
            575,607,621,615,668,624,716,629,763,639,803,647,843,657,881,678,
            911,707,935,738,963,763,1006,783,1053,794,1101,799,1149,802,1197,800,
            1246,795,1294,782,1339,760,1370,732,1393,697,1399,675,1396,657,
            1374,624,1346,597,1315,573,1281,551,1247,529,1216,501,1200,470,1209,437,
            1236,409,1267,384,1302,364,1337,342,1364,310,1377,269,1370,239,1355,209
        };
        return List.of(
            road(shared,0,307,84,299,175,289,260,280,349,272,431,269,509,269,
                571,275,626,288,669,306,701,329,717,361,702,395,667,419,
                621,445,572,469,537,490,515,512,506,539,514,564,538,586),
            road(shared,0,738,79,747,156,755,224,756,282,749,326,740,
                372,720,411,690,448,662,485,638,515,623,542,615)
        );
    }

    private static Path road(double[] shared,double... entrance) {
        // Smooth the branch an
        // d the common road in one pass so the merge has no hard corner.
        double[] coordinates=new double[entrance.length+shared.length];
        System.arraycopy(entrance,0,coordinates,0,entrance.length);
        System.arraycopy(shared,0,coordinates,entrance.length,shared.length);
        for(int i=0;i<coordinates.length;i+=2) {
            Point2D.Double waypoint=point(coordinates[i],coordinates[i+1]);
            coordinates[i]=waypoint.x;
            coordinates[i+1]=waypoint.y;
        }
        return Path.smooth(coordinates);
    }

    private static List<TowerSlot> slots() {
        return List.of(slot("A",875,280),slot("B",943,423),slot("C",790,837),
            slot("T01",602,362),slot("T02",1175,312),slot("T03",1350,421),
            slot("T04",1469,516),slot("T05",1080,585),slot("T06",669,539),
            slot("T07",439,566),slot("T08",210,684),slot("T09",578,712),
            slot("D",1534,724));
    }

    private static TowerSlot slot(String id,double x,double y) {
        Point2D.Double p=point(x,y);
        return new TowerSlot(id,p.x,p.y,36);
    }

    private static Point2D.Double point(double x,double y) {
        double scale=720.0/941;
        return new Point2D.Double((1280-1672*scale)/2+x*scale,y*scale);
    }

}
