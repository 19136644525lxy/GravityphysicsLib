package github.yifei.gravityphysicslib.internal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import github.yifei.gravityphysicslib.api.GravityOptions;
import github.yifei.gravityphysicslib.api.GravityPhysics;
import github.yifei.gravityphysicslib.api.GravityState;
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
                              Optional<String> fallDamageMode) {
        public static final Codec<StoredState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.optionalFieldOf("id", "custom").forGetter(StoredState::id),
                Codec.DOUBLE.optionalFieldOf("factor", 1.0).forGetter(StoredState::factor),
                Codec.INT.optionalFieldOf("priority", 0).forGetter(StoredState::priority),
                Codec.LONG.optionalFieldOf("expiresAt", 0L).forGetter(StoredState::expiresAt),
                Codec.STRING.optionalFieldOf("dragMode").forGetter(StoredState::dragMode),
                Codec.STRING.optionalFieldOf("jumpMode").forGetter(StoredState::jumpMode),
                Codec.STRING.optionalFieldOf("fallDamageMode").forGetter(StoredState::fallDamageMode)
        ).apply(instance, StoredState::new));

        public StoredState(String id, double factor, int priority, long expiresAt) {
            this(id, factor, priority, expiresAt, Optional.empty(), Optional.empty(), Optional.empty());
        }

        public StoredState(String id, double factor, int priority, long expiresAt, GravityOptions options) {
            this(id, factor, priority, expiresAt,
                    storeOption(options == null ? null : options.dragMode(),
                            GravityOptions.DragMode.class),
                    storeOption(options == null ? null : options.jumpMode(),
                            GravityOptions.JumpMode.class),
                    storeOption(options == null ? null : options.fallDamageMode(),
                            GravityOptions.FallDamageMode.class));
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
        }

        public boolean isExpired(long now) {
            return expiresAt > 0L && now >= expiresAt;
        }

        public GravityState toState() {
            return new GravityState(id, factor, priority,
                    optionsFrom(dragMode, jumpMode, fallDamageMode));
        }
    }

    /** A persisted global or per-dimension default; its tier is implicit. */
    public record StoredDefault(String id, double factor, Optional<String> dragMode,
                                Optional<String> jumpMode, Optional<String> fallDamageMode) {
        public static final Codec<StoredDefault> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.optionalFieldOf("id", "default").forGetter(StoredDefault::id),
                Codec.DOUBLE.optionalFieldOf("factor", 1.0).forGetter(StoredDefault::factor),
                Codec.STRING.optionalFieldOf("dragMode").forGetter(StoredDefault::dragMode),
                Codec.STRING.optionalFieldOf("jumpMode").forGetter(StoredDefault::jumpMode),
                Codec.STRING.optionalFieldOf("fallDamageMode").forGetter(StoredDefault::fallDamageMode)
        ).apply(instance, StoredDefault::new));

        public StoredDefault(String id, double factor) {
            this(id, factor, Optional.empty(), Optional.empty(), Optional.empty());
        }

        public StoredDefault(String id, double factor, GravityOptions options) {
            this(id, factor,
                    storeOption(options == null ? null : options.dragMode(),
                            GravityOptions.DragMode.class),
                    storeOption(options == null ? null : options.jumpMode(),
                            GravityOptions.JumpMode.class),
                    storeOption(options == null ? null : options.fallDamageMode(),
                            GravityOptions.FallDamageMode.class));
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
        }

        public GravityState toState(int priority) {
            return new GravityState(id, factor, priority,
                    optionsFrom(dragMode, jumpMode, fallDamageMode));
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

    public static final Codec<GravityWorldData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("active", false).forGetter(GravityWorldData::isActive),
            STATES_CODEC.optionalFieldOf("entityStates", Map.of()).forGetter(GravityWorldData::getEntityStates),
            StoredDefault.CODEC.optionalFieldOf("globalDefault")
                    .forGetter(data -> Optional.ofNullable(data.getGlobalDefault())),
            DIMENSION_DEFAULTS_CODEC.optionalFieldOf("dimensionDefaults", Map.of())
                    .forGetter(GravityWorldData::getDimensionDefaults)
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

    GravityWorldData() {
    }

    private GravityWorldData(boolean active,
                             Map<String, Map<Integer, StoredState>> states,
                             Optional<StoredDefault> globalDefault,
                             Map<String, StoredDefault> dimensionDefaults) {
        this.active = active;
        states.forEach((uuid, byPriority) ->
                this.entityStates.put(uuid, new HashMap<>(byPriority == null ? Map.of() : byPriority)));
        this.globalDefault = globalDefault.orElse(null);
        dimensionDefaults.forEach((dimension, state) -> {
            if (dimension != null && state != null) {
                this.dimensionDefaults.put(dimension, state);
            }
        });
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
                                              Optional<String> fall) {
        return new GravityOptions(
                parseOption(drag, GravityOptions.DragMode.class),
                parseOption(jump, GravityOptions.JumpMode.class),
                parseOption(fall, GravityOptions.FallDamageMode.class));
    }
}
