package map.maps;

import java.awt.geom.Point2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import map.*;

public final class DienBienPhuMap extends GameMap {
    public DienBienPhuMap() {
        super("dien-bien","/resources/map.png", roads(),slots(),trenches());
    }

    private static List<Path> roads() {
        // Trace the middle of the road in the 1672 × 941 background painting.
        double[] shared={
            570,607,611,612,672,622,735,636,794,650,839,668,875,693,
            905,726,936,757,978,778,1028,790,1086,798,1150,800,1210,793,
            1265,780,1315,760,1357,733,1387,704,1401,673,1392,644,
            1374,615,1345,589,1305,559,1262,527,1228,497,1207,471,1201,447,
            1216,422,1245,395,1285,366,1325,337,1357,305,1374,277,1379,256,
            1368,232,1355,209
        };
        return List.of(
            road(shared,0,304,88,294,173,283,259,276,345,271,429,270,503,271,
                570,277,627,290,674,310,705,339,714,363,704,388,680,410,644,433,
                596,455,553,476,519,499,503,522,503,546,514,568,541,591),
            road(shared,0,739,79,749,157,756,225,757,279,749,326,734,
                373,707,413,676,454,649,493,628,530,613)
        );
    }

    private static Path road(double[] shared,double... entrance) {
        // Smooth the branch and the common road in one pass so the merge has no hard corner.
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

    private static Path join(Path first,Path second) {
        List<Point2D.Double> points=new ArrayList<>(first.getWaypoints());
        points.addAll(second.getWaypoints());
        return new Path(points);
    }

    private static List<TowerSlot> slots() {
        return List.of(slot("A",875,280,true),slot("B",943,423,true),slot("C",790,837,true),
            slot("T01",602,362,false),slot("T02",1175,312,false),slot("T03",1350,421,false),
            slot("T04",1469,516,false),slot("T05",1080,585,false),slot("T06",669,539,false),
            slot("T07",439,566,false),slot("T08",210,684,false),slot("T09",578,712,false),
            slot("D",1534,724,true));
    }

    private static TowerSlot slot(String id,double x,double y,boolean barracks) {
        Point2D.Double p=point(x,y);
        return new TowerSlot(id,p.x,p.y,36,barracks);
    }

    private static List<Trench> trenches() {
        Path lowerLeft=sketch(1030,955,1022,945,966,920,892,893,821,878);
        Path lowerRight=sketch(1155,1072,1218,1106,1295,1116,1375,1123,1450,1118);
        return List.of(upperTrench(),
            new Trench("H4",List.of(
                entry("E4","C",sketch(968,1049,981,1006,1004,978),
                    sketch(1004,978,1030,955),lowerLeft),
                entry("E5","C",sketch(968,1049,1009,1068,1068,1073,1117,1069),
                    sketch(1117,1069,1155,1072),lowerRight),
                entry("E5","D",sketch(1878,908,1849,948,1801,1003,1754,1034,1710,1060,1643,1090,1570,1108),
                    sketch(1570,1108,1530,1114,1490,1115),
                    sketch(1490,1115,1450,1118,1375,1123,1295,1116,1218,1106))),
                List.of(sketch(1030,955,1050,989,1090,1028,1155,1072)),null));
    }

    private static Trench upperTrench() {
        Path e1=sketch(960,417,951,408,938,399,922,389,905,375);
        Path e2=sketch(975,541,964,563,950,582,932,597,911,611);
        Path e3=sketch(1352,574,1343,592,1336,618,1333,645,1341,657,1356,670);

        Path northLip=sketch(1014,393,1003,402,990,411,978,416,960,417);
        Path junctionToSouth=sketch(982,526,975,541);
        Path southLip=join(sketch(1064,533,1040,530,1016,529,991,530,982,526),junctionToSouth);
        Path eastShared=sketch(1351,560,1352,574);
        Path eastLip=join(sketch(1336,548,1345,552,1351,560),eastShared);

        Path northToJunction=sketch(960,417,966,430,973,445,979,464,984,476,
            990,488,990,500,986,513,982,526);
        Path eastBank=join(sketch(1083,472,1111,472,1140,474,1170,474,1198,478,
            1223,484,1250,491,1275,499,1292,508,1311,516,1329,525,1344,535,1353,545,1351,560),eastShared);
        Path junctionToEast=join(sketch(982,526,989,516,1001,503,1017,495,1037,484,1058,478,1083,472),eastBank);
        Path northToEast=join(sketch(960,417,969,435,981,451,998,460,1020,466,
            1044,468,1065,472,1083,472),eastBank);
        Path2D.Double bridgeCover=sketch(943,456,983,438,1030,451,1071,473,
            1054,493,1023,501,969,492,943,480).toShape();
        bridgeCover.closePath();
        return new Trench("H1",List.of(
            entry("E1","A",sketch(1071,368,1049,374,1032,381,1014,393),northLip,e1),
            entry("E1","B",sketch(1155,542,1135,530,1121,515,1106,501,1090,488,
                1070,480,1053,473,1040,461,1035,446,1035,425,1029,411,1020,396,1014,393),northLip,e1),
            entry("E2","A",sketch(1071,368,1064,382,1049,396,1037,412,1025,430,
                1026,448,1030,465,1038,482,1053,492,1062,507,1065,521,1064,533),southLip,e2),
            entry("E2","B",sketch(1155,542,1124,542,1106,537,1087,535,1064,533),southLip,e2),
            entry("E3","B",sketch(1155,542,1186,544,1220,544,1249,540,1280,540,1310,543,1336,548),eastLip,e3)),
            List.of(northToJunction,junctionToSouth,junctionToEast,northToEast),bridgeCover);
    }

    private static Point2D.Double sketchPoint(double x,double y) {
        return point(x*1672/2048,(y-25)*941/1152);
    }

    private static Path sketch(double... xy) {
        List<Point2D.Double> points=new ArrayList<>();
        for(int i=0;i<xy.length;i+=2) points.add(sketchPoint(xy[i],xy[i+1]));
        return new Path(points);
    }

    private static TrenchEntryPoint entry(String id,String source,Path access,Path descent,Path inside) {
        return new TrenchEntryPoint(id,source,access,descent,inside);
    }

    private static Point2D.Double point(double x,double y) {
        double scale=720.0/941;
        return new Point2D.Double((1280-1672*scale)/2+x*scale,y*scale);
    }

}
