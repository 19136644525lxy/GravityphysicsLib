package github.yifei.gravityphysicslib.internal;

/**
 * Server-authoritative angular state for zero-gravity living entities.
 *
 * <p>Angles are visual offsets from the entity's ordinary orientation. Each
 * tick the angular rates are damped and receive small torques from movement
 * input or steering, so bodies keep slowly tumbling in microgravity instead of
 * following the fixed deterministic animation used before a pose is synced.</p>
 */
public final class ZeroGravitySpin {
    public static final float MAX_PITCH_DEGREES = 60.0F;
    public static final double DEFAULT_DAMPING = 0.999;
    public static final double MAX_RATE_DEGREES_PER_TICK = 4.5;
    public static final float MAX_EXTRAPOLATION_TICKS = 10.0F;

    private ZeroGravitySpin() {
    }

    /** Pitch/yaw/roll offsets in degrees and their angular rates in degrees per tick. */
    public record State(float pitch, float yaw, float roll,
                        float pitchRate, float yawRate, float rollRate) {
        public State {
            pitch = clamp(finiteOr(pitch, 0.0F), -MAX_PITCH_DEGREES, MAX_PITCH_DEGREES);
            yaw = ZeroGravityTumble.wrapDegrees(finiteOr(yaw, 0.0F));
            roll = ZeroGravityTumble.wrapDegrees(finiteOr(roll, 0.0F));
            pitchRate = (float) clamp(finiteOr(pitchRate, 0.0F),
                    -MAX_RATE_DEGREES_PER_TICK, MAX_RATE_DEGREES_PER_TICK);
            yawRate = (float) clamp(finiteOr(yawRate, 0.0F),
                    -MAX_RATE_DEGREES_PER_TICK, MAX_RATE_DEGREES_PER_TICK);
            rollRate = (float) clamp(finiteOr(rollRate, 0.0F),
                    -MAX_RATE_DEGREES_PER_TICK, MAX_RATE_DEGREES_PER_TICK);
        }
    }

    /** Deterministic initial orientation and slow, non-zero angular rates. */
    public static State seeded(long mostSigBits, long leastSigBits) {
        long seed = mostSigBits ^ Long.rotateLeft(leastSigBits, 23);
        float pitch = (float) ((random(seed, 1L) * 2.0 - 1.0) * 48.0);
        float yaw = (float) ((random(seed, 2L) * 2.0 - 1.0) * 18.0);
        float roll = (float) (random(seed, 3L) * 360.0 - 180.0);
        float pitchRate = (float) ((random(seed, 4L) * 2.0 - 1.0) * 0.06);
        float yawRate = (float) ((random(seed, 5L) * 2.0 - 1.0) * 0.10);
        double rollMagnitude = lerp(0.8, 2.6, random(seed, 7L));
        float rollRate = (float) ((random(seed, 6L) < 0.5 ? -1.0 : 1.0) * rollMagnitude);
        return new State(pitch, yaw, roll, pitchRate, yawRate, rollRate);
    }

    /**
     * Advances one tick. Accelerations are in degrees per tick squared. Pitch
     * softly bounces off its limits, while yaw and roll wrap continuously.
     */
    public static State step(State state, double pitchAccel, double yawAccel, double rollAccel,
                             double damping, double maxRate) {
        if (state == null) {
            return new State(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        }
        double drag = clamp(finiteOr(damping, DEFAULT_DAMPING), 0.85, 1.0);
        double limit = clamp(finiteOr(maxRate, MAX_RATE_DEGREES_PER_TICK), 0.1, 12.0);

        double pitchRate = clamp((state.pitchRate() + finiteAccel(pitchAccel)) * drag, -limit, limit);
        double yawRate = clamp((state.yawRate() + finiteAccel(yawAccel)) * drag, -limit, limit);
        double rollRate = clamp((state.rollRate() + finiteAccel(rollAccel)) * drag, -limit, limit);

        float pitch = state.pitch() + (float) pitchRate;
        if (pitch > MAX_PITCH_DEGREES) {
            pitch = MAX_PITCH_DEGREES;
            pitchRate = -pitchRate * 0.25;
        } else if (pitch < -MAX_PITCH_DEGREES) {
            pitch = -MAX_PITCH_DEGREES;
            pitchRate = -pitchRate * 0.25;
        }
        float yaw = ZeroGravityTumble.wrapDegrees(state.yaw() + (float) yawRate);
        float roll = ZeroGravityTumble.wrapDegrees(state.roll() + (float) rollRate);
        return new State(pitch, yaw, roll,
                (float) pitchRate, (float) yawRate, (float) rollRate);
    }

    /**
     * Predicts a render-time orientation from the last synced pose and angular
     * rate. The delta is bounded so a long delay between snapshots can never
     * make a model spin without bound.
     */
    public static State extrapolate(State state, float deltaTicks, double maxRate) {
        if (state == null) {
            return new State(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        }
        if (!Float.isFinite(deltaTicks) || deltaTicks <= 0.0F) {
            return state;
        }
        float delta = Math.min(deltaTicks, MAX_EXTRAPOLATION_TICKS);
        double limit = clamp(finiteOr(maxRate, MAX_RATE_DEGREES_PER_TICK), 0.1, 12.0);
        double pitchRate = clamp(state.pitchRate(), -limit, limit);
        double yawRate = clamp(state.yawRate(), -limit, limit);
        double rollRate = clamp(state.rollRate(), -limit, limit);
        float pitch = clamp(state.pitch() + (float) (pitchRate * delta),
                -MAX_PITCH_DEGREES, MAX_PITCH_DEGREES);
        float yaw = ZeroGravityTumble.wrapDegrees(
                state.yaw() + (float) (yawRate * delta));
        float roll = ZeroGravityTumble.wrapDegrees(
                state.roll() + (float) (rollRate * delta));
        return new State(pitch, yaw, roll,
                (float) pitchRate, (float) yawRate, (float) rollRate);
    }

    private static double finiteAccel(double value) {
        return Double.isFinite(value)
                ? clamp(value, -0.5, 0.5) : 0.0;
    }

    private static double random(long seed, long salt) {
        return ZeroGravityMobWander.pseudoRandom(
                seed ^ (salt * 0x9E3779B97F4A7C15L));
    }

    private static double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }

    private static float finiteOr(float value, float fallback) {
        return Float.isFinite(value) ? value : fallback;
    }

    private static double finiteOr(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
