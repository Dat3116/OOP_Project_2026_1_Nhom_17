package entities;

import map.GroundRange;

/** Secondary shell damage. Both damage shares are relative to the shot's base damage. */
record ExplosionProfile(double blastShare,double shockwaveShare,double shockwaveRadiusShare,
                        double infantryMultiplier,double jeepMultiplier,double tankMultiplier,
                        double aircraftMultiplier) {
    double shockwaveRadius(double blastRadius) {
        return blastRadius*shockwaveRadiusShare;
    }

    int secondaryDamage(int baseDamage,double blastRadius,double shockRadius,Enemy center,Enemy enemy,
                        double damageScale) {
        double groundDistanceSquared=GroundRange.distanceSquared(enemy.getX()-center.getX(),enemy.getY()-center.getY());
        double altitude=enemy.getAltitude();
        double distanceSquared=groundDistanceSquared+altitude*altitude;
        EnemyType type=enemy.getType();
        boolean infantry=type.isInfantry();
        if(distanceSquared>=blastRadius*blastRadius&&(!infantry||distanceSquared>=shockRadius*shockRadius)) return 0;

        double distance=Math.sqrt(distanceSquared);
        double blast=baseDamage*blastShare*blastMultiplier(type)*falloff(distance,blastRadius);
        double shockwave=infantry
            ?baseDamage*shockwaveShare*falloff(distance,shockRadius):0;
        return (int)Math.round((blast+shockwave)*damageScale);
    }

    private double blastMultiplier(EnemyType type) {
        return switch(type) {
            case JEEP -> jeepMultiplier;
            case TANK -> tankMultiplier;
            case AIRCRAFT -> aircraftMultiplier;
            default -> infantryMultiplier;
        };
    }

    private static double falloff(double distance,double radius) {
        return distance<radius?1-distance/radius:0;
    }
}
