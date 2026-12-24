package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZeroGravityOrientationTest {
    private static final double DAMPING = ZeroGravityOrientation.DEFAULT_DAMPING;
    private static final double MAX_SPEED =
            ZeroGravityOrientation.DEFAULT_MAX_SPEED_DEGREES_PER_TICK;

    @Test
    void seededPlayerIsDeterministicNormalizedAndTumbling() {
        UUID uuid = UUID.fromString("5dfd2f3e-9f0b-4c1a-8d37-0b5b6d8f2e11");
        ZeroGravityOrientation.Pose first = ZeroGravityOrientation.seededPlayer(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits());
        ZeroGravityOrientation.Pose second = ZeroGravityOrientation.seededPlayer(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits());
        ZeroGravityOrientation.Pose other = ZeroGravityOrientation.seededPlayer(
                1L, 2L);

        assertEquals(first, second);
        assertNotEquals(first, other);
        assertEquals(1.0F, quaternionLength(first), 1.0E-5F);
        float speed = ZeroGravityOrientation.angularSpeed(first);
        assertTrue(speed >= 0.8F && speed <= 3.0F, "unexpected angular speed " + speed);
        assertTrue(Math.abs(first.wz()) > Math.abs(first.wx()),
                "initial tumble should be roll-dominant");
    }

    @Test
    void freeStepCompletesFullRevolutionsAndStaysBounded() {
        ZeroGravityOrientation.Pose pose =
                new ZeroGravityOrientation.Pose(0.0F, 0.0F, 0.0F, 1.0F,
                        0.0F, 0.0F, 3.0F);
        // 3 degrees per tick: 30 ticks -> 90 degrees, 60 ticks -> 180 degrees.
        for (int tick = 0; tick < 30; tick++) {
            pose = ZeroGravityOrientation.step(pose, 0.0, 0.0, 0.0, 1.0, MAX_SPEED);
        }
        assertEquals(90.0F, ZeroGravityOrientation.rollDegrees(pose), 0.05F);
        for (int tick = 0; tick < 30; tick++) {
            pose = ZeroGravityOrientation.step(pose, 0.0, 0.0, 0.0, 1.0, MAX_SPEED);
        }
        assertEquals(180.0F, Math.abs(ZeroGravityOrientation.rollDegrees(pose)), 0.05F);
        for (int tick = 0; tick < 60; tick++) {
            pose = ZeroGravityOrientation.step(pose, 0.0, 0.0, 0.0, 1.0, MAX_SPEED);
        }
        assertEquals(0.0F, Math.abs(ZeroGravityOrientation.rollDegrees(pose)), 0.05F);
        assertEquals(1.0F, quaternionLength(pose), 1.0E-5F);

        ZeroGravityOrientation.Pose damped = pose;
        double speedBefore = ZeroGravityOrientation.angularSpeed(damped);
        for (int tick = 0; tick < 100; tick++) {
            damped = ZeroGravityOrientation.step(damped, 0.0, 0.0, 0.0, 0.99, MAX_SPEED);
        }
        assertTrue(ZeroGravityOrientation.angularSpeed(damped) < speedBefore);
        assertTrue(ZeroGravityOrientation.angularSpeed(damped)
                <= MAX_SPEED + 0.01F);

        ZeroGravityOrientation.Pose fast =
                new ZeroGravityOrientation.Pose(0.0F, 0.0F, 0.0F, 1.0F,
                        0.0F, 0.0F, 20.0F);
        fast = ZeroGravityOrientation.step(fast, 0.0, 0.0, 0.0, 1.0, 4.5);
        assertEquals(4.5F, ZeroGravityOrientation.angularSpeed(fast), 0.01F);
    }

    @Test
    void extrapolateMatchesIdleStepAndIsBounded() {
        UUID uuid = UUID.fromString("5dfd2f3e-9f0b-4c1a-8d37-0b5b6d8f2e11");
        ZeroGravityOrientation.Pose pose = ZeroGravityOrientation.seededPlayer(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits());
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

    @Test
    void optionalSelfStabilizationReturnsUpright() {
        ZeroGravityOrientation.Pose pose =
                ZeroGravityOrientation.fromEuler(0.0F, 0.0F, 80.0F);
        for (int tick = 0; tick < 600; tick++) {
            pose = ZeroGravityOrientation.stepSelfStabilizing(
                    pose, 0.0, 0.0, 0.0, MAX_SPEED);
        }
        assertTrue(Math.abs(ZeroGravityOrientation.rollDegrees(pose)) < 5.0F);
        assertTrue(ZeroGravityOrientation.angularSpeed(pose) < 0.2F);
        assertEquals(1.0F, quaternionLength(pose), 1.0E-5F);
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
