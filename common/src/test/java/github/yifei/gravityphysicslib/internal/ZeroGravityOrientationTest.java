package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZeroGravityOrientationTest {
    private static final double DAMPING = ZeroGravityOrientation.DEFAULT_DAMPING;
    private static final double MAX_SPEED =
            ZeroGravityOrientation.DEFAULT_MAX_SPEED_DEGREES_PER_TICK;

    @Test
    void playerStartsUprightWithoutIdleSpin() {
        ZeroGravityOrientation.Pose pose = ZeroGravityOrientation.Pose.identity();
        for (int tick = 0; tick < 200; tick++) {
            pose = ZeroGravityOrientation.stepPlayerRoll(pose, 0.0,
                    DAMPING, MAX_SPEED, true);
        }
        assertEquals(0.0F, ZeroGravityOrientation.rollDegrees(pose), 0.01F);
        assertEquals(0.0F, ZeroGravityOrientation.angularSpeed(pose), 0.01F);
    }

    @Test
    void strafeInputRollsThroughFullRevolutionsWithSpeedLimit() {
        ZeroGravityOrientation.Pose pose = ZeroGravityOrientation.Pose.identity();
        float previousRoll = 0.0F;
        float travelled = 0.0F;
        float maxSeenSpeed = 0.0F;
        for (int tick = 0; tick < 180; tick++) {
            pose = ZeroGravityOrientation.stepPlayerRoll(pose, 1.0,
                    DAMPING, MAX_SPEED, true);
            float roll = ZeroGravityOrientation.rollDegrees(pose);
            travelled += ZeroGravityTumble.wrapDegrees(roll - previousRoll);
            previousRoll = roll;
            maxSeenSpeed = Math.max(maxSeenSpeed,
                    ZeroGravityOrientation.angularSpeed(pose));
        }
        assertTrue(travelled > 360.0F, "expected a full revolution, got " + travelled);
        assertTrue(maxSeenSpeed <= MAX_SPEED + 0.01F,
                "speed limit exceeded: " + maxSeenSpeed);
        assertEquals(1.0F, quaternionLength(pose), 1.0E-5F);
    }

    @Test
    void releasingInputDampsAndStopsWithoutAutoLevel() {
        ZeroGravityOrientation.Pose pose = ZeroGravityOrientation.Pose.identity();
        for (int tick = 0; tick < 20; tick++) {
            pose = ZeroGravityOrientation.stepPlayerRoll(pose, 1.0,
                    DAMPING, MAX_SPEED, false);
        }
        assertTrue(Math.abs(ZeroGravityOrientation.rollDegrees(pose)) > 5.0F);
        for (int tick = 0; tick < 100; tick++) {
            pose = ZeroGravityOrientation.stepPlayerRoll(pose, 0.0,
                    DAMPING, MAX_SPEED, false);
        }
        float heldRoll = ZeroGravityOrientation.rollDegrees(pose);
        assertTrue(Math.abs(heldRoll) > 5.0F);
        assertTrue(ZeroGravityOrientation.angularSpeed(pose) < 0.05F);
        for (int tick = 0; tick < 100; tick++) {
            pose = ZeroGravityOrientation.stepPlayerRoll(pose, 0.0,
                    DAMPING, MAX_SPEED, false);
        }
        assertEquals(heldRoll, ZeroGravityOrientation.rollDegrees(pose), 1.0F);
    }

    @Test
    void autoLevelReturnsPlayerUprightAfterRelease() {
        ZeroGravityOrientation.Pose pose = ZeroGravityOrientation.Pose.identity();
        for (int tick = 0; tick < 30; tick++) {
            pose = ZeroGravityOrientation.stepPlayerRoll(pose, 1.0,
                    DAMPING, MAX_SPEED, true);
        }
        for (int tick = 0; tick < 400; tick++) {
            pose = ZeroGravityOrientation.stepPlayerRoll(pose, 0.0,
                    DAMPING, MAX_SPEED, true);
        }
        assertTrue(Math.abs(ZeroGravityOrientation.rollDegrees(pose)) < 1.0F);
        assertTrue(ZeroGravityOrientation.angularSpeed(pose) < 0.05F);
        assertEquals(1.0F, quaternionLength(pose), 1.0E-5F);
    }

    @Test
    void playerRollIgnoresLegacyPitchAndYawAndClampsInput() {
        ZeroGravityOrientation.Pose pose =
                ZeroGravityOrientation.fromEuler(20.0F, 30.0F, 40.0F);
        ZeroGravityOrientation.Pose kept = ZeroGravityOrientation.stepPlayerRoll(
                pose, 0.0, 1.0, 3.0, false);
        ZeroGravityTumble.Angles angles = ZeroGravityOrientation.euler(kept);
        assertEquals(0.0F, angles.pitch(), 0.05F);
        assertEquals(0.0F, angles.yaw(), 0.05F);
        assertEquals(40.0F, angles.roll(), 0.05F);

        ZeroGravityOrientation.Pose huge = ZeroGravityOrientation.stepPlayerRoll(
                ZeroGravityOrientation.Pose.identity(), 1.0E9, DAMPING, MAX_SPEED, true);
        ZeroGravityOrientation.Pose one = ZeroGravityOrientation.stepPlayerRoll(
                ZeroGravityOrientation.Pose.identity(), 1.0, DAMPING, MAX_SPEED, true);
        assertPoseClose(one, huge, 1.0E-4F);

        ZeroGravityOrientation.Pose nan = ZeroGravityOrientation.stepPlayerRoll(
                ZeroGravityOrientation.Pose.identity(), Double.NaN, DAMPING, MAX_SPEED, true);
        assertEquals(0.0F, ZeroGravityOrientation.angularSpeed(nan), 1.0E-4F);
    }

    @Test
    void extrapolateMatchesIdleStepAndIsBounded() {
        ZeroGravityOrientation.Pose pose =
                new ZeroGravityOrientation.Pose(0.0F, 0.0F, 0.0F, 1.0F,
                        0.0F, 0.0F, 2.0F);
        ZeroGravityOrientation.Pose stepped =
                ZeroGravityOrientation.step(pose, 0.0, 0.0, 0.0, DAMPING, MAX_SPEED);
        ZeroGravityOrientation.Pose extrapolated =
                ZeroGravityOrientation.extrapolate(pose, 1.0F, DAMPING, MAX_SPEED);

        assertPoseClose(stepped, extrapolated, 1.0E-4F);
        ZeroGravityOrientation.Pose bounded =
                ZeroGravityOrientation.extrapolate(pose, 60.0F, DAMPING, MAX_SPEED);
        ZeroGravityOrientation.Pose limit =
                ZeroGravityOrientation.extrapolate(pose, 10.0F, DAMPING, MAX_SPEED);
        assertPoseClose(limit, bounded, 1.0E-4F);
        assertEquals(pose,
                ZeroGravityOrientation.extrapolate(pose, -1.0F, DAMPING, MAX_SPEED));
        assertEquals(pose,
                ZeroGravityOrientation.extrapolate(pose, Float.NaN, DAMPING, MAX_SPEED));
        assertEquals(1.0F, quaternionLength(bounded), 1.0E-5F);
    }

    @Test
    void eulerRoundTripAndRollExtractionHandleWrapping() {
        ZeroGravityOrientation.Pose pose =
                ZeroGravityOrientation.fromEuler(15.0F, -25.0F, 40.0F);
        ZeroGravityTumble.Angles angles = ZeroGravityOrientation.euler(pose);
        assertEquals(15.0F, angles.pitch(), 0.05F);
        assertEquals(-25.0F, angles.yaw(), 0.05F);
        assertEquals(40.0F, angles.roll(), 0.05F);

        ZeroGravityOrientation.Pose wrapped =
                ZeroGravityOrientation.fromEuler(0.0F, 0.0F, 350.0F);
        assertEquals(-10.0F, ZeroGravityOrientation.rollDegrees(wrapped), 0.05F);
    }

    private static float quaternionLength(ZeroGravityOrientation.Pose pose) {
        return (float) Math.sqrt(pose.x() * pose.x() + pose.y() * pose.y()
                + pose.z() * pose.z() + pose.w() * pose.w());
    }

    private static void assertPoseClose(ZeroGravityOrientation.Pose expected,
                                        ZeroGravityOrientation.Pose actual,
                                        float tolerance) {
        assertEquals(expected.x(), actual.x(), tolerance);
        assertEquals(expected.y(), actual.y(), tolerance);
        assertEquals(expected.z(), actual.z(), tolerance);
        assertEquals(expected.w(), actual.w(), tolerance);
        assertEquals(expected.wx(), actual.wx(), tolerance);
        assertEquals(expected.wy(), actual.wy(), tolerance);
        assertEquals(expected.wz(), actual.wz(), tolerance);
    }
}
