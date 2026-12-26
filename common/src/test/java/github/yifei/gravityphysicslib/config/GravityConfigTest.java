package github.yifei.gravityphysicslib.config;

import github.yifei.gravityphysicslib.api.GravityOptions;
import github.yifei.gravityphysicslib.api.GravityPresets;
import github.yifei.gravityphysicslib.api.GravityState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GravityConfigTest {
    @TempDir
    Path tempDir;

    @AfterEach
    void restoreDefaults() {
        GravityConfig.load(tempDir.resolve("reset"));
    }

    @Test
    void missingConfigIsCreatedWithDefaults() throws IOException {
        Path configDir = tempDir.resolve("missing");

        GravityConfig.load(configDir);

        assertTrue(Files.isRegularFile(configDir.resolve("gravityphysicslib.json")));
        GravityConfig.Settings settings = GravityConfig.get();
        assertTrue(settings.autoActivateForDependents());
        assertEquals(1.0, settings.defaultFactor());
        assertEquals(GravityConfig.DragMode.OFF, settings.dragMode());
        assertEquals(GravityConfig.JumpMode.REALISTIC, settings.jumpMode());
        assertEquals(GravityConfig.FallDamageMode.CALIBRATED, settings.fallDamageMode());
        assertTrue(settings.chunkSkipEnabled());
        assertEquals(1.0, settings.highSpeedThreshold());
        assertEquals(0.1, settings.stopSpeedThreshold());
        assertEquals(10, settings.stopTicks());
        assertTrue(settings.persistentEntityStates());
        assertEquals(20, settings.cacheTtlTicks());
        assertEquals(0.05, settings.zeroGravityLift());
        assertEquals(0.0, settings.terminalVelocity());
        assertEquals(0.05, settings.zeroGravityThrust());
        assertTrue(settings.zeroGravityMobWander());
        assertTrue(settings.zeroGravityTumbling());
        assertFalse(settings.zeroGravityCameraRoll());
        assertTrue(settings.zeroGravityMobAggro());
        assertEquals(24.0, settings.zeroGravityMobAggroRange());
        assertTrue(settings.zeroGravityMobPathfinding());
        assertTrue(settings.zeroGravityPlayerSelfStabilize());
        assertEquals(0.85, settings.zeroGravitySpinDamping());
        assertEquals(3.0, settings.zeroGravitySpinMaxSpeed());
        assertTrue(settings.zeroGravityUnlimitedLook());
        assertFalse(settings.elytraRollEnabled());
        assertTrue(Files.readString(configDir.resolve("gravityphysicslib.json"))
                .contains("\"zeroGravityCameraRoll\": false"));
        assertTrue(Files.readString(configDir.resolve("gravityphysicslib.json"))
                .contains("\"elytraRollEnabled\": false"));
    }

    @Test
    void invalidValuesAreSanitized() throws IOException {
        Path configDir = tempDir.resolve("invalid");
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("gravityphysicslib.json"), """
                {
                  "configVersion": 5,
                  "defaultFactor": 999.0,
                  "dragMode": "bogus",
                  "jumpMode": "constant_height",
                  "fallDamageMode": "vanilla",
                  "highSpeedThreshold": -5.0,
                  "stopSpeedThreshold": 99.0,
                  "stopTicks": 0,
                  "cacheTtlTicks": -7,
                  "zeroGravityLift": -2.0,
                  "terminalVelocity": 9999.0,
                  "zeroGravityThrust": 2.0,
                  "zeroGravityMobWander": false,
                  "zeroGravityTumbling": false,
                  "zeroGravityCameraRoll": false,
                  "zeroGravityMobAggro": false,
                  "zeroGravityMobAggroRange": 999.0,
                  "zeroGravityMobPathfinding": false,
                  "zeroGravityPlayerSelfStabilize": true,
                  "zeroGravitySpinDamping": 0.1,
                  "zeroGravitySpinMaxSpeed": 999.0,
                  "zeroGravityUnlimitedLook": false
                }
                """);

        GravityConfig.load(configDir);

        GravityConfig.Settings settings = GravityConfig.get();
        assertEquals(40.0, settings.defaultFactor());
        assertEquals(GravityConfig.DragMode.OFF, settings.dragMode());
        assertEquals(GravityConfig.JumpMode.CONSTANT_HEIGHT, settings.jumpMode());
        assertEquals(GravityConfig.FallDamageMode.VANILLA, settings.fallDamageMode());
        assertEquals(0.01, settings.highSpeedThreshold());
        assertEquals(0.01, settings.stopSpeedThreshold());
        assertEquals(1, settings.stopTicks());
        assertEquals(0, settings.cacheTtlTicks());
        assertEquals(0.0, settings.zeroGravityLift());
        assertEquals(1000.0, settings.terminalVelocity());
        assertEquals(1.0, settings.zeroGravityThrust());
        assertEquals(false, settings.zeroGravityMobWander());
        assertEquals(false, settings.zeroGravityTumbling());
        assertFalse(settings.zeroGravityCameraRoll());
        assertEquals(false, settings.zeroGravityMobAggro());
        assertEquals(64.0, settings.zeroGravityMobAggroRange());
        assertEquals(false, settings.zeroGravityMobPathfinding());
        assertTrue(settings.zeroGravityPlayerSelfStabilize());
        assertEquals(0.5, settings.zeroGravitySpinDamping());
        assertEquals(10.0, settings.zeroGravitySpinMaxSpeed());
        assertFalse(settings.zeroGravityUnlimitedLook());
        assertFalse(settings.elytraRollEnabled());
    }

    @Test
    void malformedJsonFallsBackToDefaults() throws IOException {
        Path configDir = tempDir.resolve("malformed");
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("gravityphysicslib.json"), "{ not valid json");

        GravityConfig.load(configDir);

        GravityConfig.Settings settings = GravityConfig.get();
        assertEquals(1.0, settings.defaultFactor());
        assertEquals(GravityConfig.DragMode.OFF, settings.dragMode());
        assertEquals(GravityConfig.JumpMode.REALISTIC, settings.jumpMode());
        assertEquals(GravityConfig.FallDamageMode.CALIBRATED, settings.fallDamageMode());
    }

    @Test
    void legacyConfigKeepsCameraFollowOffAndAddsOptInElytraOff() throws IOException {
        Path configDir = tempDir.resolve("legacy");
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("gravityphysicslib.json"), """
                {
                  "zeroGravityCameraRoll": true
                }
                """);

        GravityConfig.load(configDir);

        assertFalse(GravityConfig.get().zeroGravityCameraRoll());
        assertTrue(GravityConfig.get().zeroGravityPlayerSelfStabilize());
        assertEquals(0.85, GravityConfig.get().zeroGravitySpinDamping());
        assertEquals(3.0, GravityConfig.get().zeroGravitySpinMaxSpeed());
        assertTrue(GravityConfig.get().zeroGravityUnlimitedLook());
        assertFalse(GravityConfig.get().elytraRollEnabled());
        String saved = Files.readString(configDir.resolve("gravityphysicslib.json"));
        assertTrue(saved.contains("\"configVersion\": 6"));
    }

    @Test
    void versionTwoConfigKeepsCameraRollButMigratesOldSpinDefaults() throws IOException {
        Path configDir = tempDir.resolve("version-two");
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("gravityphysicslib.json"), """
                {
                  "configVersion": 2,
                  "zeroGravityCameraRoll": true,
                  "zeroGravityPlayerSelfStabilize": false,
                  "zeroGravitySpinDamping": 0.9995,
                  "zeroGravitySpinMaxSpeed": 4.5
                }
                """);

        GravityConfig.load(configDir);

        assertTrue(GravityConfig.get().zeroGravityCameraRoll());
        assertTrue(GravityConfig.get().zeroGravityPlayerSelfStabilize());
        assertEquals(0.85, GravityConfig.get().zeroGravitySpinDamping());
        assertEquals(3.0, GravityConfig.get().zeroGravitySpinMaxSpeed());
        assertTrue(GravityConfig.get().zeroGravityUnlimitedLook());
        assertTrue(Files.readString(configDir.resolve("gravityphysicslib.json"))
                .contains("\"configVersion\": 6"));
        assertFalse(GravityConfig.get().elytraRollEnabled());
    }

    @Test
    void versionThreeConfigMigratesUnlimitedLookOn() throws IOException {
        Path configDir = tempDir.resolve("version-three");
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("gravityphysicslib.json"), """
                {
                  "configVersion": 3,
                  "zeroGravityCameraRoll": true,
                  "zeroGravityUnlimitedLook": false
                }
                """);

        GravityConfig.load(configDir);

        assertTrue(GravityConfig.get().zeroGravityCameraRoll());
        assertTrue(GravityConfig.get().zeroGravityUnlimitedLook());
        assertTrue(Files.readString(configDir.resolve("gravityphysicslib.json"))
                .contains("\"configVersion\": 6"));
    }

    @Test
    void versionFourConfigKeepsCameraFollowOffAndPreservesOtherChoices() throws IOException {
        Path configDir = tempDir.resolve("version-four");
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("gravityphysicslib.json"), """
                {
                  "configVersion": 4,
                  "zeroGravityTumbling": false,
                  "zeroGravityCameraRoll": false,
                  "zeroGravityPlayerSelfStabilize": false,
                  "zeroGravitySpinDamping": 0.75,
                  "zeroGravitySpinMaxSpeed": 5.0,
                  "zeroGravityUnlimitedLook": false
                }
                """);

        GravityConfig.load(configDir);

        GravityConfig.Settings settings = GravityConfig.get();
        assertFalse(settings.zeroGravityTumbling());
        assertFalse(settings.zeroGravityCameraRoll());
        assertFalse(settings.zeroGravityPlayerSelfStabilize());
        assertEquals(0.75, settings.zeroGravitySpinDamping());
        assertEquals(5.0, settings.zeroGravitySpinMaxSpeed());
        assertFalse(settings.zeroGravityUnlimitedLook());
        assertTrue(Files.readString(configDir.resolve("gravityphysicslib.json"))
                .contains("\"configVersion\": 6"));
    }

    @Test
    void versionFiveConfigKeepsCameraChoiceAndAddsOptInElytraOff() throws IOException {
        Path configDir = tempDir.resolve("version-five");
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("gravityphysicslib.json"), """
                {
                  "configVersion": 5,
                  "zeroGravityCameraRoll": true
                }
                """);

        GravityConfig.load(configDir);

        assertTrue(GravityConfig.get().zeroGravityCameraRoll());
        assertFalse(GravityConfig.get().elytraRollEnabled());
        assertTrue(Files.readString(configDir.resolve("gravityphysicslib.json"))
                .contains("\"zeroGravityCameraRoll\": true"));
        assertTrue(Files.readString(configDir.resolve("gravityphysicslib.json"))
                .contains("\"configVersion\": 6"));
    }

    @Test
    void customPresetsLoadAndOverrideBuiltIns() throws IOException {
        Path configDir = tempDir.resolve("presets");
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("gravityphysicslib.json"), """
                {
                  "presets": {
                    "moon": {
                      "factor": 0.2,
                      "dragMode": "vanilla",
                      "jumpMode": "constant_height",
                      "terminalVelocity": 0.4
                    },
                    "super": {
                      "factor": 5.0,
                      "dragMode": "off",
                      "jumpMode": "bogus",
                      "fallDamageMode": "vanilla"
                    },
                    "broken": {
                      "dragMode": "off"
                    },
                    "clamped": {
                      "factor": 100.0
                    },
                    "bad_terminal": {
                      "factor": 1.0,
                      "terminalVelocity": 2000.0
                    }
                  }
                }
                """);

        GravityConfig.load(configDir);

        GravityState moon = GravityPresets.byId("moon").orElseThrow();
        assertEquals(0.2, moon.factor());
        assertEquals(GravityOptions.DragMode.VANILLA, moon.options().dragMode());
        assertEquals(GravityOptions.JumpMode.CONSTANT_HEIGHT, moon.options().jumpMode());
        assertNull(moon.options().fallDamageMode());
        assertEquals(0.4, moon.options().terminalVelocity());

        GravityState superPreset = GravityPresets.byId("SUPER").orElseThrow();
        assertEquals(5.0, superPreset.factor());
        assertEquals(GravityOptions.DragMode.OFF, superPreset.options().dragMode());
        assertNull(superPreset.options().jumpMode());
        assertEquals(GravityOptions.FallDamageMode.VANILLA,
                superPreset.options().fallDamageMode());

        assertTrue(GravityPresets.byId("broken").isEmpty());
        assertEquals(40.0, GravityPresets.byId("clamped").orElseThrow().factor());
        assertNull(GravityPresets.byId("bad_terminal").orElseThrow().options().terminalVelocity());
        assertTrue(GravityPresets.all().containsKey("super"));
    }

    @Test
    void copyAndApplyDataPersistsEditsAndCopiesPresetsDeeply() throws IOException {
        Path configDir = tempDir.resolve("screen");
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("gravityphysicslib.json"), """
                {
                  "configVersion": 5,
                  "presets": {
                    "moon": {
                      "factor": 0.2
                    }
                  }
                }
                """);
        GravityConfig.load(configDir);

        GravityConfig.Data copy = GravityConfig.copyData();
        copy.zeroGravityTumbling = false;
        copy.zeroGravityCameraRoll = true;
        copy.elytraRollEnabled = true;
        copy.chunkSkipEnabled = false;
        copy.zeroGravityThrust = 0.33;
        copy.zeroGravityMobAggroRange = 48.0;
        copy.zeroGravityMobPathfinding = false;
        copy.zeroGravityPlayerSelfStabilize = true;
        copy.zeroGravitySpinDamping = 0.99;
        copy.zeroGravitySpinMaxSpeed = 3.5;
        copy.zeroGravityUnlimitedLook = false;
        copy.presets.clear();
        // The stored snapshot and live presets are untouched until applyData.
        assertEquals(0.2, GravityConfig.customPresets().get("moon").factor());

        GravityConfig.Settings applied = GravityConfig.applyData(copy);

        assertFalse(applied.zeroGravityTumbling());
        assertTrue(applied.zeroGravityCameraRoll());
        assertTrue(applied.elytraRollEnabled());
        assertFalse(applied.chunkSkipEnabled());
        assertEquals(0.33, applied.zeroGravityThrust());
        assertEquals(48.0, applied.zeroGravityMobAggroRange());
        assertFalse(applied.zeroGravityMobPathfinding());
        assertTrue(applied.zeroGravityPlayerSelfStabilize());
        assertEquals(0.99, applied.zeroGravitySpinDamping());
        assertEquals(3.5, applied.zeroGravitySpinMaxSpeed());
        assertFalse(applied.zeroGravityUnlimitedLook());
        assertTrue(GravityConfig.customPresets().isEmpty());
        String saved = Files.readString(configDir.resolve("gravityphysicslib.json"));
        assertTrue(saved.contains("\"configVersion\": 6"));
        assertTrue(saved.contains("\"zeroGravityTumbling\": false"));
        assertTrue(saved.contains("\"zeroGravityCameraRoll\": true"));
        assertTrue(saved.contains("\"elytraRollEnabled\": true"));
        assertTrue(saved.contains("\"chunkSkipEnabled\": false"));
        assertTrue(saved.contains("\"zeroGravityMobAggroRange\": 48.0"));
        assertTrue(saved.contains("\"zeroGravityPlayerSelfStabilize\": true"));
        assertTrue(saved.contains("\"zeroGravitySpinDamping\": 0.99"));
        assertTrue(saved.contains("\"zeroGravityUnlimitedLook\": false"));

        // Mutating the caller's data or a later copy must not leak into stored state.
        copy.zeroGravityTumbling = true;
        GravityConfig.Data fresh = GravityConfig.copyData();
        assertFalse(fresh.zeroGravityTumbling);
        fresh.presets.put("moon", new GravityConfig.PresetData());
        assertTrue(GravityConfig.copyData().presets.isEmpty());
    }

    @Test
    void resetUiOptionsRestoresOnlyScreenFieldsAndKeepsAdvancedData() throws IOException {
        Path configDir = tempDir.resolve("ui-reset");
        GravityConfig.load(configDir);
        GravityConfig.Data data = GravityConfig.copyData();
        data.zeroGravityTumbling = false;
        data.zeroGravityCameraRoll = true;
        data.elytraRollEnabled = true;
        data.zeroGravityPlayerSelfStabilize = false;
        data.zeroGravityUnlimitedLook = false;
        data.zeroGravityMobWander = false;
        data.zeroGravityMobAggro = false;
        data.zeroGravityMobPathfinding = false;
        data.zeroGravityMobAggroRange = 48.0;
        data.chunkSkipEnabled = false;
        data.zeroGravityThrust = 0.33;
        data.zeroGravityLift = 0.4;
        data.zeroGravitySpinDamping = 0.6;
        data.zeroGravitySpinMaxSpeed = 8.0;

        data.autoActivateForDependents = false;
        data.defaultFactor = 2.5;
        data.dragMode = "VANILLA";
        data.terminalVelocity = 0.4;
        GravityConfig.PresetData custom = new GravityConfig.PresetData();
        custom.factor = 0.3;
        data.presets.put("custom", custom);

        List<String> changed = GravityConfig.resetUiOptionsToDefaults(data);

        assertEquals(List.of("tumbling", "camera_roll", "elytra_roll", "self_stabilize", "unlimited_look",
                "mob_wander", "mob_aggro", "mob_pathfinding", "aggro_range",
                "chunk_skip", "thrust", "lift", "spin_damping", "spin_max_speed"), changed);
        assertTrue(data.zeroGravityTumbling);
        assertFalse(data.zeroGravityCameraRoll);
        assertFalse(data.elytraRollEnabled);
        assertTrue(data.zeroGravityPlayerSelfStabilize);
        assertTrue(data.zeroGravityUnlimitedLook);
        assertTrue(data.zeroGravityMobWander);
        assertTrue(data.zeroGravityMobAggro);
        assertTrue(data.zeroGravityMobPathfinding);
        assertEquals(24.0, data.zeroGravityMobAggroRange);
        assertTrue(data.chunkSkipEnabled);
        assertEquals(0.05, data.zeroGravityThrust);
        assertEquals(0.05, data.zeroGravityLift);
        assertEquals(0.85, data.zeroGravitySpinDamping);
        assertEquals(3.0, data.zeroGravitySpinMaxSpeed);

        // JSON-only settings and custom presets are never touched by the UI reset.
        assertFalse(data.autoActivateForDependents);
        assertEquals(2.5, data.defaultFactor);
        assertEquals("VANILLA", data.dragMode);
        assertEquals(0.4, data.terminalVelocity);
        assertEquals(0.3, data.presets.get("custom").factor);
        // A second press finds nothing to change.
        assertTrue(GravityConfig.resetUiOptionsToDefaults(data).isEmpty());
        // The active configuration is untouched until the draft is saved.
        assertEquals(1.0, GravityConfig.get().defaultFactor());
        // Saving the reset draft persists the opt-in camera setting as off.
        GravityConfig.Settings saved = GravityConfig.applyData(data);
        assertFalse(saved.zeroGravityCameraRoll());
        assertFalse(saved.elytraRollEnabled());
        assertTrue(saved.chunkSkipEnabled());
        assertTrue(Files.readString(configDir.resolve("gravityphysicslib.json"))
                .contains("\"zeroGravityCameraRoll\": false"));
        assertTrue(Files.readString(configDir.resolve("gravityphysicslib.json"))
                .contains("\"elytraRollEnabled\": false"));
        assertTrue(Files.readString(configDir.resolve("gravityphysicslib.json"))
                .contains("\"chunkSkipEnabled\": true"));
    }
}
