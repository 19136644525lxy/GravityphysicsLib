package github.yifei.gravityphysicslib.internal;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure steering helpers for zero-gravity mob movement. Navigation types decide
 * the mobility class, while the actual block ray casts stay in the manager so
 * this class remains easy to unit test.
 */
public final class ZeroGravityMobSteering {
    public static final double PURSUIT_RANGE = 32.0;
    public static final double PURSUIT_RANGE_SQR = PURSUIT_RANGE * PURSUIT_RANGE;
    public static final double PURSUIT_STOP_DISTANCE = 0.75;
    public static final int AVOIDANCE_DIRECTION_COUNT = 8;

    private ZeroGravityMobSteering() {
    }

    /** Coarse movement profile derived from the mob's navigation implementation. */
    public enum Mobility {
        GROUND,
        FLYING,
        AQUATIC
    }

    /** A normalized steering direction. */
    public record Direction(double x, double y, double z) {
    }

    /**
     * Pre-computed basis for the avoidance fan. Building it once lets callers
     * probe candidates lazily instead of allocating all eight directions on
     * every entity tick.
     */
    public record Frame(double x, double y, double z, double sideX, double sideZ) {
    }

    public static Mobility classify(boolean flyingNavigation, boolean waterNavigation) {
        if (waterNavigation) {
            return Mobility.AQUATIC;
        }
        if (flyingNavigation) {
            return Mobility.FLYING;
        }
        return Mobility.GROUND;
    }

    public static double maxSpeed(Mobility mobility) {
        return switch (mobility) {
            case FLYING -> 0.35;
            case AQUATIC -> 0.22;
            case GROUND -> 0.28;
        };
    }

    public static double thrustScale(Mobility mobility) {
        return switch (mobility) {
            case FLYING -> 1.2;
            case AQUATIC -> 0.85;
            case GROUND -> 1.0;
        };
    }

    public static Frame frame(double dx, double dy, double dz) {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!(length > 1.0E-6) || !Double.isFinite(length)) {
            return null;
        }
        double x = dx / length;
        double y = dy / length;
        double z = dz / length;
        double sideX = -z;
        double sideZ = x;
        double sideLength = Math.sqrt(sideX * sideX + sideZ * sideZ);
        if (sideLength > 1.0E-6) {
            sideX /= sideLength;
            sideZ /= sideLength;
        } else {
            sideX = 1.0;
            sideZ = 0.0;
        }
        return new Frame(x, y, z, sideX, sideZ);
    }

    /**
     * Builds one candidate direction of the avoidance fan on demand.
     */
    public static Direction avoidanceDirection(Frame frame, int index) {
        if (frame == null) {
            return null;
        }
        double x = frame.x();
        double y = frame.y();
        double z = frame.z();
        double sideX = frame.sideX();
        double sideZ = frame.sideZ();
        return switch (index) {
            case 0 -> normalize(x, y, z);
            case 1 -> normalize(x * 0.8, y + 0.6, z * 0.8);
            case 2 -> normalize(x + sideX * 0.8, y, z + sideZ * 0.8);
            case 3 -> normalize(x - sideX * 0.8, y, z - sideZ * 0.8);
            case 4 -> normalize(x * 0.5, y + 0.9, z * 0.5);
            case 5 -> normalize(x + sideX * 0.7, y + 0.5, z + sideZ * 0.7);
            case 6 -> normalize(x - sideX * 0.7, y + 0.5, z - sideZ * 0.7);
            case 7 -> normalize(x * 0.8, y - 0.5, z * 0.8);
            default -> null;
        };
    }

    /**
     * Returns normalized candidate directions in preference order: straight
     * toward the goal first, then upward and lateral detours for obstacle
     * avoidance. The first candidate is always the original direction when it
     * is non-zero.
     */
    public static List<Direction> avoidanceDirections(double dx, double dy, double dz) {
        Frame frame = frame(dx, dy, dz);
        if (frame == null) {
            return List.of();
        }
        List<Direction> directions = new ArrayList<>(8);
        for (int index = 0; index < AVOIDANCE_DIRECTION_COUNT; index++) {
            Direction direction = avoidanceDirection(frame, index);
            if (direction != null) {
                directions.add(direction);
            }
        }
        return directions;
    }

    private static Direction normalize(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        if (length > 1.0E-6 && Double.isFinite(length)) {
            return new Direction(x / length, y / length, z / length);
        }
        return null;
    }
}
