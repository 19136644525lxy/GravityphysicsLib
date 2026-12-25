package github.yifei.gravityphysicslib.internal;

import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.Map;

/**
 * Language-aware display names and colours for gravity presets.
 * Clients resolve the translation key using their own language; the English
 * name is the fallback for unsupported languages and custom preset ids.
 */
public final class GravityPresetDisplay {
    public static final int FALLBACK_COLOR = 0xFF77FF;

    private static final Map<String, Integer> COLORS = Map.ofEntries(
            Map.entry("vanilla", 0xAAAAAA),
            Map.entry("earth", 0x55FF55),
            Map.entry("moon", 0xE6E6FA),
            Map.entry("mars", 0xFF7043),
            Map.entry("jupiter", 0xFFB000),
            Map.entry("mercury", 0x9FA8B8),
            Map.entry("venus", 0xFFC0CB),
            Map.entry("sun", 0xFFFF55),
            Map.entry("saturn", 0xD8C48A),
            Map.entry("uranus", 0x66E0E0),
            Map.entry("neptune", 0x5B8CFF),
            Map.entry("pluto", 0xB39DDB),
            Map.entry("zero_g", 0x55FFFF)
    );

    private static final Map<String, String> ENGLISH_NAMES = Map.ofEntries(
            Map.entry("vanilla", "Vanilla"),
            Map.entry("earth", "Earth"),
            Map.entry("moon", "Moon"),
            Map.entry("mars", "Mars"),
            Map.entry("jupiter", "Jupiter"),
            Map.entry("mercury", "Mercury"),
            Map.entry("venus", "Venus"),
            Map.entry("sun", "Sun"),
            Map.entry("saturn", "Saturn"),
            Map.entry("uranus", "Uranus"),
            Map.entry("neptune", "Neptune"),
            Map.entry("pluto", "Pluto"),
            Map.entry("zero_g", "Zero-G")
    );

    private GravityPresetDisplay() {
    }

    public static String normalize(String id) {
        return id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
    }

    public static int color(String id) {
        return COLORS.getOrDefault(normalize(id), FALLBACK_COLOR);
    }

    public static String englishName(String id) {
        String normalized = normalize(id);
        return ENGLISH_NAMES.getOrDefault(normalized, normalized);
    }

    public static Component name(String id) {
        String normalized = normalize(id);
        if (normalized.isEmpty()) {
            return Component.literal("?").withStyle(style -> style.withColor(FALLBACK_COLOR));
        }
        return Component.translatableWithFallback(
                        "gravityphysicslib.preset." + normalized, englishName(normalized))
                .withStyle(style -> style.withColor(color(normalized)));
    }
}
