package entities;

import map.GroundRange;

/** Shell damage falls off separately for blast and the infantry-only shockwave. */
record ExplosionProfile(double blastShare,double shockwaveShare,double shockwaveRadiusShare,
                        double infantryMultiplier,double jeepMultiplier,double tankMultiplier) {
    double shockwaveRadius(double blastRadius) {
        return blastRadius*shockwaveRadiusShare;
    }

    int secondaryDamage(int damage,double blastRadius,double shockRadius,Enemy center,Enemy enemy) {
        EnemyType type=enemy.getType();
        if(type.isAirborne()) return 0;
        double distanceSquared=GroundRange.distanceSquared(enemy.getX()-center.getX(),enemy.getY()-center.getY());
        if(distanceSquared>=blastRadius*blastRadius) return 0;

        double distance=Math.sqrt(distanceSquared);
        double multiplier=switch(type) {
            case JEEP -> jeepMultiplier;
            case TANK -> tankMultiplier;
            default -> infantryMultiplier;
        };
        double blast=damage*blastShare*multiplier*falloff(distance,blastRadius);
        double shockwave=type.isInfantry()?damage*shockwaveShare*falloff(distance,shockRadius):0;
        return (int)Math.round(blast+shockwave);
    }

    private static double falloff(double distance,double radius) {
        return distance<radius?1-distance/radius:0;
    }
}
