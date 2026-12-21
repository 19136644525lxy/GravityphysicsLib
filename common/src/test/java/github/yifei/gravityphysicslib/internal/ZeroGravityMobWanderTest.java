package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZeroGravityMobWanderTest {
    private static final long MOST = 0x123456789ABCDEFL;
    private static final long LEAST = 0x0FEDCBA987654321L;
    private static final double THRUST = 0.05;

    @Test
    void impulsesFollowDeterministicSchedule() {
        int offset = ZeroGravityMobWander.offset(MOST, LEAST);
        int count = 0;
        for (int tick = 0; tick < ZeroGravityMobWander.INTERVAL_TICKS * 3; tick++) {
            boolean expected = tick >= offset
                    && (tick - offset) % ZeroGravityMobWander.INTERVAL_TICKS == 0;
            assertEquals(expected, ZeroGravityMobWander.isImpulseTick(MOST, LEAST, tick));
            if (expected) {
                assertNotNull(ZeroGravityMobWander.impulse(MOST, LEAST, tick, THRUST));
                count++;
            } else {
                assertNull(ZeroGravityMobWander.impulse(MOST, LEAST, tick, THRUST));
            }
        }
        assertTrue(count >= 2);
    }

    @Test
    void impulseIsDeterministicAndBounded() {
        int tick = ZeroGravityMobWander.offset(MOST, LEAST);
        ZeroGravityMobWander.Impulse first = ZeroGravityMobWander.impulse(MOST, LEAST, tick, THRUST);
        ZeroGravityMobWander.Impulse second = ZeroGravityMobWander.impulse(MOST, LEAST, tick, THRUST);

        assertNotNull(first);
        assertEquals(first, second);
        double length = first.length();
        assertTrue(length >= THRUST * ZeroGravityMobWander.MIN_IMPULSE_SCALE - 1.0E-9);
        assertTrue(length <= THRUST * ZeroGravityMobWander.MAX_IMPULSE_SCALE + 1.0E-9);
        assertTrue(Math.abs(first.y()) / length <= ZeroGravityMobWander.VERTICAL_FRACTION + 1.0E-9);
    }

    @Test
    void disabledOrInvalidThrustProducesNoImpulse() {
        int tick = ZeroGravityMobWander.offset(MOST, LEAST);

        assertNull(ZeroGravityMobWander.impulse(MOST, LEAST, tick, 0.0));
        assertNull(ZeroGravityMobWander.impulse(MOST, LEAST, tick, -0.1));
        assertNull(ZeroGravityMobWander.impulse(MOST, LEAST, tick, Double.NaN));
    }

    @Test
    void differentImpulseTicksVaryDirection() {
        UUID uuid = new UUID(MOST, LEAST);
        Set<String> directions = new HashSet<>();
        int offset = ZeroGravityMobWander.offset(MOST, LEAST);
        for (int cycle = 0; cycle < 8; cycle++) {
            int tick = offset + cycle * ZeroGravityMobWander.INTERVAL_TICKS;
            ZeroGravityMobWander.Impulse impulse = ZeroGravityMobWander.impulse(
                    MOST, LEAST, tick, THRUST);
            assertNotNull(impulse);
            directions.add(String.format("%.4f,%.4f", impulse.x(), impulse.z()));
        }
        assertTrue(directions.size() > 1);
        assertEquals(uuid.getMostSignificantBits(), MOST);
    }
}
