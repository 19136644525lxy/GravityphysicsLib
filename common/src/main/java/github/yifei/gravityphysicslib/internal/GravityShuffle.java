package github.yifei.gravityphysicslib.internal;

/** Pure helpers for the saved-world random gravity preset game. */
public final class GravityShuffle {
    public static final int DEFAULT_INTERVAL_SECONDS = 300;
    public static final int MIN_INTERVAL_SECONDS = 1;
    public static final int MAX_INTERVAL_SECONDS = 86400;
    public static final int TICKS_PER_SECOND = 20;
    /** Number of final seconds shown as a countdown in the title area. */
    public static final int COUNTDOWN_SECONDS = 10;

    private GravityShuffle() {
    }

    public static int clampInterval(int seconds) {
        return Math.max(MIN_INTERVAL_SECONDS, Math.min(MAX_INTERVAL_SECONDS, seconds));
    }

    public static int ticksForSeconds(int seconds) {
        int interval = clampInterval(seconds);
        long ticks = (long) interval * TICKS_PER_SECOND;
        return (int) Math.min(Integer.MAX_VALUE, ticks);
    }

    public static int remainingSeconds(int ticksRemaining) {
        if (ticksRemaining <= 0) {
            return 0;
        }
        return (ticksRemaining + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND;
    }

    /**
     * Returns the countdown second (10..1) while the game is in its final
     * ten seconds, otherwise {@code 0}.
     */
    public static int countdownSeconds(int ticksRemaining) {
        int remaining = remainingSeconds(ticksRemaining);
        return remaining > 0 && remaining <= COUNTDOWN_SECONDS ? remaining : 0;
    }

    /**
     * Picks a random index while avoiding the previous index when another
     * entry is available. Uses an integer source so the rule is easy to test.
     */
    public static int pickIndex(int size, int previousIndex, int randomValue) {
        if (size <= 0) {
            return -1;
        }
        if (size == 1) {
            return 0;
        }
        int index = Math.floorMod(randomValue, size);
        if (index != previousIndex) {
            return index;
        }
        return (index + 1 + Math.floorMod(randomValue / size, size - 1)) % size;
    }
}
