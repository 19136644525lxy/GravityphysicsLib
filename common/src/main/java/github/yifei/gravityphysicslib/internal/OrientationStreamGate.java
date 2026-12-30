package github.yifei.gravityphysicslib.internal;

import java.util.Objects;

/**
 * Change-driven outbox for a player's attitude stream.
 *
 * <p>The local controller always keeps its exact pose. The network only needs
 * enough updates to show meaningful motion, plus a low-frequency heartbeat so
 * the server's last copy is periodically refreshed. Sub-threshold motion stays
 * local until it accumulates past the orientation threshold, so shrinking
 * float noise cannot keep the stream busy.</p>
 */
public final class OrientationStreamGate {
    /** One refresh per second while the attitude is steady. */
    public static final int KEEPALIVE_TICKS = 20;
    /** Ignore rotations smaller than this many degrees per sent snapshot. */
    public static final float MIN_ANGLE_CHANGE_DEGREES = 0.05F;
    /** Angular rates only affect secondary animation, so their threshold is smaller in effect. */
    public static final float MIN_RATE_CHANGE_DEGREES_PER_TICK = 0.02F;

    private ZeroGravityOrientation.Pose lastSent;
    private int ticksSinceSend;

    /**
     * Advances one successfully polled client tick.
     *
     * @return the normalized pose to send now, or {@code null} when the
     *         last sent snapshot remains sufficient
     */
    public ZeroGravityOrientation.Pose poll(ZeroGravityOrientation.Pose current) {
        Objects.requireNonNull(current, "current");
        ticksSinceSend++;
        if (lastSent == null || meaningfullyDifferent(lastSent, current)) {
            return record(current);
        }
        if (ticksSinceSend >= KEEPALIVE_TICKS) {
            ticksSinceSend = 0;
            // Resend the exact previous snapshot, not sub-threshold drift.
            return lastSent;
        }
        return null;
    }

    /** Forgets the previous connection/player and forces the next poll to send. */
    public void reset() {
        lastSent = null;
        ticksSinceSend = 0;
    }

    /** Whether two poses differ enough to be visible in the replicated attitude/animation. */
    public static boolean meaningfullyDifferent(ZeroGravityOrientation.Pose first,
                                                ZeroGravityOrientation.Pose second) {
        ZeroGravityOrientation.Pose a = ZeroGravityOrientation.normalized(first);
        ZeroGravityOrientation.Pose b = ZeroGravityOrientation.normalized(second);
        double dot = Math.abs((double) a.x() * b.x() + (double) a.y() * b.y()
                + (double) a.z() * b.z() + (double) a.w() * b.w());
        double angleDegrees = Math.toDegrees(2.0 * Math.acos(Math.min(1.0, dot)));
        if (angleDegrees > MIN_ANGLE_CHANGE_DEGREES) {
            return true;
        }
        float rateDifference = Math.max(Math.abs(a.wx() - b.wx()),
                Math.max(Math.abs(a.wy() - b.wy()), Math.abs(a.wz() - b.wz())));
        return rateDifference > MIN_RATE_CHANGE_DEGREES_PER_TICK;
    }

    private ZeroGravityOrientation.Pose record(ZeroGravityOrientation.Pose current) {
        ZeroGravityOrientation.Pose normalized = ZeroGravityOrientation.normalized(current);
        lastSent = normalized;
        ticksSinceSend = 0;
        return normalized;
    }
}
