package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZeroGravityLiftTest {
    @Test
    void groundedZeroGravityEntityIsLifted() {
        assertTrue(ZeroGravityLift.shouldLift(
                true, false, false, false, false, false, true, 0.05));
    }

    @Test
    void excludedStatesAreNotLifted() {
        assertFalse(ZeroGravityLift.shouldLift(
                false, false, false, false, false, false, true, 0.05));
        assertFalse(ZeroGravityLift.shouldLift(
                true, true, false, false, false, false, true, 0.05));
        assertFalse(ZeroGravityLift.shouldLift(
                true, false, true, false, false, false, true, 0.05));
        assertFalse(ZeroGravityLift.shouldLift(
                true, false, false, true, false, false, true, 0.05));
        assertFalse(ZeroGravityLift.shouldLift(
                true, false, false, false, true, false, true, 0.05));
        assertFalse(ZeroGravityLift.shouldLift(
                true, false, false, false, false, true, true, 0.05));
        assertFalse(ZeroGravityLift.shouldLift(
                true, false, false, false, false, false, false, 0.05));
        assertFalse(ZeroGravityLift.shouldLift(
                true, false, false, false, false, false, true, 0.0));
    }

    @Test
    void liftVelocityKeepsExistingHigherVelocity() {
        assertEquals(0.05, ZeroGravityLift.liftVelocity(0.0, 0.05));
        assertEquals(0.2, ZeroGravityLift.liftVelocity(0.2, 0.05));
        assertEquals(0.05, ZeroGravityLift.liftVelocity(-0.3, 0.05));
    }
}
