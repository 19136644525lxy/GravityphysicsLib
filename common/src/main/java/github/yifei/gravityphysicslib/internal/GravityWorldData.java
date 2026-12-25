package github.yifei.gravityphysicslib.internal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import github.yifei.gravityphysicslib.api.GravityOptions;
import github.yifei.gravityphysicslib.api.GravityPhysics;
import github.yifei.gravityphysicslib.api.GravityState;
import github.yifei.gravityphysicslib.api.GravityZone;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Per-save state: whether realistic gravity was activated and entity overrides. */
public final class GravityWorldData extends SavedData {
    public record StoredState(String id, double factor, int priority, long expiresAt,
                              Optional<String> dragMode, Optional<String> jumpMode,
                              Optional<String> fallDamageMode,
                              Optional<Double> terminalVelocity) {
        public static final Codec<StoredState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.optionalFieldOf("id", "custom").forGetter(StoredState::id),
                Codec.DOUBLE.optionalFieldOf("factor", 1.0).forGetter(StoredState::factor),
                Codec.INT.optionalFieldOf("priority", 0).forGetter(StoredState::priority),
                Codec.LONG.optionalFieldOf("expiresAt", 0L).forGetter(StoredState::expiresAt),
                Codec.STRING.optionalFieldOf("dragMode").forGetter(StoredState::dragMode),
                Codec.STRING.optionalFieldOf("jumpMode").forGetter(StoredState::jumpMode),
                Codec.STRING.optionalFieldOf("fallDamageMode").forGetter(StoredState::fallDamageMode),
                Codec.DOUBLE.optionalFieldOf("terminalVelocity")
                        .forGetter(StoredState::terminalVelocity)
        ).apply(instance, StoredState::new));

        public StoredState(String id, double factor, int priority, long expiresAt) {
            this(id, factor, priority, expiresAt, Optional.empty(), Optional.empty(),
                    Optional.empty(), Optional.empty());
        }

        public StoredState(String id, double factor, int priority, long expiresAt,
                           Optional<String> dragMode, Optional<String> jumpMode,
                           Optional<String> fallDamageMode) {
            this(id, factor, priority, expiresAt, dragMode, jumpMode, fallDamageMode,
                    Optional.empty());
        }

        public StoredState(String id, double factor, int priority, long expiresAt, GravityOptions options) {
            this(id, factor, priority, expiresAt,
                    storeOption(options == null ? null : options.dragMode(),
                            GravityOptions.DragMode.class),
                    storeOption(options == null ? null : options.jumpMode(),
                            GravityOptions.JumpMode.class),
                    storeOption(options == null ? null : options.fallDamageMode(),
                            GravityOptions.FallDamageMode.class),
                    Optional.ofNullable(options == null ? null : options.terminalVelocity()));
        }

        public StoredState {
            if (id == null || id.isBlank()) {
                id = "custom";
            }
            if (!Double.isFinite(factor)) {
                factor = 0.0;
            }
            factor = Math.clamp(factor, 0.0, GravityPhysics.MAX_FACTOR);
            expiresAt = Math.max(0L, expiresAt);
            dragMode = normalizeOption(dragMode, GravityOptions.DragMode.class);
            jumpMode = normalizeOption(jumpMode, GravityOptions.JumpMode.class);
            fallDamageMode = normalizeOption(fallDamageMode, GravityOptions.FallDamageMode.class);
            terminalVelocity = normalizeTerminal(terminalVelocity);
        }

        public boolean isExpired(long now) {
            return expiresAt > 0L && now >= expiresAt;
        }

        public GravityState toState() {
            return new GravityState(id, factor, priority,
                    optionsFrom(dragMode, jumpMode, fallDamageMode, terminalVelocity));
        }
    }

    /** A persisted global or per-dimension default; its tier is implicit. */
    public record StoredDefault(String id, double factor, Optional<String> dragMode,
                                Optional<String> jumpMode, Optional<String> fallDamageMode,
                                Optional<Double> terminalVelocity) {
        public static final Codec<StoredDefault> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.optionalFieldOf("id", "default").forGetter(StoredDefault::id),
                Codec.DOUBLE.optionalFieldOf("factor", 1.0).forGetter(StoredDefault::factor),
                Codec.STRING.optionalFieldOf("dragMode").forGetter(StoredDefault::dragMode),
                Codec.STRING.optionalFieldOf("jumpMode").forGetter(StoredDefault::jumpMode),
                Codec.STRING.optionalFieldOf("fallDamageMode").forGetter(StoredDefault::fallDamageMode),
                Codec.DOUBLE.optionalFieldOf("terminalVelocity")
                        .forGetter(StoredDefault::terminalVelocity)
        ).apply(instance, StoredDefault::new));

        public StoredDefault(String id, double factor) {
            this(id, factor, Optional.empty(), Optional.empty(), Optional.empty(),
                    Optional.empty());
        }

        public StoredDefault(String id, double factor, Optional<String> dragMode,
                             Optional<String> jumpMode, Optional<String> fallDamageMode) {
            this(id, factor, dragMode, jumpMode, fallDamageMode, Optional.empty());
        }

        public StoredDefault(String id, double factor, GravityOptions options) {
            this(id, factor,
                    storeOption(options == null ? null : options.dragMode(),
                            GravityOptions.DragMode.class),
                    storeOption(options == null ? null : options.jumpMode(),
                            GravityOptions.JumpMode.class),
                    storeOption(options == null ? null : options.fallDamageMode(),
                            GravityOptions.FallDamageMode.class),
                    Optional.ofNullable(options == null ? null : options.terminalVelocity()));
        }

        public StoredDefault {
            if (id == null || id.isBlank()) {
                id = "default";
            }
            if (!Double.isFinite(factor)) {
                factor = 0.0;
            }
            factor = Math.clamp(factor, 0.0, GravityPhysics.MAX_FACTOR);
            dragMode = normalizeOption(dragMode, GravityOptions.DragMode.class);
            jumpMode = normalizeOption(jumpMode, GravityOptions.JumpMode.class);
            fallDamageMode = normalizeOption(fallDamageMode, GravityOptions.FallDamageMode.class);
            terminalVelocity = normalizeTerminal(terminalVelocity);
        }

        public GravityState toState(int priority) {
            return new GravityState(id, factor, priority,
                    optionsFrom(dragMode, jumpMode, fallDamageMode, terminalVelocity));
        }
    }

    /** A persisted spherical gravity zone. Coordinates and radius use entity positions. */
    public record StoredZone(String id, double x, double y, double z, double radius,
                             int priority, StoredDefault state) {
        public static final Codec<StoredZone> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.optionalFieldOf("id", "zone").forGetter(StoredZone::id),
                Codec.DOUBLE.optionalFieldOf("x", 0.0).forGetter(StoredZone::x),
                Codec.DOUBLE.optionalFieldOf("y", 0.0).forGetter(StoredZone::y),
                Codec.DOUBLE.optionalFieldOf("z", 0.0).forGetter(StoredZone::z),
                Codec.DOUBLE.optionalFieldOf("radius", 16.0).forGetter(StoredZone::radius),
                Codec.INT.optionalFieldOf("priority", 0).forGetter(StoredZone::priority),
                StoredDefault.CODEC.optionalFieldOf("state", new StoredDefault("zone", 1.0))
                        .forGetter(StoredZone::state)
        ).apply(instance, StoredZone::new));

        public StoredZone {
            if (id == null || id.isBlank()) {
                id = "zone";
            }
            if (!Double.isFinite(x)) {
                x = 0.0;
            }
            if (!Double.isFinite(y)) {
                y = 0.0;
            }
            if (!Double.isFinite(z)) {
                z = 0.0;
            }
            if (!Double.isFinite(radius) || radius <= 0.0) {
                radius = 16.0;
            }
            state = state == null ? new StoredDefault("zone", 1.0) : state;
        }

        public GravityZone toZone() {
            return new GravityZone(id, x, y, z, radius, state.toState(priority));
        }

        /** Allocation-free containment test used by the per-tick resolution path. */
        public boolean contains(double px, double py, double pz) {
            double dx = px - x;
            double dy = py - y;
            double dz = pz - z;
            return dx * dx + dy * dy + dz * dz <= radius * radius;
        }

        public static StoredZone from(GravityZone zone) {
            GravityState value = zone.state();
            return new StoredZone(zone.id(), zone.x(), zone.y(), zone.z(), zone.radius(),
                    value.priority(),
                    new StoredDefault(value.id(), value.factor(), value.options()));
        }
    }

    /** Saved state of the random gravity preset game. */
    public record ShuffleData(boolean running, boolean paused, int intervalSeconds,
                              int ticksRemaining, String currentPreset) {
        public static final Codec<ShuffleData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("running", false).forGetter(ShuffleData::running),
                Codec.BOOL.optionalFieldOf("paused", false).forGetter(ShuffleData::paused),
                Codec.INT.optionalFieldOf("intervalSeconds", GravityShuffle.DEFAULT_INTERVAL_SECONDS)
                        .forGetter(ShuffleData::intervalSeconds),
                Codec.INT.optionalFieldOf("ticksRemaining", 0).forGetter(ShuffleData::ticksRemaining),
                Codec.STRING.optionalFieldOf("currentPreset", "").forGetter(ShuffleData::currentPreset)
        ).apply(instance, ShuffleData::new));

        public ShuffleData {
            intervalSeconds = GravityShuffle.clampInterval(intervalSeconds);
            ticksRemaining = Math.max(0, Math.min(
                    intervalSeconds * GravityShuffle.TICKS_PER_SECOND, ticksRemaining));
            currentPreset = GravityPresetDisplay.normalize(currentPreset);
            if (!running) {
                paused = false;
                ticksRemaining = 0;
                currentPreset = "";
            } else if (currentPreset.isEmpty()) {
                running = false;
                paused = false;
                ticksRemaining = 0;
            }
        }

        public static ShuffleData stopped() {
            return new ShuffleData(false, false, GravityShuffle.DEFAULT_INTERVAL_SECONDS, 0, "");
        }

        public ShuffleData withPaused(boolean paused) {
            return new ShuffleData(running, paused, intervalSeconds, ticksRemaining, currentPreset);
        }

        public ShuffleData withTicksRemaining(int ticksRemaining) {
            return new ShuffleData(running, paused, intervalSeconds, ticksRemaining, currentPreset);
        }

        /**
         * Changes the switch interval and restarts the countdown from the new
         * interval. The paused flag and current preset are preserved.
         */
        public ShuffleData withIntervalSeconds(int intervalSeconds) {
            if (!running) {
                return this;
            }
            int interval = GravityShuffle.clampInterval(intervalSeconds);
            return new ShuffleData(running, paused, interval,
                    GravityShuffle.ticksForSeconds(interval), currentPreset);
        }
    }

    // NBT compound keys must be strings, so the runtime integer priority keys
    // are encoded as decimal strings and parsed back on load.
    private static final Codec<Map<String, Map<Integer, StoredState>>> STATES_CODEC =
            Codec.unboundedMap(Codec.STRING,
                            Codec.unboundedMap(Codec.STRING, StoredState.CODEC))
                    .xmap(GravityWorldData::statesFromCodec, GravityWorldData::statesToCodec);
    private static final Codec<Map<String, StoredDefault>> DIMENSION_DEFAULTS_CODEC =
            Codec.unboundedMap(Codec.STRING, StoredDefault.CODEC);
    private static final Codec<Map<String, Map<String, StoredZone>>> ZONES_CODEC =
            Codec.unboundedMap(Codec.STRING,
                    Codec.unboundedMap(Codec.STRING, StoredZone.CODEC));

    public static final Codec<GravityWorldData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("active", false).forGetter(GravityWorldData::isActive),
            STATES_CODEC.optionalFieldOf("entityStates", Map.of()).forGetter(GravityWorldData::getEntityStates),
            StoredDefault.CODEC.optionalFieldOf("globalDefault")
                    .forGetter(data -> Optional.ofNullable(data.getGlobalDefault())),
            DIMENSION_DEFAULTS_CODEC.optionalFieldOf("dimensionDefaults", Map.of())
                    .forGetter(GravityWorldData::getDimensionDefaults),
            ZONES_CODEC.optionalFieldOf("zones", Map.of())
                    .forGetter(GravityWorldData::getZones),
            ShuffleData.CODEC.optionalFieldOf("shuffle", ShuffleData.stopped())
                    .forGetter(GravityWorldData::getShuffle)
    ).apply(instance, GravityWorldData::new));

    // Must stay after CODEC: static fields initialize in source order.
    public static final SavedDataType<GravityWorldData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("gravityphysicslib", "world"),
            GravityWorldData::new,
            GravityWorldData.CODEC,
            DataFixTypes.LEVEL
    );

    private boolean active;
    private final Map<String, Map<Integer, StoredState>> entityStates = new HashMap<>();
    private StoredDefault globalDefault;
    private final Map<String, StoredDefault> dimensionDefaults = new HashMap<>();
    private final Map<String, Map<String, StoredZone>> zones = new HashMap<>();
    private ShuffleData shuffle = ShuffleData.stopped();

    GravityWorldData() {
    }

    private GravityWorldData(boolean active,
                             Map<String, Map<Integer, StoredState>> states,
                             Optional<StoredDefault> globalDefault,
                             Map<String, StoredDefault> dimensionDefaults,
                             Map<String, Map<String, StoredZone>> zones,
                             ShuffleData shuffle) {
        this.active = active;
        states.forEach((uuid, byPriority) ->
                this.entityStates.put(uuid, new HashMap<>(byPriority == null ? Map.of() : byPriority)));
        this.globalDefault = globalDefault.orElse(null);
        dimensionDefaults.forEach((dimension, state) -> {
            if (dimension != null && state != null) {
                this.dimensionDefaults.put(dimension, state);
            }
        });
        zones.forEach((dimension, byId) -> {
            if (dimension != null && byId != null && !byId.isEmpty()) {
                Map<String, StoredZone> copy = new HashMap<>();
                byId.forEach((id, zone) -> {
                    if (id != null && zone != null) {
                        copy.put(id, zone);
                    }
                });
                if (!copy.isEmpty()) {
                    this.zones.put(dimension, copy);
                }
            }
        });
        this.shuffle = shuffle == null ? ShuffleData.stopped() : shuffle;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        if (this.active != active) {
            this.active = active;
            setDirty();
        }
    }

    public Map<String, Map<Integer, StoredState>> getEntityStates() {
        return entityStates;
    }

    public StoredDefault getGlobalDefault() {
        return globalDefault;
    }

    public void setGlobalDefault(StoredDefault state) {
        if (!Objects.equals(globalDefault, state)) {
            globalDefault = state;
            setDirty();
        }
    }

    public ShuffleData getShuffle() {
        return shuffle;
    }

    public void setShuffle(ShuffleData shuffle) {
        ShuffleData normalized = shuffle == null ? ShuffleData.stopped() : shuffle;
        if (!Objects.equals(this.shuffle, normalized)) {
            this.shuffle = normalized;
            setDirty();
        }
    }

    public Map<String, StoredDefault> getDimensionDefaults() {
        return dimensionDefaults;
    }

    public void setDimensionDefault(String dimension, StoredDefault state) {
        if (dimension == null || dimension.isBlank()) {
            return;
        }
        StoredDefault previous = state == null
                ? dimensionDefaults.remove(dimension)
                : dimensionDefaults.put(dimension, state);
        if (!Objects.equals(previous, state)) {
            setDirty();
        }
    }

    public Map<String, Map<String, StoredZone>> getZones() {
        return zones;
    }

    public void setZone(String dimension, StoredZone zone) {
        if (dimension == null || dimension.isBlank() || zone == null) {
            return;
        }
        Map<String, StoredZone> byId = zones.computeIfAbsent(dimension,
                ignored -> new HashMap<>());
        StoredZone previous = byId.put(zone.id(), zone);
        if (!Objects.equals(previous, zone)) {
            setDirty();
        }
    }

    public boolean removeZone(String dimension, String id) {
        if (dimension == null || id == null) {
            return false;
        }
        Map<String, StoredZone> byId = zones.get(dimension);
        if (byId == null) {
            return false;
        }
        boolean removed = byId.remove(id) != null;
        if (byId.isEmpty()) {
            zones.remove(dimension);
        }
        if (removed) {
            setDirty();
        }
        return removed;
    }

    public void clearZones(String dimension) {
        if (dimension != null && zones.remove(dimension) != null) {
            setDirty();
        }
    }

    public static Map<Integer, StoredState> copyStates(Map<Integer, StoredState> states) {
        return new LinkedHashMap<>(states);
    }

    private static Map<String, Map<Integer, StoredState>> statesFromCodec(
            Map<String, Map<String, StoredState>> encoded) {
        Map<String, Map<Integer, StoredState>> states = new HashMap<>();
        encoded.forEach((uuid, byPriority) -> {
            Map<Integer, StoredState> parsed = new HashMap<>();
            if (byPriority != null) {
                byPriority.forEach((key, state) -> {
                    if (state == null) {
                        return;
                    }
                    try {
                        parsed.put(Integer.parseInt(key), state);
                    } catch (NumberFormatException exception) {
                        // Ignore malformed priority keys instead of breaking the save.
                    }
                });
            }
            if (!parsed.isEmpty()) {
                states.put(uuid, parsed);
            }
        });
        return states;
    }

    private static Map<String, Map<String, StoredState>> statesToCodec(
            Map<String, Map<Integer, StoredState>> states) {
        Map<String, Map<String, StoredState>> encoded = new HashMap<>();
        states.forEach((uuid, byPriority) -> {
            if (byPriority == null || byPriority.isEmpty()) {
                return;
            }
            Map<String, StoredState> priorities = new HashMap<>();
            byPriority.forEach((priority, state) -> {
                if (priority != null && state != null) {
                    priorities.put(Integer.toString(priority), state);
                }
            });
            if (!priorities.isEmpty()) {
                encoded.put(uuid, priorities);
            }
        });
        return encoded;
    }

    private static <E extends Enum<E>> Optional<String> storeOption(E value, Class<E> type) {
        if (value == null) {
            return Optional.empty();
        }
        return Optional.of(Enum.valueOf(type, value.name()).name());
    }

    private static <E extends Enum<E>> Optional<String> normalizeOption(Optional<String> raw, Class<E> type) {
        if (raw == null || raw.isEmpty()) {
            return Optional.empty();
        }
        String value = raw.get().trim().toUpperCase(Locale.ROOT);
        try {
            return Optional.of(Enum.valueOf(type, value).name());
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static Optional<Double> normalizeTerminal(Optional<Double> raw) {
        if (raw == null || raw.isEmpty()) {
            return Optional.empty();
        }
        Double value = raw.get();
        if (value == null || !Double.isFinite(value) || value < 0.0
                || value > GravityPhysics.MAX_TERMINAL_VELOCITY) {
            return Optional.empty();
        }
        return Optional.of(value);
    }

    private static <E extends Enum<E>> E parseOption(Optional<String> raw, Class<E> type) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            return Enum.valueOf(type, raw.get());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static GravityOptions optionsFrom(Optional<String> drag, Optional<String> jump,
                                              Optional<String> fall,
                                              Optional<Double> terminal) {
        return new GravityOptions(
                parseOption(drag, GravityOptions.DragMode.class),
                parseOption(jump, GravityOptions.JumpMode.class),
                parseOption(fall, GravityOptions.FallDamageMode.class),
                terminal == null ? null : terminal.orElse(null));
    }
}
