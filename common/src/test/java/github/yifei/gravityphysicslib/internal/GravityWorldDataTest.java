package github.yifei.gravityphysicslib.internal;

import github.yifei.gravityphysicslib.api.GravityOptions;
import github.yifei.gravityphysicslib.api.GravityPhysics;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GravityWorldDataTest {
    @Test
    void defaultsSurviveTheCodecRoundTrip() {
        GravityWorldData data = new GravityWorldData();
        data.setActive(true);
        data.setGlobalDefault(new GravityWorldData.StoredDefault("earth", 1.0));
        data.setDimensionDefault("minecraft:the_nether",
                new GravityWorldData.StoredDefault("custom", 0.5));

        Tag encoded = GravityWorldData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        GravityWorldData decoded = GravityWorldData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();

        assertTrue(decoded.isActive());
        assertNotNull(decoded.getGlobalDefault());
        assertEquals("earth", decoded.getGlobalDefault().id());
        assertEquals(1.0, decoded.getGlobalDefault().factor());
        assertTrue(decoded.getDimensionDefaults().containsKey("minecraft:the_nether"));
        assertEquals(0.5, decoded.getDimensionDefaults().get("minecraft:the_nether").factor());
    }

    @Test
    void snapshotsWithoutDefaultsDecodeAsEmptyDefaults() {
        Tag encoded = GravityWorldData.CODEC
                .encodeStart(NbtOps.INSTANCE, new GravityWorldData())
                .getOrThrow();
        GravityWorldData decoded = GravityWorldData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();

        assertFalse(decoded.isActive());
        assertNull(decoded.getGlobalDefault());
        assertTrue(decoded.getDimensionDefaults().isEmpty());
        assertTrue(decoded.getEntityStates().isEmpty());
        assertEquals(GravityWorldData.ShuffleData.stopped(), decoded.getShuffle());
    }

    @Test
    void removingADimensionDefaultClearsIt() {
        GravityWorldData data = new GravityWorldData();
        data.setDimensionDefault("minecraft:overworld",
                new GravityWorldData.StoredDefault("moon", 0.2));
        assertTrue(data.getDimensionDefaults().containsKey("minecraft:overworld"));
        data.setDimensionDefault("minecraft:overworld", null);
        assertFalse(data.getDimensionDefaults().containsKey("minecraft:overworld"));
    }

    @Test
    void storedDefaultSanitizesInvalidValues() {
        GravityWorldData.StoredDefault blank = new GravityWorldData.StoredDefault("  ", Double.NaN);
        assertEquals("default", blank.id());
        assertEquals(0.0, blank.factor());

        GravityWorldData.StoredDefault tooLarge = new GravityWorldData.StoredDefault("custom", 999.0);
        assertEquals(GravityPhysics.MAX_FACTOR, tooLarge.factor());
    }

    @Test
    void storedOptionsSurviveTheCodecRoundTrip() {
        GravityOptions options = new GravityOptions(
                GravityOptions.DragMode.VANILLA,
                GravityOptions.JumpMode.CONSTANT_HEIGHT,
                GravityOptions.FallDamageMode.VANILLA,
                0.4);
        GravityWorldData data = new GravityWorldData();
        data.setGlobalDefault(new GravityWorldData.StoredDefault("moon", 0.1651, options));
        Map<Integer, GravityWorldData.StoredState> states = new HashMap<>();
        states.put(7, new GravityWorldData.StoredState("earth", 1.0, 7, 0L, options));
        data.getEntityStates().put("entity", states);

        Tag encoded = GravityWorldData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        GravityWorldData decoded = GravityWorldData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();

        assertEquals(options, decoded.getGlobalDefault().toState(0).options());
        assertEquals(options, decoded.getEntityStates().get("entity").get(7).toState().options());
    }

    @Test
    void shuffleStateSurvivesTheCodecRoundTrip() {
        GravityWorldData data = new GravityWorldData();
        GravityWorldData.ShuffleData shuffle =
                new GravityWorldData.ShuffleData(true, true, 120, 1300, "moon");
        data.setShuffle(shuffle);

        Tag encoded = GravityWorldData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        GravityWorldData decoded = GravityWorldData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();

        assertEquals(shuffle, decoded.getShuffle());
        assertTrue(decoded.getShuffle().running());
        assertTrue(decoded.getShuffle().paused());
        assertEquals(120, decoded.getShuffle().intervalSeconds());
        assertEquals(1300, decoded.getShuffle().ticksRemaining());
        assertEquals("moon", decoded.getShuffle().currentPreset());
    }

    @Test
    void unknownStoredOptionsAreTreatedAsInherited() {
        GravityWorldData.StoredDefault unknown = new GravityWorldData.StoredDefault(
                "custom", 1.0, Optional.of(" bogus "), Optional.of("constant_height"), Optional.empty());

        assertEquals(Optional.empty(), unknown.dragMode());
        assertEquals(Optional.of("CONSTANT_HEIGHT"), unknown.jumpMode());
        assertEquals(Optional.empty(), unknown.fallDamageMode());
        assertEquals(new GravityOptions(null, GravityOptions.JumpMode.CONSTANT_HEIGHT, null),
                unknown.toState(0).options());
    }

    @Test
    void zonesAndTerminalVelocitySurviveTheCodecRoundTrip() {
        GravityOptions options = new GravityOptions(
                GravityOptions.DragMode.OFF,
                GravityOptions.JumpMode.REALISTIC,
                GravityOptions.FallDamageMode.CALIBRATED,
                0.75);
        GravityWorldData data = new GravityWorldData();
        data.setZone("minecraft:overworld", new GravityWorldData.StoredZone(
                "low_zone", 10.5, 64.0, -3.5, 20.0, 3,
                new GravityWorldData.StoredDefault("moon", 0.2, options)));

        Tag encoded = GravityWorldData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        GravityWorldData decoded = GravityWorldData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();

        GravityWorldData.StoredZone zone = decoded.getZones().get("minecraft:overworld").get("low_zone");
        assertNotNull(zone);
        assertEquals(10.5, zone.x());
        assertEquals(64.0, zone.y());
        assertEquals(-3.5, zone.z());
        assertEquals(20.0, zone.radius());
        assertEquals(3, zone.priority());
        assertEquals("moon", zone.state().id());
        assertEquals(options, zone.toZone().state().options());
        assertEquals(0.75, zone.toZone().state().options().terminalVelocity());
        assertTrue(zone.contains(10.5, 64.0, -3.5));
        assertTrue(zone.contains(30.5, 64.0, -3.5));
        assertFalse(zone.contains(30.6, 64.0, -3.5));

        GravityWorldData.StoredZone invalid = new GravityWorldData.StoredZone(
                " ", Double.NaN, Double.NaN, Double.NaN, -2.0, 0, null);
        assertEquals("zone", invalid.id());
        assertEquals(0.0, invalid.x());
        assertEquals(0.0, invalid.y());
        assertEquals(0.0, invalid.z());
        assertEquals(16.0, invalid.radius());
        assertNotNull(invalid.state());
    }
}
