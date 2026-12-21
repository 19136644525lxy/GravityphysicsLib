package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZeroGravitySpinTest {
    @Test
    void seededStateIsDeterministicAndBounded() {
        UUID uuid = UUID.fromString("5dfd2f3e-9f0b-4c1a-8d37-0b5b6d8f2e11");
        ZeroGravitySpin.State first = ZeroGravitySpin.seeded(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits());
        ZeroGravitySpin.State second = ZeroGravitySpin.seeded(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits());

        assertEquals(first, second);
        assertFinite(first);
        assertTrue(Math.abs(first.rollRate()) >= 0.8F);
        assertTrue(Math.abs(first.rollRate()) <= 2.6F);
        assertTrue(Math.abs(first.pitch()) <= ZeroGravitySpin.MAX_PITCH_DEGREES);
        assertTrue(first.roll() >= -180.0F && first.roll() < 180.0F);
    }

    @Test
    void stepAppliesDampingTorqueAndBouncesPitch() {
        ZeroGravitySpin.State state = new ZeroGravitySpin.State(
                59.5F, 10.0F, 170.0F, 3.0F, 0.0F, 1.0F);
        ZeroGravitySpin.State bounced = ZeroGravitySpin.step(
                state, 0.5, 0.0, 0.0, 1.0, 5.0);

        assertEquals(ZeroGravitySpin.MAX_PITCH_DEGREES, bounced.pitch());
        assertTrue(bounced.pitchRate() < 0.0F);
        assertTrue(bounced.roll() >= -180.0F);
        assertTrue(bounced.roll() < 180.0F);
        assertFinite(bounced);

        ZeroGravitySpin.State damped = ZeroGravitySpin.step(
                state, 0.0, 0.0, 0.0, 0.9, 5.0);
        assertTrue(Math.abs(damped.rollRate()) < Math.abs(state.rollRate()));
        assertTrue(Math.abs(damped.pitchRate()) <= 5.0F);
    }

    @Test
    void extrapolateIsBoundedAndHandlesInvalidInput() {
        ZeroGravitySpin.State state = new ZeroGravitySpin.State(
                0.0F, 0.0F, 170.0F, 1.0F, 0.2F, 2.0F);
        ZeroGravitySpin.State oneTick = ZeroGravitySpin.extrapolate(state, 1.0F, 5.0);
        assertEquals(1.0F, oneTick.pitch(), 0.001F);
        assertEquals(0.2F, oneTick.yaw(), 0.001F);
        assertEquals(172.0F, oneTick.roll(), 0.001F);

        ZeroGravitySpin.State bounded = ZeroGravitySpin.extrapolate(
                state, 1000.0F, 5.0);
        assertEquals(10.0F, bounded.pitch(), 0.001F);
        assertFinite(bounded);

        assertEquals(state, ZeroGravitySpin.extrapolate(state, Float.NaN, 5.0));
        assertEquals(state, ZeroGravitySpin.extrapolate(state, -2.0F, 5.0));
        ZeroGravitySpin.State capped = ZeroGravitySpin.extrapolate(
                new ZeroGravitySpin.State(0.0F, 0.0F, 0.0F, 4.5F, 0.0F, 0.0F),
                1.0F, 1000.0);
        assertEquals(ZeroGravitySpin.MAX_RATE_DEGREES_PER_TICK,
                capped.pitchRate(), 0.001);
    }

    @Test
    void playerSeedStartsMostlyUprightAndIsDeterministic() {
        UUID uuid = UUID.fromString("5dfd2f3e-9f0b-4c1a-8d37-0b5b6d8f2e11");
        ZeroGravitySpin.State first = ZeroGravitySpin.seededPlayer(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits());
        ZeroGravitySpin.State second = ZeroGravitySpin.seededPlayer(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits());

        assertEquals(first, second);
        assertEquals(0.0F, first.yaw(), 0.0F);
        assertEquals(0.0F, first.yawRate(), 0.0F);
        assertTrue(Math.abs(first.pitch()) <= 6.0F);
        assertTrue(Math.abs(first.roll()) <= 18.0F);
        assertTrue(Math.abs(first.rollRate()) >= 0.3F);
        assertTrue(Math.abs(first.rollRate()) <= 0.9F);
        assertFinite(first);
    }

    @Test
    void playerTorqueIsBoundedAndRightsItself() {
        UUID uuid = UUID.fromString("5dfd2f3e-9f0b-4c1a-8d37-0b5b6d8f2e11");
        ZeroGravitySpin.State state = ZeroGravitySpin.seededPlayer(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits());
        for (int tick = 0; tick < 80; tick++) {
            state = ZeroGravitySpin.stepPlayer(state, 0.0, 0.12);
        }
        assertFinite(state);
        assertTrue(Math.abs(state.pitch()) <= ZeroGravitySpin.PLAYER_MAX_PITCH_DEGREES);
        assertTrue(Math.abs(state.roll()) <= ZeroGravitySpin.PLAYER_MAX_ROLL_DEGREES);
        assertTrue(Math.abs(state.pitchRate())
                <= ZeroGravitySpin.PLAYER_MAX_RATE_DEGREES_PER_TICK);
        assertTrue(Math.abs(state.rollRate())
                <= ZeroGravitySpin.PLAYER_MAX_RATE_DEGREES_PER_TICK);

        for (int tick = 0; tick < 800; tick++) {
            state = ZeroGravitySpin.stepPlayer(state, 0.0, 0.0);
        }
        assertFinite(state);
        assertTrue(Math.abs(state.pitch()) < 1.5F);
        assertTrue(Math.abs(state.roll()) < 1.5F);
    }

    @Test
    void playerExtrapolationMatchesRepeatedIdleSteps() {
        UUID uuid = UUID.fromString("5dfd2f3e-9f0b-4c1a-8d37-0b5b6d8f2e11");
        ZeroGravitySpin.State start = ZeroGravitySpin.seededPlayer(
                uuid.getMostSignificantBits(), uuid.getLeastSignificantBits());
        ZeroGravitySpin.State expected = start;
        for (int tick = 0; tick < 4; tick++) {
            expected = ZeroGravitySpin.stepPlayer(expected, 0.0, 0.0);
        }
        ZeroGravitySpin.State extrapolated = ZeroGravitySpin.extrapolatePlayer(start, 4.0F);
        assertEquals(expected.pitch(), extrapolated.pitch(), 0.001F);
        assertEquals(expected.roll(), extrapolated.roll(), 0.001F);
        assertEquals(expected.yaw(), extrapolated.yaw(), 0.001F);
        assertEquals(expected.pitchRate(), extrapolated.pitchRate(), 0.001F);
        assertEquals(expected.rollRate(), extrapolated.rollRate(), 0.001F);

        assertFinite(ZeroGravitySpin.extrapolatePlayer(start, 0.5F));
        assertFinite(ZeroGravitySpin.extrapolatePlayer(start, 1000.0F));
        assertEquals(start, ZeroGravitySpin.extrapolatePlayer(start, Float.NaN));
        assertEquals(start, ZeroGravitySpin.extrapolatePlayer(start, -1.0F));
    }

    @Test
    void playerTargetPitchFollowsViewAndStaysClamped() {
        assertEquals(15.0F,
                ZeroGravitySpin.playerTargetPitch(15.0F, 0.0F), 0.001F);
        assertEquals(-30.0F,
                ZeroGravitySpin.playerTargetPitch(-45.0F, 0.0F), 0.001F);
        assertEquals(ZeroGravitySpin.PLAYER_MAX_PITCH_DEGREES,
                ZeroGravitySpin.playerTargetPitch(80.0F, 8.0F), 0.001F);
        assertEquals(-ZeroGravitySpin.PLAYER_MAX_PITCH_DEGREES,
                ZeroGravitySpin.playerTargetPitch(-80.0F, -8.0F), 0.001F);
        assertEquals(-4.0F,
                ZeroGravitySpin.playerTargetPitch(10.0F, -14.0F), 0.001F);
        assertEquals(0.0F,
                ZeroGravitySpin.playerTargetPitch(Float.NaN, 0.0F), 0.001F);
    }

    private static void assertFinite(ZeroGravitySpin.State state) {
        assertTrue(Float.isFinite(state.pitch()));
        assertTrue(Float.isFinite(state.yaw()));
        assertTrue(Float.isFinite(state.roll()));
        assertTrue(Float.isFinite(state.pitchRate()));
        assertTrue(Float.isFinite(state.yawRate()));
        assertTrue(Float.isFinite(state.rollRate()));
        assertTrue(Math.abs(state.pitch()) <= ZeroGravitySpin.MAX_PITCH_DEGREES);
        assertTrue(state.yaw() >= -180.0F && state.yaw() < 180.0F);
        assertTrue(state.roll() >= -180.0F && state.roll() < 180.0F);
    }
}
