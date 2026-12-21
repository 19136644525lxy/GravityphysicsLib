package github.yifei.gravityphysicslib.internal;

import github.yifei.gravityphysicslib.api.GravityOptions;
import github.yifei.gravityphysicslib.api.GravityPhysics;

import java.util.Locale;

/**
 * Parses command-line gravity option strings such as
 * {@code drag=vanilla,jump=constant_height,fall=calibrated}.
 * Fields not mentioned inherit the global configuration.
 */
public final class GravityOptionParser {
    private GravityOptionParser() {
    }

    /** An option parse failure carrying a translation key and its format arguments. */
    public static final class ParseException extends IllegalArgumentException {
        private final String translationKey;
        private final Object[] args;

        public ParseException(String translationKey, Object... args) {
            super(translationKey);
            this.translationKey = translationKey;
            this.args = args;
        }

        public String translationKey() {
            return translationKey;
        }

        public Object[] args() {
            return args;
        }
    }

    public static GravityOptions parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ParseException("gravityphysicslib.option.error.empty");
        }
        GravityOptions options = GravityOptions.INHERIT;
        String trimmed = raw.trim();
        if (trimmed.equalsIgnoreCase("inherit")) {
            return options;
        }
        for (String token : trimmed.split(",", -1)) {
            String entry = token.trim();
            if (entry.isEmpty()) {
                throw new ParseException("gravityphysicslib.option.error.empty_entry");
            }
            if (entry.equalsIgnoreCase("inherit")) {
                throw new ParseException("gravityphysicslib.option.error.inherit_alone");
            }
            int separator = entry.indexOf('=');
            if (separator <= 0 || separator == entry.length() - 1) {
                throw new ParseException("gravityphysicslib.option.error.format", entry);
            }
            String key = entry.substring(0, separator).trim().toLowerCase(Locale.ROOT);
            String value = entry.substring(separator + 1).trim().toLowerCase(Locale.ROOT);
            options = switch (key) {
                case "drag" -> options.withDragMode(parseDrag(value));
                case "jump" -> options.withJumpMode(parseJump(value));
                case "fall" -> options.withFallDamageMode(parseFall(value));
                case "terminal" -> options.withTerminalVelocity(parseTerminal(value));
                default -> throw new ParseException(
                        "gravityphysicslib.option.error.unknown_key", key);
            };
        }
        return options;
    }

    private static GravityOptions.DragMode parseDrag(String value) {
        return switch (value) {
            case "off" -> GravityOptions.DragMode.OFF;
            case "vanilla" -> GravityOptions.DragMode.VANILLA;
            case "inherit" -> null;
            default -> throw new ParseException(
                    "gravityphysicslib.option.error.drag", value);
        };
    }

    private static GravityOptions.JumpMode parseJump(String value) {
        return switch (value) {
            case "realistic" -> GravityOptions.JumpMode.REALISTIC;
            case "constant_height" -> GravityOptions.JumpMode.CONSTANT_HEIGHT;
            case "inherit" -> null;
            default -> throw new ParseException(
                    "gravityphysicslib.option.error.jump", value);
        };
    }

    private static GravityOptions.FallDamageMode parseFall(String value) {
        return switch (value) {
            case "calibrated" -> GravityOptions.FallDamageMode.CALIBRATED;
            case "vanilla" -> GravityOptions.FallDamageMode.VANILLA;
            case "inherit" -> null;
            default -> throw new ParseException(
                    "gravityphysicslib.option.error.fall", value);
        };
    }

    private static Double parseTerminal(String value) {
        if (value.equals("inherit")) {
            return null;
        }
        try {
            double velocity = Double.parseDouble(value);
            if (!Double.isFinite(velocity) || velocity < 0.0
                    || velocity > GravityPhysics.MAX_TERMINAL_VELOCITY) {
                throw new NumberFormatException("out of range");
            }
            return velocity;
        } catch (NumberFormatException exception) {
            throw new ParseException(
                    "gravityphysicslib.option.error.terminal", value);
        }
    }
}
