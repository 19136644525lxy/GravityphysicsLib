package github.yifei.gravityphysicslib.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import github.yifei.gravityphysicslib.api.GravityOptions;
import github.yifei.gravityphysicslib.api.GravityPhysics;
import github.yifei.gravityphysicslib.api.GravityState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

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
            int cacheTtlTicks,
            double zeroGravityLift,
            double terminalVelocity,
            double zeroGravityThrust,
            boolean zeroGravityMobWander,
            boolean zeroGravityTumbling,
            boolean zeroGravityCameraRoll,
            boolean zeroGravityMobAggro,
            double zeroGravityMobAggroRange,
            boolean zeroGravityMobPathfinding
    ) {
        /** Backwards-compatible constructor without the planning/aggro/camera options. */
        public Settings(boolean autoActivateForDependents,
                        double defaultFactor,
                        DragMode dragMode,
                        JumpMode jumpMode,
                        FallDamageMode fallDamageMode,
                        boolean chunkSkipEnabled,
                        double highSpeedThreshold,
                        double stopSpeedThreshold,
                        int stopTicks,
                        boolean persistentEntityStates,
                        int cacheTtlTicks,
                        double zeroGravityLift,
                        double terminalVelocity,
                        double zeroGravityThrust,
                        boolean zeroGravityMobWander,
                        boolean zeroGravityTumbling) {
            this(autoActivateForDependents, defaultFactor, dragMode, jumpMode, fallDamageMode,
                    chunkSkipEnabled, highSpeedThreshold, stopSpeedThreshold, stopTicks,
                    persistentEntityStates, cacheTtlTicks, zeroGravityLift, terminalVelocity,
                    zeroGravityThrust, zeroGravityMobWander, zeroGravityTumbling,
                    false, true, 24.0, true);
        }

        /** Backwards-compatible constructor used by older callers and tests. */
        public Settings(boolean autoActivateForDependents,
                        double defaultFactor,
                        DragMode dragMode,
                        JumpMode jumpMode,
                        FallDamageMode fallDamageMode,
                        boolean chunkSkipEnabled,
                        double highSpeedThreshold,
                        double stopSpeedThreshold,
                        int stopTicks,
                        boolean persistentEntityStates,
                        int cacheTtlTicks,
                        double zeroGravityLift,
                        double terminalVelocity,
                        double zeroGravityThrust,
                        boolean zeroGravityMobWander) {
            this(autoActivateForDependents, defaultFactor, dragMode, jumpMode, fallDamageMode,
                    chunkSkipEnabled, highSpeedThreshold, stopSpeedThreshold, stopTicks,
                    persistentEntityStates, cacheTtlTicks, zeroGravityLift, terminalVelocity,
                    zeroGravityThrust, zeroGravityMobWander, true,
                    false, true, 24.0, true);
        }

        /** Backwards-compatible constructor used by older callers and tests. */
        public Settings(boolean autoActivateForDependents,
                        double defaultFactor,
                        DragMode dragMode,
                        JumpMode jumpMode,
                        FallDamageMode fallDamageMode,
                        boolean chunkSkipEnabled,
                        double highSpeedThreshold,
                        double stopSpeedThreshold,
                        int stopTicks,
                        boolean persistentEntityStates,
                        int cacheTtlTicks,
                        double zeroGravityLift,
                        double terminalVelocity,
                        double zeroGravityThrust) {
            this(autoActivateForDependents, defaultFactor, dragMode, jumpMode, fallDamageMode,
                    chunkSkipEnabled, highSpeedThreshold, stopSpeedThreshold, stopTicks,
                    persistentEntityStates, cacheTtlTicks, zeroGravityLift, terminalVelocity,
                    zeroGravityThrust, true, true,
                    false, true, 24.0, true);
        }

        /** Backwards-compatible constructor used by older callers and tests. */
        public Settings(boolean autoActivateForDependents,
                        double defaultFactor,
                        DragMode dragMode,
                        JumpMode jumpMode,
                        FallDamageMode fallDamageMode,
                        boolean chunkSkipEnabled,
                        double highSpeedThreshold,
                        double stopSpeedThreshold,
                        int stopTicks,
                        boolean persistentEntityStates,
                        int cacheTtlTicks,
                        double zeroGravityLift) {
            this(autoActivateForDependents, defaultFactor, dragMode, jumpMode, fallDamageMode,
                    chunkSkipEnabled, highSpeedThreshold, stopSpeedThreshold, stopTicks,
                    persistentEntityStates, cacheTtlTicks, zeroGravityLift, 0.0, 0.05, true, true,
                    false, true, 24.0, true);
        }
    }

    /** A custom preset loaded from the JSON config; options left out inherit the global config. */
    public static final class PresetData {
        public Double factor;
        public String dragMode;
        public String jumpMode;
        public String fallDamageMode;
        public Double terminalVelocity;
    }

    public static final class Data {
        public Integer configVersion;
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
        public double zeroGravityLift = 0.05;
        public double terminalVelocity = 0.0;
        public double zeroGravityThrust = 0.05;
        public boolean zeroGravityMobWander = true;
        public boolean zeroGravityTumbling = true;
        public boolean zeroGravityCameraRoll = false;
        public boolean zeroGravityMobAggro = true;
        public double zeroGravityMobAggroRange = 24.0;
        public boolean zeroGravityMobPathfinding = true;
        public Map<String, PresetData> presets = new LinkedHashMap<>();
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("gravityphysicslib");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int CONFIG_VERSION = 2;
    private static volatile Settings settings = fromData(new Data());
    private static volatile Map<String, GravityState> customPresets = Map.of();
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
                if (data.configVersion == null || data.configVersion < CONFIG_VERSION) {
                    data.zeroGravityCameraRoll = false;
                    data.configVersion = CONFIG_VERSION;
                }
                Files.createDirectories(configPath.getParent());
                Files.writeString(configPath, GSON.toJson(data));
            } catch (IOException | JsonParseException exception) {
                LOGGER.error("Could not read or write {}; using defaults", configPath, exception);
            }
        }
        settings = fromData(data);
        customPresets = parsePresets(data.presets);
        return settings;
    }

    public static Settings get() {
        return settings;
    }

    /** Custom presets from the config, keyed by lower-case id; these override built-in presets. */
    public static Map<String, GravityState> customPresets() {
        return customPresets;
    }

    private static Settings fromData(Data data) {
        double factor = finiteOr(data.defaultFactor, 1.0, 0.0, GravityPhysics.MAX_FACTOR);
        double highSpeed = finiteOr(data.highSpeedThreshold, 1.0, 0.01, 1000.0);
        double stopSpeed = finiteOr(data.stopSpeedThreshold, 0.1, 0.0, highSpeed);
        double lift = finiteOr(data.zeroGravityLift, 0.05, 0.0, 1.0);
        double terminal = finiteOr(data.terminalVelocity, 0.0, 0.0,
                GravityPhysics.MAX_TERMINAL_VELOCITY);
        double thrust = finiteOr(data.zeroGravityThrust, 0.05, 0.0, 1.0);
        double aggroRange = finiteOr(data.zeroGravityMobAggroRange, 24.0, 4.0, 64.0);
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
                Math.clamp(data.cacheTtlTicks, 0, 1200),
                lift,
                terminal,
                thrust,
                data.zeroGravityMobWander,
                data.zeroGravityTumbling,
                data.zeroGravityCameraRoll,
                data.zeroGravityMobAggro,
                aggroRange,
                data.zeroGravityMobPathfinding
        );
    }

    private static Map<String, GravityState> parsePresets(Map<String, PresetData> raw) {
        if (raw == null || raw.isEmpty()) {
            return Map.of();
        }
        Map<String, GravityState> parsed = new LinkedHashMap<>();
        for (Map.Entry<String, PresetData> entry : raw.entrySet()) {
            String rawName = entry.getKey();
            PresetData data = entry.getValue();
            if (rawName == null || rawName.isBlank()) {
                LOGGER.warn("Ignoring a custom gravity preset with a blank name");
                continue;
            }
            String id = rawName.trim().toLowerCase(Locale.ROOT);
            if (data == null || data.factor == null || !Double.isFinite(data.factor)) {
                LOGGER.warn("Ignoring gravity preset '{}': factor is missing or not finite", rawName);
                continue;
            }
            double factor = Math.clamp(data.factor, 0.0, GravityPhysics.MAX_FACTOR);
            GravityOptions options = new GravityOptions(
                    optionOrNull(data.dragMode, GravityOptions.DragMode.class, id, "dragMode"),
                    optionOrNull(data.jumpMode, GravityOptions.JumpMode.class, id, "jumpMode"),
                    optionOrNull(data.fallDamageMode, GravityOptions.FallDamageMode.class, id, "fallDamageMode"),
                    terminalOrNull(data.terminalVelocity, id)
            );
            parsed.put(id, new GravityState(id, factor, 0, options));
        }
        return Map.copyOf(parsed);
    }

    private static <E extends Enum<E>> E optionOrNull(String value, Class<E> type,
                                                      String presetId, String key) {
        if (value == null || value.isBlank() || value.equalsIgnoreCase("inherit")) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            LOGGER.warn("Ignoring invalid {} '{}' in gravity preset '{}'", key, value, presetId);
            return null;
        }
    }

    private static Double terminalOrNull(Double value, String presetId) {
        if (value == null) {
            return null;
        }
        if (!Double.isFinite(value) || value < 0.0 || value > GravityPhysics.MAX_TERMINAL_VELOCITY) {
            LOGGER.warn("Ignoring invalid terminalVelocity '{}' in gravity preset '{}'",
                    value, presetId);
            return null;
        }
        return value;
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
