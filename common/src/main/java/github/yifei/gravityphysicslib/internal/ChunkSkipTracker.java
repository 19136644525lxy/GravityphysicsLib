package github.yifei.gravityphysicslib.internal;

import java.util.Objects;

/**
 * Pure state machine deciding when a fast-moving player skips intermediate
 * chunk tracking and when the final chunk area must be loaded after stopping.
 */
public final class ChunkSkipTracker {
    public record Position(double x, double y, double z) {
        public double distance(Position other) {
            double dx = x - other.x;
            double dy = y - other.y;
            double dz = z - other.z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        /**
         * Chunk loading follows block columns, so only horizontal movement
         * should be measured for the high-speed skip decision.
         */
        public double horizontalDistance(Position other) {
            double dx = x - other.x;
            double dz = z - other.z;
            return Math.sqrt(dx * dx + dz * dz);
        }
    }

    private Position lastPosition;
    private Object dimension;
    private boolean skipping;
    private int stoppedTicks;

    /**
     * Advances the state machine by one server tick.
     *
     * @return true when the player just stopped after skipping and the chunk
     *         source should be moved once to load the nearby chunks
     */
    public boolean update(Position position,
                          Object dimension,
                          boolean enabled,
                          double highSpeedThreshold,
                          double stopSpeedThreshold,
                          int stopTicks) {
        Objects.requireNonNull(position, "position");
        if (lastPosition == null || !Objects.equals(this.dimension, dimension)) {
            lastPosition = position;
            this.dimension = dimension;
            skipping = false;
            stoppedTicks = 0;
            return false;
        }
        double speed = position.horizontalDistance(lastPosition);
        boolean reloadChunks = false;
        if (!enabled) {
            // Leaving skip mode (for example after disabling the option or
            // switching to spectator) must load the area around the player
            // once; otherwise the tickets would stay at the old position
            // until the player happens to send another movement packet.
            reloadChunks = skipping;
            skipping = false;
            stoppedTicks = 0;
        } else if (!skipping) {
            if (speed > highSpeedThreshold) {
                skipping = true;
                stoppedTicks = 0;
            }
        } else if (speed <= stopSpeedThreshold) {
            if (++stoppedTicks >= Math.max(1, stopTicks)) {
                skipping = false;
                stoppedTicks = 0;
                reloadChunks = true;
            }
        } else {
            stoppedTicks = 0;
        }
        lastPosition = position;
        return reloadChunks;
    }

    /**
     * Called before vanilla moves the player's chunk tickets. If the player has
     * already moved horizontally faster than the threshold since the last tick
     * sample, skipping starts immediately so this ticket move is skipped too.
     * The baseline is deliberately not advanced here: {@link #update} records
     * the real displacement at the end of the tick.
     */
    public boolean shouldStartSkipping(Position position,
                                       Object dimension,
                                       double highSpeedThreshold) {
        Objects.requireNonNull(position, "position");
        if (!Objects.equals(this.dimension, dimension) || lastPosition == null) {
            return false;
        }
        if (skipping) {
            return true;
        }
        if (position.horizontalDistance(lastPosition) > highSpeedThreshold) {
            skipping = true;
            stoppedTicks = 0;
            return true;
        }
        return false;
    }

    public boolean isSkipping(Object dimension) {
        return skipping && Objects.equals(this.dimension, dimension);
    }

    public void reset() {
        lastPosition = null;
        dimension = null;
        skipping = false;
        stoppedTicks = 0;
    }
}
