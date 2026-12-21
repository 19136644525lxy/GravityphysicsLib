package github.yifei.gravityphysicslib.api;

import github.yifei.gravityphysicslib.config.GravityConfig;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Built-in gravity presets. Factors are relative to Earth gravity. */
public final class GravityPresets {
    public static final String VANILLA_ID = "vanilla";

    public static final GravityState VANILLA = new GravityState(VANILLA_ID,
            GravityPhysics.VANILLA_LIVING_GRAVITY / GravityPhysics.EARTH_GRAVITY, 0);
    public static final GravityState EARTH = new GravityState("earth", 1.0, 0);
    public static final GravityState MOON = new GravityState("moon", GravityPhysics.MOON_FACTOR, 0);
    public static final GravityState MARS = new GravityState("mars", GravityPhysics.MARS_FACTOR, 0);
    public static final GravityState JUPITER = new GravityState("jupiter", GravityPhysics.JUPITER_FACTOR, 0);
    public static final GravityState ZERO_G = new GravityState("zero_g", 0.0, 0);

    private static final Map<String, GravityState> PRESETS = new LinkedHashMap<>();

    static {
        for (GravityState state : new GravityState[]{VANILLA, EARTH, MOON, MARS, JUPITER, ZERO_G}) {
            PRESETS.put(state.id(), state);
        }
    }

    private GravityPresets() {
    }

    public static Map<String, GravityState> all() {
        Map<String, GravityState> combined = new LinkedHashMap<>(PRESETS);
        combined.putAll(GravityConfig.customPresets());
        return Map.copyOf(combined);
    }

    public static Optional<GravityState> byId(String id) {
        if (id == null) {
            return Optional.empty();
        }
        String key = id.toLowerCase(Locale.ROOT);
        GravityState custom = GravityConfig.customPresets().get(key);
        return custom != null ? Optional.of(custom)
                : Optional.ofNullable(PRESETS.get(key));
    }
}
