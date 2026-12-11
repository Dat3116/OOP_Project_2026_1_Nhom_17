package map.maps;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import map.AmbientScene;
import map.GameMap;
import map.Path;
import map.TowerSlot;

/** Waypoints and measured platform centers in the 1672 × 941 source paintings. */
public final class PaintedBattlefields extends GameMap {
    private static final double SCALE=HEIGHT/941.0;
    private static final double LEFT=(WIDTH-1672*SCALE)/2;

    private PaintedBattlefields(String id,AmbientScene scene,List<Path> roads,List<TowerSlot> slots) {
        super(id,scene,roads,slots,List.of(),null);
    }

    public static GameMap easy() {
        return new PaintedBattlefields("easy",AmbientScene.EASY,List.of(road(
            -16,864,54,837,133,804,214,768,299,731,382,711,460,713,547,729,636,742,721,745,
            808,735,879,711,937,667,954,634,939,607,902,581,846,562,777,548,702,539,626,534,
            544,526,475,513,411,491,360,465,327,432,323,399,346,365,383,335,436,310,500,298,
            573,295,648,303,728,322,809,345,885,369,961,392,1044,403,1120,406,1203,397,
            1270,374,1315,340,1344,294,1366,250,1377,227)),
            slots(46,250,286,640,222,888,278,1148,314,585,386,270,530,967,507,1390,460,519,615,771,655,477,796));
    }

    public static GameMap hard() {
        return hardTerrain("hard",AmbientScene.HARD);
    }

    public static GameMap winter() {
        return hardTerrain("winter",AmbientScene.WINTER);
    }

    private static GameMap hardTerrain(String id,AmbientScene scene) {
        Path lowerJoin=road(930,576,976,563,1012,542,1040,489,1072,459,1101,443,1137,441,1189,452,1216,465);
        Path base=road(1216,465,1243,476,1300,492,1359,487,1413,466,1431,444);
        return new PaintedBattlefields(id,scene,List.of(
            join(road(-16,167,59,179,137,200,218,206,304,208,389,225,470,264,551,290,635,299,
                720,285,809,248,903,224,995,210,1066,218,1122,246,1165,287,1187,338,
                1175,382,1167,419,1178,445,1216,465),base),
            join(road(-16,404,68,426,155,439,245,441,337,431,423,414,481,424,531,446,
                565,482,584,529,616,558,670,574,739,578,809,579,884,581,930,576),lowerJoin,base),
            join(road(-16,653,62,665,149,683,231,679,314,660,391,660,464,681,534,708,
                608,733,682,738,752,728,810,709,851,674,870,630,889,597,930,576),lowerJoin,base)),
            slots(44,417,163,635,241,809,183,1029,271,1166,201,1270,400,962,432,1172,508,1397,563,714,514,463,489,446,355,359,606,705,651,388,744,779,789));
    }

    public static GameMap custom() {
        Path base=road(1047,750,1084,770,1126,789,1197,798,1257,788,1295,761,1326,718,
            1375,681,1421,643,1450,603,1460,562,1443,529,1406,502,1353,483,1294,466,
            1248,440,1230,400,1244,365,1274,336,1323,309,1371,282,1418,248,1460,219,1505,193);
        return new PaintedBattlefields("custom",AmbientScene.CUSTOM,List.of(
            join(road(-16,143,77,152,155,180,216,217,270,258,322,276,392,279,469,264,
                548,240,627,226,708,222,788,229,845,249,880,277,885,307,863,340,821,373,
                761,402,717,431,700,458,716,482,750,503,798,514,852,520,887,521,930,522,
                977,528,1019,552,1051,581,1085,617,1107,653,1097,689,1062,717,1045,733,1047,750),base),
            join(road(-16,553,67,549,142,532,218,501,290,486,371,492,447,515,501,546,
                528,584,521,622,490,656,433,678,359,685,304,701,274,730,272,765,297,795,
                348,819,423,832,504,834,585,824,657,807,714,776,762,745,817,729,885,721,
                948,720,1005,734,1047,750),base)),
            slots(34,285,181,469,219,833,160,965,205,1247,169,1317,240,1440,327,1168,347,992,297,651,279,736,349,288,319,402,446,125,486,268,546,648,513,794,452,912,414,1153,442,1355,404,1450,462,1575,587,1345,577,1105,532,794,576,1002,650,651,685,414,625,207,739,429,774,856,766,1214,735,1403,743,1131,845,696,858));
    }

    private static List<TowerSlot> slots(int radius,int... xy) {
        List<TowerSlot> slots=new ArrayList<>();
        for(int i=0;i<xy.length;i+=2)
            slots.add(new TowerSlot("T"+(i/2+1),LEFT+xy[i]*SCALE,xy[i+1]*SCALE,radius*SCALE,false));
        return slots;
    }

    private static Path road(double... xy) {
        for(int i=0;i<xy.length;i+=2) {
            xy[i]=LEFT+xy[i]*SCALE;
            xy[i+1]*=SCALE;
        }
        return Path.smooth(xy);
    }

    private static Path join(Path... segments) {
        List<Point2D.Double> points=new ArrayList<>();
        for(Path segment:segments) points.addAll(segment.getWaypoints());
        return new Path(points);
    }
}
