package github.yifei.gravityphysicslib.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import github.yifei.gravityphysicslib.api.GravityPhysics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** JSON configuration stored in config/gravityphysicslib.json. */
public final class GravityConfig {
    public enum DragMode { OFF, VANILLA }

    public enum JumpMode { REALISTIC, CONSTANT_HEIGHT }

    public enum FallDamageMode { CALIBRATED, VANILLA }

    public record Settings(
            boolean autoActivateForDependents,
            double defaultFactor,
            DragMode dragMode,
            JumpMode jumpMode,
            FallDamageMode fallDamageMode,
            boolean chunkSkipEnabled,
            double highSpeedThreshold,
            double stopSpeedThreshold,
            int stopTicks,
            boolean persistentEntityStates,
            int cacheTtlTicks
    ) {
    }

    public static final class Data {
        public boolean autoActivateForDependents = true;
        public double defaultFactor = 1.0;
        public String dragMode = "OFF";
        public String jumpMode = "REALISTIC";
        public String fallDamageMode = "CALIBRATED";
        public boolean chunkSkipEnabled = true;
        public double highSpeedThreshold = 1.0;
        public double stopSpeedThreshold = 0.1;
        public int stopTicks = 10;
        public boolean persistentEntityStates = true;
        public int cacheTtlTicks = 20;
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("gravityphysicslib");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile Settings settings = fromData(new Data());
    private static Path configPath;

    private GravityConfig() {
    }

    public static synchronized void load(Path configDir) {
        configPath = configDir.resolve("gravityphysicslib.json");
        reload();
    }

    public static synchronized Settings reload() {
        Data data = new Data();
        if (configPath != null) {
            try {
                if (Files.exists(configPath)) {
                    String json = Files.readString(configPath);
                    Data parsed = GSON.fromJson(json, Data.class);
                    if (parsed != null) {
                        data = parsed;
                    }
                }
                Files.createDirectories(configPath.getParent());
                Files.writeString(configPath, GSON.toJson(data));
            } catch (IOException | JsonParseException exception) {
                LOGGER.error("Could not read or write {}; using defaults", configPath, exception);
            }
        }
        settings = fromData(data);
        return settings;
    }

    public static Settings get() {
        return settings;
    }

    private static Settings fromData(Data data) {
        double factor = finiteOr(data.defaultFactor, 1.0, 0.0, GravityPhysics.MAX_FACTOR);
        double highSpeed = finiteOr(data.highSpeedThreshold, 1.0, 0.01, 1000.0);
        double stopSpeed = finiteOr(data.stopSpeedThreshold, 0.1, 0.0, highSpeed);
        return new Settings(
                data.autoActivateForDependents,
                factor,
                enumOr(data.dragMode, DragMode.OFF),
                enumOr(data.jumpMode, JumpMode.REALISTIC),
                enumOr(data.fallDamageMode, FallDamageMode.CALIBRATED),
                data.chunkSkipEnabled,
                highSpeed,
                stopSpeed,
                Math.max(1, data.stopTicks),
                data.persistentEntityStates,
                Math.clamp(data.cacheTtlTicks, 0, 1200)
        );
    }

    private static double finiteOr(double value, double fallback, double min, double max) {
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }

    private static <E extends Enum<E>> E enumOr(String value, E fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Enum.valueOf(fallback.getDeclaringClass(), value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return fallback;
        }
    }
}
