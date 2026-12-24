package github.yifei.gravityphysicslib.internal;

/**
 * Orientation and roll dynamics for a player in zero gravity.
 *
 * <p>The body itself follows the player's look direction while rendering; this
 * class models the controlled roll around the view axis as a unit quaternion
 * advanced by a body-axis angular velocity in degrees per tick. There is no
 * automatic idle spin and no angle clamp: holding strafe left/right rolls the
 * body through full revolutions, and after release the roll either damps to a
 * stop at any angle or springs back upright when self-stabilizing is enabled.</p>
 */
public final class ZeroGravityOrientation {
    public static final double DEFAULT_DAMPING = 0.85;
    public static final double DEFAULT_MAX_SPEED_DEGREES_PER_TICK = 3.0;
    public static final float MAX_EXTRAPOLATION_TICKS = 10.0F;
    public static final double PLAYER_ROLL_ACCELERATION = 0.5;
    public static final double PLAYER_ROLL_SPRING = 0.015;

    private static final double MAX_ACCEL = 0.5;
    private static final double MAX_RATE = 12.0;
    private static final double MIN_DAMPING = 0.05;
    private static final double MIN_MAX_SPEED = 0.1;

    private ZeroGravityOrientation() {
    }

    /**
     * Quaternion (x, y, z, w) and body-axis angular velocity (wx, wy, wz) in
     * degrees per tick. The angular rates are clamped to a finite range, while
     * the quaternion is kept as supplied and normalized by the simulation
     * methods that advance it.
     */
    public record Pose(float x, float y, float z, float w,
                       float wx, float wy, float wz) {
        public Pose {
            boolean finite = Float.isFinite(x) && Float.isFinite(y)
                    && Float.isFinite(z) && Float.isFinite(w)
                    && Float.isFinite(wx) && Float.isFinite(wy) && Float.isFinite(wz);
            if (!finite) {
                x = 0.0F;
                y = 0.0F;
                z = 0.0F;
                w = 1.0F;
                wx = 0.0F;
                wy = 0.0F;
                wz = 0.0F;
            }
            float lengthSqr = x * x + y * y + z * z + w * w;
            if (!(lengthSqr > 1.0E-8F) || !Float.isFinite(lengthSqr)) {
                x = 0.0F;
                y = 0.0F;
                z = 0.0F;
                w = 1.0F;
            }
            wx = (float) clamp(wx, -MAX_RATE, MAX_RATE);
            wy = (float) clamp(wy, -MAX_RATE, MAX_RATE);
            wz = (float) clamp(wz, -MAX_RATE, MAX_RATE);
        }

        public static Pose identity() {
            return new Pose(0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F);
        }
    }

    /**
     * Advances a free-tumbling pose by one tick. Accelerations are body-axis
     * angular accelerations in degrees per tick squared; damping and the speed
     * limit are applied before integrating the quaternion.
     */
    public static Pose step(Pose pose, double pitchAccel, double yawAccel,
                            double rollAccel, double damping, double maxSpeed) {
        if (pose == null) {
            return Pose.identity();
        }
        double d = clamp(finiteOr(damping, DEFAULT_DAMPING), MIN_DAMPING, 1.0);
        double limit = clamp(finiteOr(maxSpeed, DEFAULT_MAX_SPEED_DEGREES_PER_TICK),
                MIN_MAX_SPEED, MAX_RATE);
        double wx = (pose.wx() + finiteAccel(pitchAccel)) * d;
        double wy = (pose.wy() + finiteAccel(yawAccel)) * d;
        double wz = (pose.wz() + finiteAccel(rollAccel)) * d;
        double speed = Math.sqrt(wx * wx + wy * wy + wz * wz);
        if (speed > limit) {
            double scale = limit / speed;
            wx *= scale;
            wy *= scale;
            wz *= scale;
        }
        float[] quat = rotateLocal(pose.x(), pose.y(), pose.z(), pose.w(),
                wx, wy, wz, 1.0);
        return new Pose(quat[0], quat[1], quat[2], quat[3],
                (float) wx, (float) wy, (float) wz);
    }

