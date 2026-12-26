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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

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
            boolean zeroGravityMobPathfinding,
            boolean zeroGravityPlayerSelfStabilize,
            double zeroGravitySpinDamping,
            double zeroGravitySpinMaxSpeed,
            boolean zeroGravityUnlimitedLook,
            boolean elytraRollEnabled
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
                    false, true, 24.0, true, true, 0.85, 3.0, true, false);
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
                    false, true, 24.0, true, true, 0.85, 3.0, true, false);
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
                    false, true, 24.0, true, true, 0.85, 3.0, true, false);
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
                    false, true, 24.0, true, true, 0.85, 3.0, true, false);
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
        /** Opt-in: rolling the first-person camera can cause motion sickness. */
        public boolean zeroGravityCameraRoll = false;
        public boolean zeroGravityMobAggro = true;
        public double zeroGravityMobAggroRange = 24.0;
        public boolean zeroGravityMobPathfinding = true;
        public boolean zeroGravityPlayerSelfStabilize = true;
        public double zeroGravitySpinDamping = 0.85;
        public double zeroGravitySpinMaxSpeed = 3.0;
        public boolean zeroGravityUnlimitedLook = true;
        /** Opt-in mouse-only banking while elytra gliding; off keeps vanilla. */
        public boolean elytraRollEnabled = false;
        public Map<String, PresetData> presets = new LinkedHashMap<>();
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("gravityphysicslib");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int CONFIG_VERSION = 6;
    private static volatile Settings settings = fromData(new Data());
    private static volatile Map<String, GravityState> customPresets = Map.of();
    private static volatile Data lastData = copyDataInternal(new Data());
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
            } catch (IOException | JsonParseException exception) {
                LOGGER.error("Could not read or write {}; using defaults", configPath, exception);
                data = new Data();
            }
        }
        if (data.configVersion == null || data.configVersion < CONFIG_VERSION) {
            if (data.configVersion == null || data.configVersion < 2) {
                data.zeroGravityCameraRoll = false;
            }
            if (data.configVersion == null || data.configVersion < 3) {
                data.zeroGravityPlayerSelfStabilize = true;
                data.zeroGravitySpinDamping = 0.85;
                data.zeroGravitySpinMaxSpeed = 3.0;
            }
            if (data.configVersion == null || data.configVersion < 4) {
                data.zeroGravityUnlimitedLook = true;
            }
            // Version 6 adds elytraRollEnabled. It is opt-in and defaults to
            // false when absent from older files; existing choices are kept.
            data.configVersion = CONFIG_VERSION;
        }
        writeConfig(data);
        settings = fromData(data);
        customPresets = parsePresets(data.presets);
        lastData = copyDataInternal(data);
        return settings;
    }

    public static Settings get() {
        return settings;
    }

    /** Custom presets from the config, keyed by lower-case id; these override built-in presets. */
    public static Map<String, GravityState> customPresets() {
        return customPresets;
    }

    /**
     * Returns an independent copy of the configuration currently on disk and in
     * memory. Editors such as the ModMenu screen mutate this copy and only
     * persist it through {@link #applyData(Data)}.
     */
    public static synchronized Data copyData() {
        return copyDataInternal(lastData);
    }

    /** Validates, applies and persists an edited configuration. */
    public static synchronized Settings applyData(Data data) {
        Objects.requireNonNull(data, "data");
        Data copy = copyDataInternal(data);
        copy.configVersion = CONFIG_VERSION;
        settings = fromData(copy);
        customPresets = parsePresets(copy.presets);
        lastData = copy;
        writeConfig(copy);
        return settings;
    }

    /**
     * Resets only the options editable in the client settings screen to their
     * defaults. Advanced JSON-only fields and custom presets are left intact.
     * The supplied draft is modified in place and is not persisted until it is
     * passed to {@link #applyData(Data)}.
     *
     * @return translation keys (without the {@code gravityphysicslib.config.}
     *         prefix) of the options whose values actually changed, in screen order
     */
    public static List<String> resetUiOptionsToDefaults(Data data) {
        Objects.requireNonNull(data, "draft");
        Data defaults = new Data();
        List<String> changed = new ArrayList<>();
        if (data.zeroGravityTumbling != defaults.zeroGravityTumbling) {
            data.zeroGravityTumbling = defaults.zeroGravityTumbling;
            changed.add("tumbling");
        }
        if (data.zeroGravityCameraRoll != defaults.zeroGravityCameraRoll) {
            data.zeroGravityCameraRoll = defaults.zeroGravityCameraRoll;
            changed.add("camera_roll");
        }
        if (data.elytraRollEnabled != defaults.elytraRollEnabled) {
            data.elytraRollEnabled = defaults.elytraRollEnabled;
            changed.add("elytra_roll");
        }
        if (data.zeroGravityPlayerSelfStabilize != defaults.zeroGravityPlayerSelfStabilize) {
            data.zeroGravityPlayerSelfStabilize = defaults.zeroGravityPlayerSelfStabilize;
            changed.add("self_stabilize");
        }
        if (data.zeroGravityUnlimitedLook != defaults.zeroGravityUnlimitedLook) {
            data.zeroGravityUnlimitedLook = defaults.zeroGravityUnlimitedLook;
            changed.add("unlimited_look");
        }
        if (data.zeroGravityMobWander != defaults.zeroGravityMobWander) {
            data.zeroGravityMobWander = defaults.zeroGravityMobWander;
            changed.add("mob_wander");
        }
        if (data.zeroGravityMobAggro != defaults.zeroGravityMobAggro) {
            data.zeroGravityMobAggro = defaults.zeroGravityMobAggro;
            changed.add("mob_aggro");
        }
        if (data.zeroGravityMobPathfinding != defaults.zeroGravityMobPathfinding) {
            data.zeroGravityMobPathfinding = defaults.zeroGravityMobPathfinding;
            changed.add("mob_pathfinding");
        }
        if (Double.compare(data.zeroGravityMobAggroRange, defaults.zeroGravityMobAggroRange) != 0) {
            data.zeroGravityMobAggroRange = defaults.zeroGravityMobAggroRange;
            changed.add("aggro_range");
        }
        if (data.chunkSkipEnabled != defaults.chunkSkipEnabled) {
            data.chunkSkipEnabled = defaults.chunkSkipEnabled;
            changed.add("chunk_skip");
        }
        if (Double.compare(data.zeroGravityThrust, defaults.zeroGravityThrust) != 0) {
            data.zeroGravityThrust = defaults.zeroGravityThrust;
            changed.add("thrust");
        }
        if (Double.compare(data.zeroGravityLift, defaults.zeroGravityLift) != 0) {
            data.zeroGravityLift = defaults.zeroGravityLift;
            changed.add("lift");
        }
        if (Double.compare(data.zeroGravitySpinDamping, defaults.zeroGravitySpinDamping) != 0) {
            data.zeroGravitySpinDamping = defaults.zeroGravitySpinDamping;
            changed.add("spin_damping");
        }
        if (Double.compare(data.zeroGravitySpinMaxSpeed, defaults.zeroGravitySpinMaxSpeed) != 0) {
            data.zeroGravitySpinMaxSpeed = defaults.zeroGravitySpinMaxSpeed;
            changed.add("spin_max_speed");
        }
        return List.copyOf(changed);
    }

    private static Data copyDataInternal(Data source) {
        Data target = new Data();
        if (source == null) {
            return target;
        }
        target.configVersion = source.configVersion;
        target.autoActivateForDependents = source.autoActivateForDependents;
        target.defaultFactor = source.defaultFactor;
        target.dragMode = source.dragMode;
        target.jumpMode = source.jumpMode;
        target.fallDamageMode = source.fallDamageMode;
        target.chunkSkipEnabled = source.chunkSkipEnabled;
        target.highSpeedThreshold = source.highSpeedThreshold;
        target.stopSpeedThreshold = source.stopSpeedThreshold;
        target.stopTicks = source.stopTicks;
        target.persistentEntityStates = source.persistentEntityStates;
        target.cacheTtlTicks = source.cacheTtlTicks;
        target.zeroGravityLift = source.zeroGravityLift;
        target.terminalVelocity = source.terminalVelocity;
        target.zeroGravityThrust = source.zeroGravityThrust;
        target.zeroGravityMobWander = source.zeroGravityMobWander;
        target.zeroGravityTumbling = source.zeroGravityTumbling;
        target.zeroGravityCameraRoll = source.zeroGravityCameraRoll;
        target.zeroGravityMobAggro = source.zeroGravityMobAggro;
        target.zeroGravityMobAggroRange = source.zeroGravityMobAggroRange;
        target.zeroGravityMobPathfinding = source.zeroGravityMobPathfinding;
        target.zeroGravityPlayerSelfStabilize = source.zeroGravityPlayerSelfStabilize;
        target.zeroGravitySpinDamping = source.zeroGravitySpinDamping;
        target.zeroGravitySpinMaxSpeed = source.zeroGravitySpinMaxSpeed;
        target.zeroGravityUnlimitedLook = source.zeroGravityUnlimitedLook;
        target.elytraRollEnabled = source.elytraRollEnabled;
        target.presets = new LinkedHashMap<>();
        if (source.presets != null) {
            for (Map.Entry<String, PresetData> entry : source.presets.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) {
                    continue;
                }
                PresetData value = entry.getValue();
                PresetData copy = new PresetData();
                copy.factor = value.factor;
                copy.dragMode = value.dragMode;
                copy.jumpMode = value.jumpMode;
                copy.fallDamageMode = value.fallDamageMode;
                copy.terminalVelocity = value.terminalVelocity;
                target.presets.put(entry.getKey(), copy);
            }
        }
        return target;
    }

    private static void writeConfig(Data data) {
        if (configPath == null) {
            return;
        }
        try {
            Files.createDirectories(configPath.getParent());
            Files.writeString(configPath, GSON.toJson(data));
        } catch (IOException exception) {
            LOGGER.error("Could not write {}", configPath, exception);
        }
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
        double spinDamping = finiteOr(data.zeroGravitySpinDamping, 0.85, 0.5, 1.0);
        double spinMaxSpeed = finiteOr(data.zeroGravitySpinMaxSpeed, 3.0, 0.5, 10.0);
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
                data.zeroGravityMobPathfinding,
                data.zeroGravityPlayerSelfStabilize,
                spinDamping,
                spinMaxSpeed,
                data.zeroGravityUnlimitedLook,
                data.elytraRollEnabled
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
