package github.yifei.gravityphysicslib.internal;

/**
 * Pure decision logic for lifting grounded entities in zero gravity.
 * Once an entity is airborne the normal zero-gravity simulation takes over,
 * so it keeps drifting freely (there is no hovering force).
 */
public final class ZeroGravityLift {
    private ZeroGravityLift() {
    }

    public static boolean shouldLift(boolean onGround, boolean noGravity, boolean passenger,
                                     boolean spectator, boolean sleeping, boolean flying,
                                     boolean zeroGravity, double lift) {
        return lift > 0.0
                && onGround
                && !noGravity
                && !passenger
                && !spectator
                && !sleeping
                && !flying
                && zeroGravity;
    }

    public static double liftVelocity(double currentY, double lift) {
        return Math.max(currentY, lift);
    }
}
