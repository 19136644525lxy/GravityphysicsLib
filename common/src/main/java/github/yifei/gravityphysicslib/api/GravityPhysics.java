package github.yifei.gravityphysicslib.api;

/**
 * Unit conversions and pure calculation helpers shared by the runtime hooks
 * and external mods. One Minecraft block is treated as one metre and one
 * tick as 0.05 seconds.
 */
public final class GravityPhysics {
    public static final double REAL_GRAVITY = 9.81;
    public static final double TICKS_PER_SECOND = 20.0;
    /** 9.81 m/s^2 expressed in blocks/tick^2. */
    public static final double EARTH_GRAVITY = REAL_GRAVITY / (TICKS_PER_SECOND * TICKS_PER_SECOND);
    /** Vanilla living-entity gravity attribute default. */
    public static final double VANILLA_LIVING_GRAVITY = 0.08;
    /** The gravity attribute is clamped to +/-1.0, so keep custom states below it. */
    public static final double MAX_FACTOR = 40.0;
    /** Upper bound for a configured or per-state terminal velocity, in blocks/tick. */
    public static final double MAX_TERMINAL_VELOCITY = 1000.0;

    public static final double MOON_FACTOR = 1.62 / REAL_GRAVITY;
    public static final double MARS_FACTOR = 3.71 / REAL_GRAVITY;
    public static final double JUPITER_FACTOR = 24.79 / REAL_GRAVITY;

    private GravityPhysics() {
    }

    public static double accelerationForFactor(double factor) {
        return factor * EARTH_GRAVITY;
    }

    public static double factorForAcceleration(double acceleration) {
        return acceleration / EARTH_GRAVITY;
    }

    /** Converts a gravity multiplier to an acceleration in metres per second squared. */
    public static double metersPerSecondSquaredForFactor(double factor) {
        return factor * REAL_GRAVITY;
    }

    /** Converts an acceleration in metres per second squared to a gravity multiplier. */
    public static double factorForMetersPerSecondSquared(double acceleration) {
        return acceleration / REAL_GRAVITY;
    }

    /** Converts blocks/tick^2 to metres/second^2. */
    public static double metersPerSecondSquared(double blocksPerTickSquared) {
        return blocksPerTickSquared * TICKS_PER_SECOND * TICKS_PER_SECOND;
    }

    /** Converts metres/second^2 to blocks/tick^2. */
    public static double blocksPerTickSquared(double metersPerSecondSquared) {
        return metersPerSecondSquared / (TICKS_PER_SECOND * TICKS_PER_SECOND);
    }

    /**
     * Converts a fall distance under a gravity multiplier to the equivalent
     * vanilla-gravity fall distance: v^2 = 2*g*h, and vanilla damage starts
     * from the same impact speed as a 0.08 blocks/tick^2 fall.
     */
    public static double calibratedFallDistance(double fallDistance, double factor) {
        if (fallDistance <= 0.0 || factor <= 0.0) {
            return 0.0;
        }
        return fallDistance * factor * (EARTH_GRAVITY / VANILLA_LIVING_GRAVITY);
    }

    /**
     * Jump take-off velocity for the constant-height mode. The height
     * v^2/(2g) then stays roughly equal to the vanilla jump height.
     */
    public static double jumpVelocityForConstantHeight(double gravity, double takeoffVelocity) {
        if (gravity <= 0.0) {
            return 0.0;
        }
        return takeoffVelocity * Math.sqrt(gravity / VANILLA_LIVING_GRAVITY);
    }
}
