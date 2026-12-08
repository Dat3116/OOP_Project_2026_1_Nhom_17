package render;

import entities.EnemyType;
import entities.TowerType;

/** Light sockets measured on the prepared directional cells, relative to the painted ground anchor. */
final class ModelLights {
    // Visible lens centers only. The Jeep registration already includes its per-frame floor offset.
    private static final int[][] JEEP={
        {33,-15},{25,-12,32,-17},{24,-12,31,-17},{20,-13,29,-17},
        {10,-10,25,-15},{5,-11,20,-14},{-9,-9,10,-9},{-12,-12,7,-10},
        {-27,-10,-8,-9},{-16,-11},{-33,-16,-25,-12},{-33,-16},
        {-33,-15},{-31,-15},{-29,-18},{},{},{},{},{},{},{},{29,-16},{32,-15}
    };
    private static final int[][] TANK={
        {31,-15},{14,-9,31,-15},{10,-6,27,-14},{1,-5,21,-10},
        {-9,-3,9,-3},{-22,-8,-6,-4},{-30,-14,-13,-7},{-33,-14},
        {-31,-15},{-31,-15},{},{},{},{},{},{31,-16}
    };
    private static final int[][] EMPLACEMENT={
        {-5,-20,-6,-19,-8,-18,-5,-19,-2,-20,2,-19,6,-18,6,-19,5,-20,5,-20,4,-20,3,-20,0,-19,-3,-19,-5,-20,-6,-20},
        {5,-22,4,-22,1,-22,0,-22,3,-22,3,-22,-3,-22,-7,-24,-7,-23,-7,-23,0,-23,0,-20,0,-20,3,-21,5,-22,6,-22},
        {-6,-21,-10,-18,-8,-17,-3,-20,1,-19,2,-18,6,-19,7,-19,8,-19,7,-17,3,-16,0,-13,0,-13,-3,-15,-6,-18,-6,-20},
        {-2,-24,-4,-25,-4,-25,-5,-25,-3,-24,0,-24,1,-22,2,-21,2,-21,2,-21,1,-20,1,-20,0,-20,1,-21,0,-23,-2,-24},
        {-10,-31}
    };

    private ModelLights() {}

    static int[] headlamps(EnemyType type,double bearing) {
        int[][] sockets=type==EnemyType.TANK?TANK:JEEP;
        return sockets[SpriteAssets.direction(bearing,sockets.length)];
    }

    static double hullBearing(EnemyType type,double bearing) {
        int frames=type==EnemyType.TANK?TANK.length:JEEP.length;
        return SpriteAssets.direction(bearing,frames)*(Math.PI*2/frames);
    }

    static int towerSocket(TowerType type,double yaw) {
        if(type.isScoutRadar()) return 0;
        var sprite=SpriteAssets.tower(type.name());
        return 2*SpriteAssets.direction(PaintedModels.towerHeading(sprite,yaw),16);
    }

    static int towerX(TowerType type,int socket) { return EMPLACEMENT[type.ordinal()][socket]; }
    static int towerY(TowerType type,int socket) { return EMPLACEMENT[type.ordinal()][socket+1]; }
}