    /**
     * Advances the player's controlled roll by one tick. {@code strafeInput} is
     * positive for strafing left and negative for strafing right; while held it
     * accelerates the roll toward the configured speed limit. With no input the
     * angular velocity damps out, and when {@code autoLevel} is enabled a soft
     * spring returns the body to an upright roll after the spin has stopped.
     */
    public static Pose stepPlayerRoll(Pose pose, double strafeInput, double damping,
                                      double maxSpeed, boolean autoLevel) {
        Pose current = normalized(pose);
        ZeroGravityTumble.Angles angles = euler(current);
        Pose rollOnly = fromEuler(0.0F, 0.0F, angles.roll());
        current = new Pose(rollOnly.x(), rollOnly.y(), rollOnly.z(), rollOnly.w(),
                0.0F, 0.0F, current.wz());
        double input = clamp(finiteOr(strafeInput, 0.0), -1.0, 1.0);
        double d = clamp(finiteOr(damping, DEFAULT_DAMPING), MIN_DAMPING, 1.0);
        double limit = clamp(finiteOr(maxSpeed, DEFAULT_MAX_SPEED_DEGREES_PER_TICK),
                MIN_MAX_SPEED, MAX_RATE);
        double accel = input * PLAYER_ROLL_ACCELERATION;
        if (Math.abs(input) < 1.0E-4 && autoLevel) {
            accel = clamp(-angles.roll() * PLAYER_ROLL_SPRING, -MAX_ACCEL, MAX_ACCEL);
            d = Math.min(d, DEFAULT_DAMPING);
        }
        return step(current, 0.0, 0.0, accel, d, limit);
    }

    /**
     * Bounded idle extrapolation used on the client between sync packets. At
     * integer deltas it reproduces the same damped step as {@link #step}.
     */
    public static Pose extrapolate(Pose pose, float deltaTicks,
                                   double damping, double maxSpeed) {
        if (pose == null) {
            return Pose.identity();
        }
        if (!Float.isFinite(deltaTicks) || deltaTicks <= 0.0F) {
            return pose;
        }
        float delta = Math.min(deltaTicks, MAX_EXTRAPOLATION_TICKS);
        double d = clamp(finiteOr(damping, DEFAULT_DAMPING), MIN_DAMPING, 1.0);
        double limit = clamp(finiteOr(maxSpeed, DEFAULT_MAX_SPEED_DEGREES_PER_TICK),
                MIN_MAX_SPEED, MAX_RATE);
        int fullTicks = (int) Math.floor(delta);
        Pose current = pose;
        for (int tick = 0; tick < fullTicks; tick++) {
            current = step(current, 0.0, 0.0, 0.0, d, limit);
        }
        float partial = delta - fullTicks;
        if (partial > 1.0E-4F) {
            double wx = current.wx();
            double wy = current.wy();
            double wz = current.wz();
            double speed = Math.sqrt(wx * wx + wy * wy + wz * wz);
            if (speed > limit) {
                double scale = limit / speed;
                wx *= scale;
                wy *= scale;
                wz *= scale;
            }
            float[] quat = rotateLocal(current.x(), current.y(), current.z(), current.w(),
                    wx, wy, wz, partial);
            double remaining = Math.pow(d, partial);
            current = new Pose(quat[0], quat[1], quat[2], quat[3],
                    (float) (wx * remaining), (float) (wy * remaining),
                    (float) (wz * remaining));
        }
        return current;
    }

    /**
     * Returns the rotation quaternion for the Y-X-Z order used by the renderer:
     * Ry(yaw) * Rx(pitch) * Rz(roll).
     */
    public static Pose fromEuler(float pitchDegrees, float yawDegrees, float rollDegrees) {
        double halfPitch = Math.toRadians(finiteOr(pitchDegrees, 0.0F)) * 0.5;
        double halfYaw = Math.toRadians(finiteOr(yawDegrees, 0.0F)) * 0.5;
        double halfRoll = Math.toRadians(finiteOr(rollDegrees, 0.0F)) * 0.5;
        float[] qx = { (float) Math.sin(halfPitch), 0.0F, 0.0F, (float) Math.cos(halfPitch) };
        float[] qy = { 0.0F, (float) Math.sin(halfYaw), 0.0F, (float) Math.cos(halfYaw) };
        float[] qz = { 0.0F, 0.0F, (float) Math.sin(halfRoll), (float) Math.cos(halfRoll) };
        float[] result = mul(mul(qy, qx), qz);
        return new Pose(result[0], result[1], result[2], result[3],
                0.0F, 0.0F, 0.0F);
    }

