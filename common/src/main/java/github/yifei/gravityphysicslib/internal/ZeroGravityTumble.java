package github.yifei.gravityphysicslib.internal;

/**
 * Deterministic visual tumbling angles for zero-gravity mobs.
 *
 * <p>The angles are derived only from the entity UUID and its render age, so
 * every client computes the same pose and no extra state has to be synced.</p>
 */
public final class ZeroGravityTumble {
    public static final float MAX_PITCH_DEGREES = 48.0F;
    public static final float MAX_YAW_DEGREES = 18.0F;
    public static final float MIN_ROLL_SPEED = 0.8F;
    public static final float MAX_ROLL_SPEED = 2.6F;
    public static final float MIN_PITCH_SPEED = 0.018F;
    public static final float MAX_PITCH_SPEED = 0.044F;
    public static final float MIN_YAW_SPEED = 0.012F;
    public static final float MAX_YAW_SPEED = 0.030F;

    private ZeroGravityTumble() {
    }

    /** Visual rotation offsets in degrees. */
    public record Angles(float pitch, float roll, float yaw) {
    }

    public static Angles angles(long mostSigBits, long leastSigBits, float ageInTicks) {
        if (!Float.isFinite(ageInTicks)) {
            return new Angles(0.0F, 0.0F, 0.0F);
        }
        long seed = mostSigBits ^ Long.rotateLeft(leastSigBits, 23);
        double rollSpeed = lerp(MIN_ROLL_SPEED, MAX_ROLL_SPEED, random(seed, 1L));
        float roll = wrapDegrees((float) (random(seed, 2L) * 360.0 + ageInTicks * rollSpeed));

        double pitchSpeed = lerp(MIN_PITCH_SPEED, MAX_PITCH_SPEED, random(seed, 3L));
        double pitchPhase = random(seed, 4L) * Math.PI * 2.0;
        double pitchAmplitude = MAX_PITCH_DEGREES * (0.45 + 0.55 * random(seed, 5L));
        float pitch = (float) (Math.sin(pitchPhase + ageInTicks * pitchSpeed) * pitchAmplitude);

        double yawSpeed = lerp(MIN_YAW_SPEED, MAX_YAW_SPEED, random(seed, 6L));
        double yawPhase = random(seed, 7L) * Math.PI * 2.0;
        double yawAmplitude = MAX_YAW_DEGREES * (0.45 + 0.55 * random(seed, 8L));
        float yaw = (float) (Math.sin(yawPhase + ageInTicks * yawSpeed) * yawAmplitude);
        return new Angles(pitch, roll, yaw);
    }

    /**
     * Smooth continuous roll for the local player's camera in zero gravity.
     * Uses a gentler speed range than mob body tumbling so the view turns
     * without making aiming unnecessarily difficult.
     */
    public static float cameraRoll(long mostSigBits, long leastSigBits, float ageInTicks) {
        if (!Float.isFinite(ageInTicks)) {
            return 0.0F;
        }
        long seed = mostSigBits ^ Long.rotateLeft(leastSigBits, 23);
        double speed = lerp(0.35F, 1.1F, random(seed, 11L));
        return wrapDegrees((float) (random(seed, 12L) * 360.0 + ageInTicks * speed));
    }

    private static double random(long seed, long salt) {
        return ZeroGravityMobWander.pseudoRandom(seed ^ (salt * 0x9E3779B97F4A7C15L));
    }

    private static double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }

    /** Wraps an angle to [-180, 180). */
    public static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0F;
        if (wrapped >= 180.0F) {
            wrapped -= 360.0F;
        } else if (wrapped < -180.0F) {
            wrapped += 360.0F;
        }
        return wrapped;
    }
}
