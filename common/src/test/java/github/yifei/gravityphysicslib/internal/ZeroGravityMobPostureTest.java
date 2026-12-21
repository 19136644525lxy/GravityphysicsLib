package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ZeroGravityMobPostureTest {
    @Test
    void yawFollowsMinecraftsPlusZConvention() {
        assertEquals(0.0F, ZeroGravityMobPosture.yawTowards(0.0, 0.0, 1.0, 17.0F), 1.0E-4F);
        assertEquals(-90.0F, ZeroGravityMobPosture.yawTowards(1.0, 0.0, 0.0, 17.0F), 1.0E-4F);
        assertEquals(90.0F, ZeroGravityMobPosture.yawTowards(-1.0, 0.0, 0.0, 17.0F), 1.0E-4F);
        assertEquals(180.0F, Math.abs(ZeroGravityMobPosture.yawTowards(
                0.0, 0.0, -1.0, 17.0F)), 1.0E-4F);
        assertEquals(17.0F, ZeroGravityMobPosture.yawTowards(0.0, 1.0, 0.0, 17.0F), 1.0E-4F);
    }

    @Test
    void pitchLooksUpAndIsClamped() {
        assertEquals(0.0F, ZeroGravityMobPosture.pitchTowards(0.0, 0.0, 1.0, 9.0F), 1.0E-4F);
        assertEquals(-45.0F, ZeroGravityMobPosture.pitchTowards(0.0, 1.0, 1.0, 9.0F), 1.0E-4F);
        assertEquals(-ZeroGravityMobPosture.MAX_PITCH_DEGREES,
                ZeroGravityMobPosture.pitchTowards(0.0, 1.0, 0.0, 9.0F), 1.0E-4F);
        assertEquals(ZeroGravityMobPosture.MAX_PITCH_DEGREES,
                ZeroGravityMobPosture.pitchTowards(0.0, -1.0, 0.0, 9.0F), 1.0E-4F);
        assertEquals(9.0F, ZeroGravityMobPosture.pitchTowards(0.0, 0.0, 0.0, 9.0F), 1.0E-4F);
        assertEquals(9.0F, ZeroGravityMobPosture.pitchTowards(
                Double.NaN, 0.0, 0.0, 9.0F), 1.0E-4F);
    }
}
