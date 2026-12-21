package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZeroGravityTumbleTest {
    @Test
    void anglesAreDeterministicForSameUuidAndAge() {
        UUID uuid = UUID.fromString("8f2e4b3a-6c1d-4f57-9a26-0d1c7e5b4a90");
        ZeroGravityTumble.Angles first = ZeroGravityTumble.angles(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), 42.5F);
        ZeroGravityTumble.Angles second = ZeroGravityTumble.angles(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), 42.5F);

        assertEquals(first, second);
        assertTrue(first.pitch() != 0.0F || first.roll() != 0.0F || first.yaw() != 0.0F);
    }

    @Test
    void anglesStayInsideBoundsAndChangeOverTime() {
        UUID uuid = UUID.fromString("f1c2a930-7b46-4c8d-8e15-2a6b9d0c3f77");
        ZeroGravityTumble.Angles previous = ZeroGravityTumble.angles(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), 0.0F);
        boolean changed = false;
        for (float age = 3.5F; age <= 600.0F; age += 17.25F) {
            ZeroGravityTumble.Angles angles = ZeroGravityTumble.angles(
                    uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), age);
            assertTrue(Float.isFinite(angles.pitch()));
            assertTrue(Float.isFinite(angles.roll()));
            assertTrue(Float.isFinite(angles.yaw()));
            assertTrue(Math.abs(angles.pitch()) <= ZeroGravityTumble.MAX_PITCH_DEGREES + 0.001F);
            assertTrue(Math.abs(angles.yaw()) <= ZeroGravityTumble.MAX_YAW_DEGREES + 0.001F);
            assertTrue(angles.roll() >= -180.0F && angles.roll() < 180.0F);
            if (!angles.equals(previous)) {
                changed = true;
            }
            previous = angles;
        }
        assertTrue(changed);
    }

    @Test
    void nonFiniteAgeYieldsZeroAndWrapHandlesBoundaries() {
        UUID uuid = UUID.randomUUID();
        ZeroGravityTumble.Angles zero = new ZeroGravityTumble.Angles(0.0F, 0.0F, 0.0F);
        assertEquals(zero, ZeroGravityTumble.angles(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), Float.NaN));
        assertEquals(zero, ZeroGravityTumble.angles(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(),
                Float.POSITIVE_INFINITY));

        assertEquals(0.0F, ZeroGravityTumble.wrapDegrees(360.0F));
        assertEquals(-90.0F, ZeroGravityTumble.wrapDegrees(270.0F));
        assertEquals(90.0F, ZeroGravityTumble.wrapDegrees(-270.0F));
        assertEquals(179.0F, ZeroGravityTumble.wrapDegrees(179.0F));
    }

    @Test
    void cameraRollIsDeterministicBoundedAndContinuous() {
        UUID uuid = UUID.fromString("2e9b1d44-52c6-4f4e-a7d1-68a4f0c15b3a");
        float first = ZeroGravityTumble.cameraRoll(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), 10.0F);
        float second = ZeroGravityTumble.cameraRoll(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), 10.0F);
        float later = ZeroGravityTumble.cameraRoll(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), 10.5F);
        assertEquals(first, second);
        assertTrue(Float.isFinite(first));
        assertTrue(first >= -180.0F && first < 180.0F);
        assertTrue(later != first);
        assertEquals(0.0F, ZeroGravityTumble.cameraRoll(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(), Float.NaN));
        assertEquals(0.0F, ZeroGravityTumble.cameraRoll(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits(),
                Float.POSITIVE_INFINITY));
    }
}
