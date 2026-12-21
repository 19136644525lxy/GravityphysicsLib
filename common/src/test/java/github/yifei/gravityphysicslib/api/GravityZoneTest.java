package github.yifei.gravityphysicslib.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GravityZoneTest {
    @Test
    void containsChecksTheSphereIncludingItsBoundary() {
        GravityZone zone = new GravityZone("low", 10.0, 64.0, -5.0, 4.0, GravityPresets.MOON);

        assertTrue(zone.contains(10.0, 64.0, -5.0));
        assertTrue(zone.contains(14.0, 64.0, -5.0));
        assertTrue(zone.contains(12.0, 66.0, -3.0));
        assertFalse(zone.contains(14.1, 64.0, -5.0));
        assertFalse(zone.contains(10.0, 68.5, -5.0));
    }

    @Test
    void rejectsInvalidZoneDefinitions() {
        assertThrows(IllegalArgumentException.class,
                () -> new GravityZone(" ", 0, 0, 0, 1, GravityPresets.MOON));
        assertThrows(IllegalArgumentException.class,
                () -> new GravityZone("bad", Double.NaN, 0, 0, 1, GravityPresets.MOON));
        assertThrows(IllegalArgumentException.class,
                () -> new GravityZone("bad", 0, 0, 0, 0, GravityPresets.MOON));
        assertThrows(NullPointerException.class,
                () -> new GravityZone("bad", 0, 0, 0, 1, null));
    }

    @Test
    void withStateKeepsTheZoneGeometry() {
        GravityZone zone = new GravityZone("low", 1.0, 2.0, 3.0, 5.0, GravityPresets.EARTH);
        GravityZone updated = zone.withState(GravityPresets.ZERO_G);

        assertTrue(updated.contains(1.0, 2.0, 3.0));
        assertTrue(updated.contains(6.0, 2.0, 3.0));
        assertFalse(updated.contains(6.1, 2.0, 3.0));
    }
}
