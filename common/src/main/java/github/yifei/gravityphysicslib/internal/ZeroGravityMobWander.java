package github.yifei.gravityphysicslib.internal;

/**
 * Deterministic zero-gravity wandering impulses for mobs.
 *
 * <p>The impulse schedule is derived from the entity UUID and tick count, so no
 * per-entity state needs to be stored and unloading a mob leaves no residue.</p>
 */
public final class ZeroGravityMobWander {
    public static final int INTERVAL_TICKS = 80;
    public static final double VERTICAL_FRACTION = 0.35;
    public static final double MIN_IMPULSE_SCALE = 0.4;
    public static final double MAX_IMPULSE_SCALE = 0.8;
    public static final double MAX_SPEED = 0.3;

    private ZeroGravityMobWander() {
    }

    /** A small velocity change, in blocks per tick. */
    public record Impulse(double x, double y, double z) {
        public double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }
    }

    public static int offset(long mostSigBits, long leastSigBits) {
        return Math.floorMod((int) (mostSigBits ^ (mostSigBits >>> 32)
                ^ leastSigBits ^ (leastSigBits >>> 32)), INTERVAL_TICKS);
    }

    public static boolean isImpulseTick(long mostSigBits, long leastSigBits, int tickCount) {
        int offset = offset(mostSigBits, leastSigBits);
        return tickCount >= offset && (tickCount - offset) % INTERVAL_TICKS == 0;
    }

    /**
     * Returns the impulse for this tick, or {@code null} when this tick is not
     * an impulse tick or the thrust is disabled.
     */
    public static Impulse impulse(long mostSigBits, long leastSigBits, int tickCount, double thrust) {
        if (!(thrust > 0.0) || !Double.isFinite(thrust) || !isImpulseTick(mostSigBits, leastSigBits, tickCount)) {
            return null;
        }
        long seed = mostSigBits ^ Long.rotateLeft(leastSigBits, 17)
                ^ ((long) tickCount * 0x9E3779B97F4A7C15L);
        double angle = pseudoRandom(seed ^ 0xA5A5A5A5A5A5A5A5L) * Math.PI * 2.0;
        double vertical = (pseudoRandom(seed ^ 0x5DEECE66DL) * 2.0 - 1.0) * VERTICAL_FRACTION;
        double x = Math.cos(angle);
        double z = Math.sin(angle);
        double length = Math.sqrt(x * x + vertical * vertical + z * z);
        double scale = thrust * (MIN_IMPULSE_SCALE
                + (MAX_IMPULSE_SCALE - MIN_IMPULSE_SCALE) * pseudoRandom(seed ^ 0x9E3779B97F4A7C15L));
        return new Impulse(x / length * scale, vertical / length * scale, z / length * scale);
    }

    /** SplitMix64-based value in {@code [0, 1)}. */
    public static double pseudoRandom(long seed) {
        long z = seed + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        return (z >>> 11) * 0x1.0p-53;
    }
}
