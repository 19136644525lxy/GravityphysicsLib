package github.yifei.gravityphysicslib.internal;

/**
 * Opt-in, mouse-driven attitude control for elytra gliding.
 *
 * <p>This is deliberately separate from {@link ZeroGravityOrientation}: it only
 * shapes the visual attitude and the first-person view while gliding; vanilla
 * elytra movement, boosting and collision rules are untouched. Horizontal
 * mouse movement banks the body (right mouse banks right wing down), vertical
 * mouse movement pitches around the already-banked local right axis. No
 * keyboard input changes the attitude, and there is no idle rotation.</p>
 */
public final class ElytraFlightOrientation {
    public static final float MOUSE_ROLL_GAIN = 1.5F;
    public static final float MOUSE_PITCH_GAIN = 1.25F;
    private static final float ANIMATION_RATE_DECAY = 0.55F;
    private static final float MAX_ANIMATION_RATE = 12.0F;
    private static final double MAX_MOUSE_STEP_DEGREES = 45.0;

    private ElytraFlightOrientation() {
    }

    /**
     * Applies a mouse-look delta as flight banking and pitch without touching
     * the forward vector by the roll itself:
     * {@code Q <- Q * Rz(-horizontalDelta) * Rx(-verticalDelta)}. The roll and
     * pitch are measured as animation rates only; the attitude changes solely
     * by the mouse-driven rotation. There is no keyboard-driven yaw rate.
     */
    public static ZeroGravityOrientation.Pose steer(
            ZeroGravityOrientation.Pose pose, double horizontalLookDelta,
            double verticalLookDelta) {
        ZeroGravityOrientation.Pose current = ZeroGravityOrientation.normalized(pose);
        double horizontal = clamp(finiteOr(horizontalLookDelta, 0.0),
                -MAX_MOUSE_STEP_DEGREES, MAX_MOUSE_STEP_DEGREES);
        double vertical = clamp(finiteOr(verticalLookDelta, 0.0),
                -MAX_MOUSE_STEP_DEGREES, MAX_MOUSE_STEP_DEGREES);
        double rollDegrees = horizontal * MOUSE_ROLL_GAIN;
        double pitchDegrees = vertical * MOUSE_PITCH_GAIN;
        float[] q = { current.x(), current.y(), current.z(), current.w() };
        q = mul(q, axisZ(-rollDegrees));
        q = mul(q, axisX(-pitchDegrees));
        q = normalize(q);
        float wx = clamp(current.wx() * ANIMATION_RATE_DECAY - pitchDegrees * 0.9,
                -MAX_ANIMATION_RATE, MAX_ANIMATION_RATE);
        float wz = clamp(current.wz() * ANIMATION_RATE_DECAY - rollDegrees * 0.9,
                -MAX_ANIMATION_RATE, MAX_ANIMATION_RATE);
        return new ZeroGravityOrientation.Pose(q[0], q[1], q[2], q[3],
                wx, 0.0F, wz);
    }

    /**
     * Lets the animation-only roll and pitch feedback settle between ticks.
     * This never rotates the quaternion, changes heading or levels the wings;
     * with mouse-only control there is no residual yaw to brake.
     */
    public static ZeroGravityOrientation.Pose settleAnimation(
            ZeroGravityOrientation.Pose pose) {
        ZeroGravityOrientation.Pose current = ZeroGravityOrientation.normalized(pose);
        float wx = current.wx() * ANIMATION_RATE_DECAY;
        float wy = current.wy() * ANIMATION_RATE_DECAY;
        float wz = current.wz() * ANIMATION_RATE_DECAY;
        return new ZeroGravityOrientation.Pose(current.x(), current.y(),
                current.z(), current.w(), wx, wy, wz);
    }

    /**
     * Converts the flight-frame attitude into the player model's world frame.
     *
     * <p>Flight steering uses an upright frame whose local forward is camera
     * {@code -Z}. A gliding player model is instead authored prone: its local
     * {@code +Y} is the nose/head direction and {@code +Z} is the back facing
     * the sky. Composing the fixed {@code Rx(-90°)} basic pose on the right
     * keeps that prone pose while banking around the aircraft's longitudinal
     * axis. The camera keeps using the unconverted flight pose.</p>
     */
    public static ZeroGravityOrientation.Pose toProneModelPose(
            ZeroGravityOrientation.Pose pose) {
        ZeroGravityOrientation.Pose current = ZeroGravityOrientation.normalized(pose);
        float[] q = { current.x(), current.y(), current.z(), current.w() };
        q = normalize(mul(q, axisX(-90.0)));
        return new ZeroGravityOrientation.Pose(q[0], q[1], q[2], q[3],
                current.wx(), current.wy(), current.wz());
    }

    private static float[] axisX(double degrees) {
        double half = Math.toRadians(degrees) * 0.5;
        return new float[] { (float) Math.sin(half), 0.0F, 0.0F,
                (float) Math.cos(half) };
    }

    private static float[] axisZ(double degrees) {
        double half = Math.toRadians(degrees) * 0.5;
        return new float[] { 0.0F, 0.0F, (float) Math.sin(half),
                (float) Math.cos(half) };
    }

    private static float[] mul(float[] a, float[] b) {
        float ax = a[0], ay = a[1], az = a[2], aw = a[3];
        float bx = b[0], by = b[1], bz = b[2], bw = b[3];
        return new float[] {
                aw * bx + ax * bw + ay * bz - az * by,
                aw * by - ax * bz + ay * bw + az * bx,
                aw * bz + ax * by - ay * bx + az * bw,
                aw * bw - ax * bx - ay * by - az * bz
        };
    }

    private static float[] normalize(float[] q) {
        double length = Math.sqrt((double) q[0] * q[0] + (double) q[1] * q[1]
                + (double) q[2] * q[2] + (double) q[3] * q[3]);
        if (!(length > 1.0E-8) || !Double.isFinite(length)) {
            return new float[] { 0.0F, 0.0F, 0.0F, 1.0F };
        }
        return new float[] { (float) (q[0] / length), (float) (q[1] / length),
                (float) (q[2] / length), (float) (q[3] / length) };
    }

    private static float clamp(double value, double min, double max) {
        return (float) Math.max(min, Math.min(max, value));
    }

    private static double finiteOr(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }
}