    /** Converts the quaternion to Euler angles matching {@link #fromEuler}. */
    public static ZeroGravityTumble.Angles euler(Pose pose) {
        if (pose == null) {
            return new ZeroGravityTumble.Angles(0.0F, 0.0F, 0.0F);
        }
        float[] q = normalizedQuat(pose);
        double x = q[0];
        double y = q[1];
        double z = q[2];
        double w = q[3];
        double pitch = Math.toDegrees(Math.asin(clamp(2.0 * (w * x - y * z), -1.0, 1.0)));
        double yaw = Math.toDegrees(Math.atan2(2.0 * (x * z + w * y),
                1.0 - 2.0 * (x * x + y * y)));
        double roll = Math.toDegrees(Math.atan2(2.0 * (x * y + w * z),
                1.0 - 2.0 * (x * x + z * z)));
        return new ZeroGravityTumble.Angles((float) pitch, (float) roll, (float) yaw);
    }

    /** Body roll component in degrees, wrapped to [-180, 180). */
    public static float rollDegrees(Pose pose) {
        return euler(pose).roll();
    }

    public static float angularSpeed(Pose pose) {
        return pose == null ? 0.0F : (float) Math.sqrt(
                pose.wx() * pose.wx() + pose.wy() * pose.wy() + pose.wz() * pose.wz());
    }

    /** Normalizes a pose's quaternion and returns it with the same rates. */
    public static Pose normalized(Pose pose) {
        if (pose == null) {
            return Pose.identity();
        }
        float[] q = normalizedQuat(pose);
        return new Pose(q[0], q[1], q[2], q[3],
                pose.wx(), pose.wy(), pose.wz());
    }

    private static float[] normalizedQuat(Pose pose) {
        double length = Math.sqrt((double) pose.x() * pose.x()
                + (double) pose.y() * pose.y()
                + (double) pose.z() * pose.z()
                + (double) pose.w() * pose.w());
        if (!(length > 1.0E-8) || !Double.isFinite(length)) {
            return new float[] { 0.0F, 0.0F, 0.0F, 1.0F };
        }
        return new float[] {
                (float) (pose.x() / length),
                (float) (pose.y() / length),
                (float) (pose.z() / length),
                (float) (pose.w() / length)
        };
    }

    private static float[] rotateLocal(float qx, float qy, float qz, float qw,
                                       double wx, double wy, double wz, double deltaTicks) {
        double current[] = { qx, qy, qz, qw };
        double length = Math.sqrt(current[0] * current[0] + current[1] * current[1]
                + current[2] * current[2] + current[3] * current[3]);
        if (!(length > 1.0E-8) || !Double.isFinite(length)) {
            current = new double[] { 0.0, 0.0, 0.0, 1.0 };
        } else {
            for (int i = 0; i < 4; i++) {
                current[i] /= length;
            }
        }
        double speed = Math.sqrt(wx * wx + wy * wy + wz * wz);
        if (speed > 1.0E-9 && deltaTicks > 0.0) {
            double angle = Math.toRadians(speed * deltaTicks);
            double half = angle * 0.5;
            double s = Math.sin(half) / speed;
            float bx = (float) (wx * s);
            float by = (float) (wy * s);
            float bz = (float) (wz * s);
            float bw = (float) Math.cos(half);
            double w0 = current[3];
            double x0 = current[0];
            double y0 = current[1];
            double z0 = current[2];
            double nx = w0 * bx + x0 * bw + y0 * bz - z0 * by;
            double ny = w0 * by - x0 * bz + y0 * bw + z0 * bx;
            double nz = w0 * bz + x0 * by - y0 * bx + z0 * bw;
            double nw = w0 * bw - x0 * bx - y0 * by - z0 * bz;
            double nl = Math.sqrt(nx * nx + ny * ny + nz * nz + nw * nw);
            if (nl > 1.0E-8 && Double.isFinite(nl)) {
                current = new double[] { nx / nl, ny / nl, nz / nl, nw / nl };
            }
        }
        return new float[] { (float) current[0], (float) current[1],
                (float) current[2], (float) current[3] };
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

    private static double finiteAccel(double value) {
        return Double.isFinite(value) ? clamp(value, -MAX_ACCEL, MAX_ACCEL) : 0.0;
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
