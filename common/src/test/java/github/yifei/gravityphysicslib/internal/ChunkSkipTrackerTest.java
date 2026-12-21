package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkSkipTrackerTest {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";
    private static final String DIMENSION = OVERWORLD;

    private static ChunkSkipTracker.Position at(double x) {
        return new ChunkSkipTracker.Position(x, 64.0, 0.0);
    }

    private static boolean tick(ChunkSkipTracker tracker, ChunkSkipTracker.Position position,
                                String dimension, boolean enabled) {
        return tracker.update(position, dimension, enabled, 1.0, 0.1, 3);
    }

    @Test
    void firstTickOnlyRecordsTheBaseline() {
        ChunkSkipTracker tracker = new ChunkSkipTracker();
        assertFalse(tick(tracker, at(0.0), DIMENSION, true));
        assertFalse(tracker.isSkipping(DIMENSION));
    }

    @Test
    void highSpeedStartsSkippingAndStoppingRequiresConsecutiveStillTicks() {
        ChunkSkipTracker tracker = new ChunkSkipTracker();
        tick(tracker, at(0.0), DIMENSION, true);

        assertFalse(tick(tracker, at(2.0), DIMENSION, true));
        assertTrue(tracker.isSkipping(DIMENSION));

        // Movement above the stop threshold resets the stop counter.
        assertFalse(tick(tracker, at(2.2), DIMENSION, true));
        assertFalse(tick(tracker, at(2.4), DIMENSION, true));
        assertFalse(tick(tracker, at(2.6), DIMENSION, true));
        assertTrue(tracker.isSkipping(DIMENSION));

        // Three consecutive ticks with no movement trigger one reload.
        assertFalse(tick(tracker, at(2.6), DIMENSION, true));
        assertFalse(tick(tracker, at(2.6), DIMENSION, true));
        assertTrue(tick(tracker, at(2.6), DIMENSION, true));
        assertFalse(tracker.isSkipping(DIMENSION));
        assertFalse(tick(tracker, at(2.6), DIMENSION, true));
    }

    @Test
    void movementAboveStopThresholdResetsTheStopCounter() {
        ChunkSkipTracker tracker = new ChunkSkipTracker();
        tick(tracker, at(0.0), DIMENSION, true);
        tick(tracker, at(2.0), DIMENSION, true);

        assertFalse(tick(tracker, at(2.0), DIMENSION, true));
        assertFalse(tick(tracker, at(2.0), DIMENSION, true));
        assertFalse(tick(tracker, at(2.5), DIMENSION, true));
        assertFalse(tick(tracker, at(2.5), DIMENSION, true));
        assertFalse(tick(tracker, at(2.5), DIMENSION, true));
        assertTrue(tracker.isSkipping(DIMENSION));
        assertTrue(tick(tracker, at(2.5), DIMENSION, true));
        assertFalse(tracker.isSkipping(DIMENSION));
    }

    @Test
    void dimensionChangeResetsTheTransitState() {
        ChunkSkipTracker tracker = new ChunkSkipTracker();
        tick(tracker, at(0.0), DIMENSION, true);
        tick(tracker, at(2.0), DIMENSION, true);
        assertTrue(tracker.isSkipping(DIMENSION));

        assertFalse(tick(tracker, at(2.0), NETHER, true));
        assertFalse(tracker.isSkipping(NETHER));
        assertFalse(tracker.isSkipping(DIMENSION));
        // The first tick in the new dimension establishes a new baseline.
        assertFalse(tick(tracker, at(3.5), NETHER, true));
        assertTrue(tracker.isSkipping(NETHER));
    }

    @Test
    void disablingSkippingRequestsOneReload() {
        ChunkSkipTracker tracker = new ChunkSkipTracker();
        tick(tracker, at(0.0), DIMENSION, true);
        tick(tracker, at(2.0), DIMENSION, true);
        assertTrue(tracker.isSkipping(DIMENSION));

        assertTrue(tick(tracker, at(2.0), DIMENSION, false));
        assertFalse(tracker.isSkipping(DIMENSION));
        assertFalse(tick(tracker, at(2.0), DIMENSION, false));
    }

    @Test
    void resetClearsSkippingState() {
        ChunkSkipTracker tracker = new ChunkSkipTracker();
        tick(tracker, at(0.0), DIMENSION, true);
        tick(tracker, at(2.0), DIMENSION, true);
        assertTrue(tracker.isSkipping(DIMENSION));

        tracker.reset();
        assertFalse(tracker.isSkipping(DIMENSION));
        assertFalse(tick(tracker, at(5.0), DIMENSION, true));
        assertFalse(tracker.isSkipping(DIMENSION));
    }

    @Test
    void verticalMovementDoesNotStartSkipping() {
        ChunkSkipTracker tracker = new ChunkSkipTracker();
        ChunkSkipTracker.Position high = new ChunkSkipTracker.Position(0.0, 200.0, 0.0);
        ChunkSkipTracker.Position low = new ChunkSkipTracker.Position(0.0, 40.0, 0.0);
        tick(tracker, high, DIMENSION, true);

        assertFalse(tracker.shouldStartSkipping(low, DIMENSION, 1.0));
        assertFalse(tick(tracker, low, DIMENSION, true));
        assertFalse(tracker.isSkipping(DIMENSION));
    }

    @Test
    void preMoveCheckStartsSkippingWithoutAdvancingTheBaseline() {
        ChunkSkipTracker tracker = new ChunkSkipTracker();
        tick(tracker, at(0.0), DIMENSION, true);

        assertTrue(tracker.shouldStartSkipping(at(2.0), DIMENSION, 1.0));
        assertTrue(tracker.isSkipping(DIMENSION));
        // The end-of-tick update still sees the real displacement from 0 to 2.
        assertTrue(tracker.shouldStartSkipping(at(2.0), DIMENSION, 1.0));
        assertFalse(tick(tracker, at(2.0), DIMENSION, true));
        assertTrue(tracker.isSkipping(DIMENSION));
    }

    @Test
    void preMoveCheckRequiresABaselineAndMatchingDimension() {
        ChunkSkipTracker tracker = new ChunkSkipTracker();
        assertFalse(tracker.shouldStartSkipping(at(5.0), DIMENSION, 1.0));

        tick(tracker, at(0.0), DIMENSION, true);
        assertFalse(tracker.shouldStartSkipping(at(5.0), NETHER, 1.0));
        assertFalse(tracker.isSkipping(DIMENSION));
    }
}
