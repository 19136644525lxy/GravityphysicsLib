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

    @Test
    void viewPoseMatchesVanillaYawAndPitchConvention() {
        ZeroGravityOrientation.Pose straight =
                ZeroGravityOrientation.viewPose(0.0F, 0.0F);
        ZeroGravityOrientation.LookAngles angles = ZeroGravityOrientation.lookAngles(straight);
        assertEquals(0.0F, ZeroGravityTumble.wrapDegrees(angles.yawDegrees()), 0.02F);
        assertEquals(0.0F, angles.pitchDegrees(), 0.02F);
        assertEquals(0.0F, ZeroGravityOrientation.euler(straight).roll(), 0.02F);

        ZeroGravityOrientation.LookAngles down =
                ZeroGravityOrientation.lookAngles(ZeroGravityOrientation.viewPose(30.0F, 0.0F));
        assertEquals(30.0F, down.pitchDegrees(), 0.02F);
        assertEquals(0.0F, ZeroGravityTumble.wrapDegrees(down.yawDegrees()), 0.05F);

        ZeroGravityOrientation.LookAngles left =
                ZeroGravityOrientation.lookAngles(ZeroGravityOrientation.viewPose(-20.0F, 90.0F));
        assertEquals(-20.0F, left.pitchDegrees(), 0.02F);
        assertEquals(90.0F, ZeroGravityTumble.wrapDegrees(left.yawDegrees()), 0.02F);
    }

    @Test
    void lookDeltasSteerYawAndPitchWithoutAPitchClamp() {
        ZeroGravityOrientation.Pose pose =
                ZeroGravityOrientation.viewPose(0.0F, 0.0F);
        pose = ZeroGravityOrientation.applyLookDelta(pose, 30.0, 0.0);
        pose = ZeroGravityOrientation.applyLookDelta(pose, 0.0, 20.0);
        ZeroGravityOrientation.LookAngles angles = ZeroGravityOrientation.lookAngles(pose);
        assertEquals(30.0F, ZeroGravityTumble.wrapDegrees(angles.yawDegrees()), 0.05F);
        assertEquals(20.0F, angles.pitchDegrees(), 0.05F);
        assertTrue(pose.wy() < 0.0F && pose.wx() < 0.0F,
                "mouse deltas should feed bounded animation inertia");

        ZeroGravityOrientation.Pose somersault = pose;
        for (int step = 0; step < 18; step++) {
            somersault = ZeroGravityOrientation.applyLookDelta(somersault, 0.0, 20.0);
            assertEquals(1.0F, quaternionLength(somersault), 1.0E-5F);
        }
        float dot = Math.abs(somersault.x() * pose.x() + somersault.y() * pose.y()
                + somersault.z() * pose.z() + somersault.w() * pose.w());
        assertEquals(1.0F, dot, 1.0E-4F,
                "a full mouse pitch revolution must not be stopped at the poles");
    }

    @Test
    void freeRollDoesNotIntegrateMouseAnimationRatesASecondTime() {
        ZeroGravityOrientation.Pose pose =
                ZeroGravityOrientation.viewPose(10.0F, 25.0F);
        pose = ZeroGravityOrientation.applyLookDelta(pose, 12.0, -8.0);
        assertTrue(Math.abs(pose.wx()) > 0.1F && Math.abs(pose.wy()) > 0.1F,
                "mouse deltas should leave visual inertia rates for the limbs");
        ZeroGravityOrientation.Pose after =
                ZeroGravityOrientation.stepFree(pose, 0.0, DAMPING, MAX_SPEED, true);
        ZeroGravityOrientation.LookAngles beforeLook = ZeroGravityOrientation.lookAngles(pose);
        ZeroGravityOrientation.LookAngles afterLook = ZeroGravityOrientation.lookAngles(after);
        assertEquals(beforeLook.yawDegrees(), afterLook.yawDegrees(), 0.001F);
        assertEquals(beforeLook.pitchDegrees(), afterLook.pitchDegrees(), 0.001F);
        assertEquals(1.0F, quaternionLength(after), 1.0E-5F);
        for (int tick = 0; tick < 20; tick++) {
            after = ZeroGravityOrientation.stepFree(after, 0.0, DAMPING, MAX_SPEED, true);
        }
        ZeroGravityOrientation.LookAngles settled = ZeroGravityOrientation.lookAngles(after);
        assertEquals(beforeLook.yawDegrees(), settled.yawDegrees(), 0.001F,
                "release should not add mouse after-spin");
        assertEquals(beforeLook.pitchDegrees(), settled.pitchDegrees(), 0.001F,
                "release should not add mouse after-spin");
        assertTrue(Math.abs(after.wx()) < 0.001F && Math.abs(after.wy()) < 0.001F,
                "visual inertia rates should decay while the attitude stays put");
    }

    @Test
    void freeRollWorksAroundLocalForwardAtAnyLookAngle() {
        ZeroGravityOrientation.Pose pose =
                ZeroGravityOrientation.viewPose(20.0F, 40.0F);
        ZeroGravityOrientation.LookAngles before = ZeroGravityOrientation.lookAngles(pose);
        for (int tick = 0; tick < 30; tick++) {
            pose = ZeroGravityOrientation.stepFree(pose, 1.0, DAMPING, MAX_SPEED, true);
        }
        ZeroGravityOrientation.LookAngles after = ZeroGravityOrientation.lookAngles(pose);
        assertEquals(before.yawDegrees(), after.yawDegrees(), 0.05F);
        assertEquals(before.pitchDegrees(), after.pitchDegrees(), 0.05F);
        assertTrue(Math.abs(ZeroGravityTumble.wrapDegrees(
                ZeroGravityOrientation.euler(pose).roll())) > 5.0F,
                "roll should visibly bank the body around its forward axis");
        assertEquals(1.0F, quaternionLength(pose), 1.0E-5F);
    }

    @Test
    void autoBrakeStopsResidualRollButNeverLevelsTheBody() {
        ZeroGravityOrientation.Pose pose =
                ZeroGravityOrientation.viewPose(25.0F, -35.0F);
        for (int tick = 0; tick < 30; tick++) {
            pose = ZeroGravityOrientation.stepFree(pose, 1.0, DAMPING, MAX_SPEED, true);
        }
        for (int tick = 0; tick < 400; tick++) {
            pose = ZeroGravityOrientation.stepFree(pose, 0.0, DAMPING, MAX_SPEED, true);
        }
        assertTrue(ZeroGravityOrientation.angularSpeed(pose) < 0.05F,
                "auto-braking should remove residual roll quickly");
        float heldRoll = ZeroGravityTumble.wrapDegrees(
                ZeroGravityOrientation.euler(pose).roll());
        assertTrue(Math.abs(heldRoll) > 5.0F,
                "auto-braking must hold the rolled attitude, got " + heldRoll);
        ZeroGravityOrientation.LookAngles angles = ZeroGravityOrientation.lookAngles(pose);
        assertEquals(25.0F, angles.pitchDegrees(), 0.05F);
        assertEquals(-35.0F, ZeroGravityTumble.wrapDegrees(angles.yawDegrees()), 0.05F);
        for (int tick = 0; tick < 100; tick++) {
            pose = ZeroGravityOrientation.stepFree(pose, 0.0, DAMPING, MAX_SPEED, true);
        }
        assertEquals(heldRoll, ZeroGravityTumble.wrapDegrees(
                ZeroGravityOrientation.euler(pose).roll()), 0.05F);
        assertEquals(1.0F, quaternionLength(pose), 1.0E-5F);
    }

    @Test
    void bodyRelativeComposesBackToWorldAttitudeAndNlerpTakesShortestArc() {
        ZeroGravityOrientation.Pose world =
                ZeroGravityOrientation.viewPose(15.0F, 60.0F);
        ZeroGravityOrientation.Pose relative =
                ZeroGravityOrientation.bodyRelative(world, 25.0F);
        ZeroGravityTumble.Angles relativeAngles = ZeroGravityOrientation.euler(relative);
        assertEquals(-35.0F, ZeroGravityTumble.wrapDegrees(relativeAngles.yaw()), 0.05F);
        assertEquals(1.0F, quaternionLength(relative), 1.0E-5F);

        ZeroGravityOrientation.Pose halfway = ZeroGravityOrientation.nlerp(
                ZeroGravityOrientation.fromEuler(0.0F, 0.0F, 170.0F),
                ZeroGravityOrientation.fromEuler(0.0F, 0.0F, -170.0F), 0.5F);
        assertEquals(180.0F, Math.abs(ZeroGravityTumble.wrapDegrees(
                ZeroGravityOrientation.rollDegrees(halfway))), 0.05F);
        assertEquals(1.0F, quaternionLength(halfway), 1.0E-5F);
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
