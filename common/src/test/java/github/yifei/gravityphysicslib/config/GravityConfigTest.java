package github.yifei.gravityphysicslib.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GravityConfigTest {
    @TempDir
    Path tempDir;

    @AfterEach
    void restoreDefaults() {
        GravityConfig.load(tempDir.resolve("reset"));
    }

    @Test
    void missingConfigIsCreatedWithDefaults() {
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
    }

    @Test
    void invalidValuesAreSanitized() throws IOException {
        Path configDir = tempDir.resolve("invalid");
        Files.createDirectories(configDir);
        Files.writeString(configDir.resolve("gravityphysicslib.json"), """
                {
                  "defaultFactor": 999.0,
                  "dragMode": "bogus",
                  "jumpMode": "constant_height",
                  "fallDamageMode": "vanilla",
                  "highSpeedThreshold": -5.0,
                  "stopSpeedThreshold": 99.0,
                  "stopTicks": 0,
                  "cacheTtlTicks": -7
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
}
