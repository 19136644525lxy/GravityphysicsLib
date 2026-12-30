package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrientationStreamGateTest {
    private static final ZeroGravityOrientation.Pose STILL =
            ZeroGravityOrientation.viewPose(0.0F, 0.0F);

    @Test
    void firstSampleIsSentAndSteadyPoseOnlyUsesLowFrequencyKeepalive() {
        OrientationStreamGate gate = new OrientationStreamGate();
        assertEquals(OrientationStreamGate.KEEPALIVE_TICKS, 20, "keepalive should be one second");
        ZeroGravityOrientation.Pose first = gate.poll(STILL);
        assertNotNull(first, "a new stream must establish its initial server snapshot");

        for (int tick = 1; tick < OrientationStreamGate.KEEPALIVE_TICKS; tick++) {
            assertNull(gate.poll(STILL), "steady pose should not send on client tick " + tick);
        }
        ZeroGravityOrientation.Pose heartbeat = gate.poll(STILL);
        assertNotNull(heartbeat, "one keepalive is due after a second without changes");
        assertEquals(first, heartbeat, "heartbeat refreshes the last snapshot instead of adding drift");
        assertNull(gate.poll(STILL), "heartbeat restarts the quiet interval");
    }

    @Test
    void realRotationIsSentButSubThresholdCumulativeDriftIsCoalesced() {
        OrientationStreamGate gate = new OrientationStreamGate();
        assertNotNull(gate.poll(STILL));
        float step = OrientationStreamGate.MIN_ANGLE_CHANGE_DEGREES * 0.3F;
        for (int tick = 1; tick <= 3; tick++) {
            assertNull(gate.poll(ZeroGravityOrientation.viewPose(0.0F, step * tick)),
                    "drift below the threshold stays local on tick " + tick);
        }
        ZeroGravityOrientation.Pose accumulated = ZeroGravityOrientation.viewPose(0.0F, step * 4.0F);
        assertNotNull(gate.poll(accumulated),
                "drift measured from the last sent snapshot must eventually be sent");

        ZeroGravityOrientation.Pose clearChange = ZeroGravityOrientation.viewPose(3.0F, 8.0F);
        assertNotNull(gate.poll(clearChange), "a visible mouse turn is sent on the next tick");
        assertNull(gate.poll(clearChange), "the same turn must not be sent twice");
    }

    @Test
    void rateChangesDriveSecondaryAnimationWithoutFakeOrientationMotion() {
        OrientationStreamGate gate = new OrientationStreamGate();
        assertNotNull(gate.poll(STILL));
        float rate = OrientationStreamGate.MIN_RATE_CHANGE_DEGREES_PER_TICK;
        ZeroGravityOrientation.Pose subtle = new ZeroGravityOrientation.Pose(
                STILL.x(), STILL.y(), STILL.z(), STILL.w(), STILL.wx() + rate * 0.4F, STILL.wy(), STILL.wz());
        assertNull(gate.poll(subtle), "small rate noise alone should not wake the network");
        ZeroGravityOrientation.Pose moving = new ZeroGravityOrientation.Pose(
                STILL.x(), STILL.y(), STILL.z(), STILL.w(), STILL.wx() + rate * 1.5F, STILL.wy(), STILL.wz());
        ZeroGravityOrientation.Pose sent = gate.poll(moving);
        assertNotNull(sent, "an animation-rate change above the threshold is replicated");
        assertTrue(sent.wx() > STILL.wx());
        assertNull(gate.poll(moving), "a rate snapshot is not re-sent every tick");
    }

    @Test
    void oppositeQuaternionSignsDescribeTheSameAttitudeAndResetForcesASnapshot() {
        OrientationStreamGate gate = new OrientationStreamGate();
        assertNotNull(gate.poll(STILL));
        ZeroGravityOrientation.Pose negated = new ZeroGravityOrientation.Pose(
                -STILL.x(), -STILL.y(), -STILL.z(), -STILL.w(), STILL.wx(), STILL.wy(), STILL.wz());
        assertNull(gate.poll(negated), "q and -q are one rotation and need no network update");

        gate.reset();
        assertNotNull(gate.poll(STILL), "re-entering flight or changing tracked player resets the stream");
        assertNull(gate.poll(STILL));
    }
}
