package github.yifei.gravityphysicslib.internal;

/**
 * Scheduling rules for the optional zero-gravity three-dimensional pursuit
 * paths. A plan is reused for a fixed lifetime even while its target keeps
 * moving; steering still tracks the target every tick between path refreshes.
 */
public final class ZeroGravityMobPathBudget {
    /** A mob requests at most one new three-dimensional path in this many ticks. */
    public static final int REFRESH_TICKS = 10;
    /** Global cap on path searches shared by all zero-gravity mobs. */
    public static final int MAX_SEARCHES_PER_TICK = 8;

    private int remainingSearches;

    /** Starts a server tick with a fresh shared search allowance. */
    public void beginTick() {
        remainingSearches = MAX_SEARCHES_PER_TICK;
    }

    /** Reserves one search from the current tick's shared allowance. */
    public boolean tryAcquireSearch() {
        if (remainingSearches <= 0) {
            return false;
        }
        remainingSearches--;
        return true;
    }

    /**
     * A plan is fresh only for the same owner/target and while its age is
     * inside the refresh window. Target movement alone does not invalidate it.
     */
    public static boolean isPlanFresh(boolean sameOwnerAndTarget, int ageTicks) {
        return sameOwnerAndTarget && ageTicks >= 0 && ageTicks < REFRESH_TICKS;
    }
}
