package map;

public final class GroundRange {
    public static final double ASPECT = .56;

    private GroundRange() {}

    public static double distanceSquared(double dx, double dy) {
        double depth = dy / ASPECT;
        return dx * dx + depth * depth;
    }
}
