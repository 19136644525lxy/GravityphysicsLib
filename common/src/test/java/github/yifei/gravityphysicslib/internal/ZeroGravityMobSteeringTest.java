package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZeroGravityMobSteeringTest {
    @Test
    void navigationFlagsSelectMobilityProfiles() {
        assertEquals(ZeroGravityMobSteering.Mobility.GROUND,
                ZeroGravityMobSteering.classify(false, false));
        assertEquals(ZeroGravityMobSteering.Mobility.FLYING,
                ZeroGravityMobSteering.classify(true, false));
        assertEquals(ZeroGravityMobSteering.Mobility.AQUATIC,
                ZeroGravityMobSteering.classify(true, true));
        assertEquals(ZeroGravityMobSteering.Mobility.AQUATIC,
                ZeroGravityMobSteering.classify(false, true));

        for (ZeroGravityMobSteering.Mobility mobility : ZeroGravityMobSteering.Mobility.values()) {
            assertTrue(ZeroGravityMobSteering.maxSpeed(mobility) > 0.0);
            assertTrue(ZeroGravityMobSteering.maxSpeed(mobility) <= 0.35);
            assertTrue(ZeroGravityMobSteering.thrustScale(mobility) > 0.0);
        }
        assertTrue(ZeroGravityMobSteering.maxSpeed(ZeroGravityMobSteering.Mobility.FLYING)
                > ZeroGravityMobSteering.maxSpeed(ZeroGravityMobSteering.Mobility.GROUND));
    }

    @Test
    void avoidanceFanStartsWithNormalizedGoalAndKeepsUnitLength() {
        List<ZeroGravityMobSteering.Direction> directions =
                ZeroGravityMobSteering.avoidanceDirections(3.0, 4.0, 0.0);
        assertEquals(8, directions.size());

        ZeroGravityMobSteering.Direction first = directions.get(0);
        assertEquals(0.6, first.x(), 1.0E-9);
        assertEquals(0.8, first.y(), 1.0E-9);
        assertEquals(0.0, first.z(), 1.0E-9);
        for (ZeroGravityMobSteering.Direction direction : directions) {
            double length = Math.sqrt(direction.x() * direction.x()
                    + direction.y() * direction.y() + direction.z() * direction.z());
            assertEquals(1.0, length, 1.0E-9);
        }
    }

    @Test
    void degenerateAndVerticalDirectionsAreHandled() {
        assertTrue(ZeroGravityMobSteering.avoidanceDirections(0.0, 0.0, 0.0).isEmpty());
        assertTrue(ZeroGravityMobSteering.avoidanceDirections(Double.NaN, 0.0, 0.0).isEmpty());

        List<ZeroGravityMobSteering.Direction> vertical =
                ZeroGravityMobSteering.avoidanceDirections(0.0, 1.0, 0.0);
        assertEquals(8, vertical.size());
        for (ZeroGravityMobSteering.Direction direction : vertical) {
            assertTrue(Double.isFinite(direction.x()));
            assertTrue(Double.isFinite(direction.y()));
            assertTrue(Double.isFinite(direction.z()));
        }
        assertEquals(1.0, vertical.get(0).y(), 1.0E-9);
    }

    @Test
    void lazyFanMatchesTheFullListAndRejectsUnknownIndexes() {
        ZeroGravityMobSteering.Frame frame = ZeroGravityMobSteering.frame(3.0, 4.0, 0.0);
        assertNotNull(frame);
        List<ZeroGravityMobSteering.Direction> fan =
                ZeroGravityMobSteering.avoidanceDirections(3.0, 4.0, 0.0);
        for (int index = 0; index < ZeroGravityMobSteering.AVOIDANCE_DIRECTION_COUNT; index++) {
            assertEquals(fan.get(index), ZeroGravityMobSteering.avoidanceDirection(frame, index));
        }
        assertNull(ZeroGravityMobSteering.avoidanceDirection(
                frame, ZeroGravityMobSteering.AVOIDANCE_DIRECTION_COUNT));
        assertNull(ZeroGravityMobSteering.avoidanceDirection(null, 0));
        assertNull(ZeroGravityMobSteering.frame(0.0, 0.0, 0.0));
    }
}
