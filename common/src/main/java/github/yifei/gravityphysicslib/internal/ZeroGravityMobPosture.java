package github.yifei.gravityphysicslib.internal;

/**
 * Pure helpers for converting a movement direction into an entity yaw/pitch.
 * Minecraft yaw 0 faces +Z, +90 faces -X, and negative pitch looks up.
 */
public final class ZeroGravityMobPosture {
    public static final float MAX_PITCH_DEGREES = 80.0F;

    private ZeroGravityMobPosture() {
    }

    public static float yawTowards(double dx, double dy, double dz, float fallbackYaw) {
        if (dx * dx + dz * dz < 1.0E-8 || !Double.isFinite(dx) || !Double.isFinite(dz)) {
            return fallbackYaw;
        }
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    public static float pitchTowards(double dx, double dy, double dz, float fallbackPitch) {
        double lengthSqr = dx * dx + dy * dy + dz * dz;
        if (!(lengthSqr >= 1.0E-8) || !Double.isFinite(lengthSqr)) {
            return fallbackPitch;
        }
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 1.0E-6) {
            return dy >= 0.0 ? -MAX_PITCH_DEGREES : MAX_PITCH_DEGREES;
        }
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return Math.max(-MAX_PITCH_DEGREES, Math.min(MAX_PITCH_DEGREES, pitch));
    }
}
