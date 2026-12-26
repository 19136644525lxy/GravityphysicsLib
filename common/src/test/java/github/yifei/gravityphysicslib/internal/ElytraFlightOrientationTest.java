package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElytraFlightOrientationTest {
    private static final double DAMPING = ElytraFlightOrientation.DEFAULT_YAW_DAMPING;
    private static final double MAX_SPEED = ElytraFlightOrientation.DEFAULT_MAX_YAW_SPEED;
    private static final ZeroGravityOrientation.Pose FORWARD =
            ZeroGravityOrientation.viewPose(0.0F, 0.0F);

    @Test
    void rightMouseBanksRightWingDownWithoutChangingNoseDirection() {
        ZeroGravityOrientation.Pose banked = ElytraFlightOrientation.steer(FORWARD, 10.0, 0.0);
        double[] right = rotate(banked, 1.0, 0.0, 0.0);
        double[] forwardBefore = rotate(FORWARD, 0.0, 0.0, -1.0);
        double[] forwardAfter = rotate(banked, 0.0, 0.0, -1.0);

        assertTrue(right[1] < -0.2, "right wing should tilt below the horizon: " + right[1]);
        assertVectorEquals(forwardBefore, forwardAfter, 1.0E-5);
        ZeroGravityOrientation.LookAngles look = ZeroGravityOrientation.lookAngles(banked);
        assertEquals(0.0F, look.yawDegrees(), 1.0E-4F);
        assertEquals(0.0F, look.pitchDegrees(), 1.0E-4F);
        assertTrue(banked.wz() < 0.0F, "banking rate should drive the inertia animation");
    }

    @Test
    void verticalMousePitchesDownAroundTheAlreadyBankedRightAxis() {
        ZeroGravityOrientation.Pose banked = ElytraFlightOrientation.steer(FORWARD, 10.0, 0.0);
        ZeroGravityOrientation.Pose pushed = ElytraFlightOrientation.steer(banked, 0.0, 10.0);
        double[] before = rotate(banked, 0.0, 0.0, -1.0);
        double[] after = rotate(pushed, 0.0, 0.0, -1.0);

        assertTrue(after[1] < before[1] - 0.15, "positive vertical mouse should lower the nose");
        assertTrue(after[0] > 0.02, "the banked right axis should also introduce a turning component");
        assertTrue(ZeroGravityOrientation.lookAngles(pushed).pitchDegrees() > 10.0F);
        assertTrue(pushed.wx() < 0.0F, "pitch rate should feed the animation without re-applying look");
    }

    @Test
    void strafeKeysYawRightAndLeftSmoothlyWithOppositeRates() {
        ZeroGravityOrientation.Pose right = ElytraFlightOrientation.stepYaw(
                FORWARD, 1.0, DAMPING, MAX_SPEED, false);
        ZeroGravityOrientation.Pose left = ElytraFlightOrientation.stepYaw(
                FORWARD, -1.0, DAMPING, MAX_SPEED, false);

        assertTrue(right.wy() < 0.0F);
        assertTrue(ZeroGravityOrientation.lookAngles(right).yawDegrees() > 0.0F);
        assertTrue(left.wy() > 0.0F);
        assertTrue(ZeroGravityOrientation.lookAngles(left).yawDegrees() < 0.0F);
        assertEquals(0.0F, right.wx(), 1.0E-5F);
        assertEquals(0.0F, right.wz(), 1.0E-5F);
    }

    @Test
    void yawAcceleratesToConfiguredCapAndReleaseOnlyBrakesResidualSpin() {
        ZeroGravityOrientation.Pose pose = ElytraFlightOrientation.steer(FORWARD, 12.0, 0.0);
        double[] bankedUp = rotate(pose, 0.0, 1.0, 0.0);
        for (int tick = 0; tick < 60; tick++) {
            pose = ElytraFlightOrientation.stepYaw(pose, 1.0, DAMPING, MAX_SPEED, true);
            assertTrue(Math.abs(pose.wy()) <= MAX_SPEED + 1.0E-4);
            assertUnit(pose);
        }
        assertTrue(pose.wy() < -2.5F, "held steering should reach a brisk turn rate");
        assertVectorEquals(bankedUp, rotate(pose, 0.0, 1.0, 0.0), 1.0E-4);

        ZeroGravityOrientation.Pose braked = ElytraFlightOrientation.stepYaw(
                pose, 0.0, DAMPING, MAX_SPEED, true);
        ZeroGravityOrientation.Pose coasting = ElytraFlightOrientation.stepYaw(
                pose, 0.0, DAMPING, MAX_SPEED, false);
        assertTrue(Math.abs(braked.wy()) < Math.abs(coasting.wy()));
        for (int tick = 0; tick < 120; tick++) {
            braked = ElytraFlightOrientation.stepYaw(braked, 0.0, DAMPING, MAX_SPEED, true);
        }
        assertTrue(Math.abs(braked.wy()) < 0.001F, "released yaw should settle instead of spinning on");
        assertVectorEquals(bankedUp, rotate(braked, 0.0, 1.0, 0.0), 1.0E-3);
        assertTrue(braked.wy() > -0.001F,
                "residual yaw should stop without an opposite-direction spring");
        assertUnit(braked);
    }

    @Test
    void mouseRatesAreAnimationFeedbackNotASecondSteeringIntegration() {
        ZeroGravityOrientation.Pose banked = ElytraFlightOrientation.steer(FORWARD, 10.0, 8.0);
        ZeroGravityOrientation.Pose held = banked;
        for (int tick = 0; tick < 40; tick++) {
            held = ElytraFlightOrientation.stepYaw(held, 0.0, DAMPING, MAX_SPEED, true);
        }

        assertOrientationEquals(banked, held, 1.0E-4F);
        assertEquals(0.0F, held.wy(), 1.0E-6F);
        assertTrue(Math.abs(held.wx()) < 0.001F && Math.abs(held.wz()) < 0.001F);
    }

    @Test
    void invalidInputIsIgnoredAndNeverProducesInvalidAttitude() {
        ZeroGravityOrientation.Pose badMouse = ElytraFlightOrientation.steer(
                FORWARD, Double.NaN, Double.POSITIVE_INFINITY);
        assertPoseEquals(FORWARD, badMouse, 1.0E-5F);

        ZeroGravityOrientation.Pose badKeys = ElytraFlightOrientation.stepYaw(
                FORWARD, Double.NaN, Double.NaN, Double.NaN, true);
        assertPoseEquals(FORWARD, badKeys, 1.0E-5F);
        assertFinite(badKeys);
    }

    @Test
    void neutralPoseUsesTheVanillaProneGlideBasis() {
        ZeroGravityOrientation.Pose model =
                ElytraFlightOrientation.toProneModelPose(FORWARD);

        // PlayerModel +Y is the head/nose and points along the glide forward
        // vector. The dorsal +Z axis faces the sky and the wings lie flat.
        assertVectorEquals(new double[] { 0.0, 0.0, 1.0 },
                rotate(model, 0.0, 1.0, 0.0), 1.0E-5);
        assertVectorEquals(new double[] { 0.0, 1.0, 0.0 },
                rotate(model, 0.0, 0.0, 1.0), 1.0E-5);
        assertVectorEquals(new double[] { -1.0, 0.0, 0.0 },
                rotate(model, 1.0, 0.0, 0.0), 1.0E-5);
        assertUnit(model);
        assertFinite(model);
    }

    @Test
    void bankingRotatesTheProneWingsWithoutRotatingTheNoseOutOfFlight() {
        ZeroGravityOrientation.Pose banked =
                ElytraFlightOrientation.steer(FORWARD, 10.0, 0.0);
        ZeroGravityOrientation.Pose model =
                ElytraFlightOrientation.toProneModelPose(banked);

        assertEquals(banked.wx(), model.wx(), 1.0E-6F);
        assertEquals(banked.wy(), model.wy(), 1.0E-6F);
        assertEquals(banked.wz(), model.wz(), 1.0E-6F);
        assertVectorEquals(rotate(banked, 0.0, 0.0, -1.0),
                rotate(model, 0.0, 1.0, 0.0), 1.0E-5);
        double[] rightWing = rotate(model, 1.0, 0.0, 0.0);
        assertTrue(rightWing[1] < -0.2, "the model's right wing should descend");
        assertUnit(model);
    }

    @Test
    void pitchingTheBankedGliderTiltsBothWingsAndItsProneNoseTogether() {
        ZeroGravityOrientation.Pose banked =
                ElytraFlightOrientation.steer(FORWARD, 10.0, 0.0);
        ZeroGravityOrientation.Pose pushed =
                ElytraFlightOrientation.steer(banked, 0.0, 10.0);
        ZeroGravityOrientation.Pose model =
                ElytraFlightOrientation.toProneModelPose(pushed);

        double[] nose = rotate(model, 0.0, 1.0, 0.0);
        double[] rightWing = rotate(model, 1.0, 0.0, 0.0);
        double[] leftWing = rotate(model, -1.0, 0.0, 0.0);
        assertVectorEquals(rotate(pushed, 0.0, 0.0, -1.0), nose, 1.0E-5);
        assertTrue(nose[1] < -0.15, "the prone nose should descend");
        assertTrue(rightWing[1] < leftWing[1],
                "banking must keep the right wing below the left");
        assertVectorEquals(new double[] { -rightWing[0], -rightWing[1], -rightWing[2] },
                leftWing, 1.0E-5);
        assertUnit(model);
    }

    private static double[] rotate(ZeroGravityOrientation.Pose pose,
                                   double vx, double vy, double vz) {
        double x = pose.x();
        double y = pose.y();
        double z = pose.z();
        double w = pose.w();
        // v' = v + 2 * cross(q.xyz, cross(q.xyz, v) + w * v)
        double cx = y * vz - z * vy; // cross(q.xyz, v)
        double cy = z * vx - x * vz;
        double cz = x * vy - y * vx;
        double tx = cx + w * vx; // cross(q.xyz, v) + w * v
        double ty = cy + w * vy;
        double tz = cz + w * vz;
        double crossX = y * tz - z * ty;
        double crossY = z * tx - x * tz;
        double crossZ = x * ty - y * tx;
        return new double[] { vx + 2.0 * crossX, vy + 2.0 * crossY, vz + 2.0 * crossZ };
    }

    private static void assertUnit(ZeroGravityOrientation.Pose pose) {
        double length = Math.sqrt((double) pose.x() * pose.x() + (double) pose.y() * pose.y()
                + (double) pose.z() * pose.z() + (double) pose.w() * pose.w());
        assertEquals(1.0, length, 1.0E-5, "attitude quaternion must stay normalized");
        assertFinite(pose);
    }

    private static void assertFinite(ZeroGravityOrientation.Pose pose) {
        assertTrue(Float.isFinite(pose.x()) && Float.isFinite(pose.y())
                && Float.isFinite(pose.z()) && Float.isFinite(pose.w())
                && Float.isFinite(pose.wx()) && Float.isFinite(pose.wy())
                && Float.isFinite(pose.wz()));
    }

    private static void assertVectorEquals(double[] expected, double[] actual, double tolerance) {
        assertEquals(expected[0], actual[0], tolerance);
        assertEquals(expected[1], actual[1], tolerance);
        assertEquals(expected[2], actual[2], tolerance);
    }

    private static void assertPoseEquals(ZeroGravityOrientation.Pose expected,
                                         ZeroGravityOrientation.Pose actual, float tolerance) {
        assertOrientationEquals(expected, actual, tolerance);
        assertEquals(expected.wx(), actual.wx(), tolerance);
        assertEquals(expected.wy(), actual.wy(), tolerance);
        assertEquals(expected.wz(), actual.wz(), tolerance);
    }

    private static void assertOrientationEquals(ZeroGravityOrientation.Pose expected,
                                                ZeroGravityOrientation.Pose actual,
                                                float tolerance) {
        assertEquals(expected.x(), actual.x(), tolerance);
        assertEquals(expected.y(), actual.y(), tolerance);
        assertEquals(expected.z(), actual.z(), tolerance);
        assertEquals(expected.w(), actual.w(), tolerance);
    }
}
