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
    public static final float PLAYER_MAX_PITCH_DEGREES = 30.0F;
    public static final float PLAYER_MAX_ROLL_DEGREES = 45.0F;
    public static final double PLAYER_MAX_RATE_DEGREES_PER_TICK = 3.0;
    public static final double PLAYER_DAMPING = 0.985;
    private static final double PLAYER_PITCH_SPRING = 0.006;
    private static final double PLAYER_ROLL_SPRING = 0.005;
    private static final double PLAYER_YAW_SPRING = 0.02;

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
     * Players consciously stabilize their bodies instead of tumbling forever:
     * the initial pose is close to upright and the roll/pitch spring below
     * returns the model to a mostly upright attitude after an input knock.
     */
    public static State seededPlayer(long mostSigBits, long leastSigBits) {
        long seed = mostSigBits ^ Long.rotateLeft(leastSigBits, 23);
        float pitch = (float) ((random(seed, 21L) * 2.0 - 1.0) * 6.0);
        float roll = (float) ((random(seed, 23L) * 2.0 - 1.0) * 18.0);
        float pitchRate = (float) ((random(seed, 24L) * 2.0 - 1.0) * 0.05);
        double rollMagnitude = lerp(0.3, 0.9, random(seed, 26L));
        float rollRate = (float) ((random(seed, 25L) < 0.5 ? -1.0 : 1.0) * rollMagnitude);
        return new State(pitch, 0.0F, roll, pitchRate, 0.0F, rollRate);
    }

    /**
     * Target body pitch for a player: the third-person body leans with the
     * view pitch (positive looks down) while retaining the small input-driven
     * lean. Bounded so the model never lies fully horizontal.
     */
    public static float playerTargetPitch(float lookPitch, float inputPitch) {
        double look = finiteOr(lookPitch, 0.0F);
        double input = finiteOr(inputPitch, 0.0F);
        return (float) clamp(look + input,
                -PLAYER_MAX_PITCH_DEGREES, PLAYER_MAX_PITCH_DEGREES);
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
     * Advances a player pose with restoring springs toward upright, stronger
     * damping and bounded roll/pitch, so a player model leans with input but
     * does not stay lying sideways. Strafing accel is in degrees per tick
     * squared.
     */
    public static State stepPlayer(State state, double pitchAccel, double rollAccel) {
        if (state == null) {
            return new State(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        }
        double pitchRate = clamp((state.pitchRate() + finiteAccel(pitchAccel)
                - state.pitch() * PLAYER_PITCH_SPRING) * PLAYER_DAMPING,
                -PLAYER_MAX_RATE_DEGREES_PER_TICK, PLAYER_MAX_RATE_DEGREES_PER_TICK);
        double rollRate = clamp((state.rollRate() + finiteAccel(rollAccel)
                - state.roll() * PLAYER_ROLL_SPRING) * PLAYER_DAMPING,
                -PLAYER_MAX_RATE_DEGREES_PER_TICK, PLAYER_MAX_RATE_DEGREES_PER_TICK);
        double yawRate = clamp((state.yawRate() - state.yaw() * PLAYER_YAW_SPRING)
                * PLAYER_DAMPING,
                -PLAYER_MAX_RATE_DEGREES_PER_TICK, PLAYER_MAX_RATE_DEGREES_PER_TICK);

        float pitch = state.pitch() + (float) pitchRate;
        if (pitch > PLAYER_MAX_PITCH_DEGREES) {
            pitch = PLAYER_MAX_PITCH_DEGREES;
            pitchRate = -pitchRate * 0.25;
        } else if (pitch < -PLAYER_MAX_PITCH_DEGREES) {
            pitch = -PLAYER_MAX_PITCH_DEGREES;
            pitchRate = -pitchRate * 0.25;
        }
        float roll = state.roll() + (float) rollRate;
        if (roll > PLAYER_MAX_ROLL_DEGREES) {
            roll = PLAYER_MAX_ROLL_DEGREES;
            rollRate = -rollRate * 0.25;
        } else if (roll < -PLAYER_MAX_ROLL_DEGREES) {
            roll = -PLAYER_MAX_ROLL_DEGREES;
            rollRate = -rollRate * 0.25;
        }
        float yaw = ZeroGravityTumble.wrapDegrees(state.yaw() + (float) yawRate);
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

    /**
     * Client extrapolation for players that mirrors the idle spring/damping
     * dynamics used by {@link #stepPlayer}, avoiding the visible half-second
     * snap between posture snapshots.
     */
    public static State extrapolatePlayer(State state, float deltaTicks) {
        if (state == null) {
            return new State(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        }
        if (!Float.isFinite(deltaTicks) || deltaTicks <= 0.0F) {
            return state;
        }
        float delta = Math.min(deltaTicks, MAX_EXTRAPOLATION_TICKS);
        int fullTicks = (int) Math.floor(delta);
        State current = state;
        for (int tick = 0; tick < fullTicks; tick++) {
            current = stepPlayer(current, 0.0, 0.0);
        }
        float partial = delta - fullTicks;
        if (partial <= 0.0F) {
            return current;
        }
        double pitchRate = clamp((current.pitchRate()
                - current.pitch() * PLAYER_PITCH_SPRING) * PLAYER_DAMPING,
                -PLAYER_MAX_RATE_DEGREES_PER_TICK, PLAYER_MAX_RATE_DEGREES_PER_TICK);
        double rollRate = clamp((current.rollRate()
                - current.roll() * PLAYER_ROLL_SPRING) * PLAYER_DAMPING,
                -PLAYER_MAX_RATE_DEGREES_PER_TICK, PLAYER_MAX_RATE_DEGREES_PER_TICK);
        double yawRate = clamp((current.yawRate() - current.yaw() * PLAYER_YAW_SPRING)
                * PLAYER_DAMPING,
                -PLAYER_MAX_RATE_DEGREES_PER_TICK, PLAYER_MAX_RATE_DEGREES_PER_TICK);
        float pitch = clamp(current.pitch() + (float) (pitchRate * partial),
                -PLAYER_MAX_PITCH_DEGREES, PLAYER_MAX_PITCH_DEGREES);
        float roll = clamp(current.roll() + (float) (rollRate * partial),
                -PLAYER_MAX_ROLL_DEGREES, PLAYER_MAX_ROLL_DEGREES);
        float yaw = ZeroGravityTumble.wrapDegrees(
                current.yaw() + (float) (yawRate * partial));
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
