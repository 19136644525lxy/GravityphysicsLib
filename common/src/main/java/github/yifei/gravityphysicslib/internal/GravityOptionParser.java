package github.yifei.gravityphysicslib.internal;

import github.yifei.gravityphysicslib.api.GravityOptions;

import java.util.Locale;

/**
 * Parses command-line gravity option strings such as
 * {@code drag=vanilla,jump=constant_height,fall=calibrated}.
 * Fields not mentioned inherit the global configuration.
 */
public final class GravityOptionParser {
    private GravityOptionParser() {
    }

    public static GravityOptions parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("重力选项不能为空");
        }
        GravityOptions options = GravityOptions.INHERIT;
        String trimmed = raw.trim();
        if (trimmed.equalsIgnoreCase("inherit")) {
            return options;
        }
        for (String token : trimmed.split(",", -1)) {
            String entry = token.trim();
            if (entry.isEmpty()) {
                throw new IllegalArgumentException("重力选项中有空项");
            }
            if (entry.equalsIgnoreCase("inherit")) {
                throw new IllegalArgumentException("inherit 只能单独使用");
            }
            int separator = entry.indexOf('=');
            if (separator <= 0 || separator == entry.length() - 1) {
                throw new IllegalArgumentException("选项应为 键=值，例如 drag=vanilla：" + entry);
            }
            String key = entry.substring(0, separator).trim().toLowerCase(Locale.ROOT);
            String value = entry.substring(separator + 1).trim().toLowerCase(Locale.ROOT);
            options = switch (key) {
                case "drag" -> options.withDragMode(parseDrag(value));
                case "jump" -> options.withJumpMode(parseJump(value));
                case "fall" -> options.withFallDamageMode(parseFall(value));
                default -> throw new IllegalArgumentException(
                        "未知选项键 " + key + "，可用：drag, jump, fall");
            };
        }
        return options;
    }

    private static GravityOptions.DragMode parseDrag(String value) {
        return switch (value) {
            case "off" -> GravityOptions.DragMode.OFF;
            case "vanilla" -> GravityOptions.DragMode.VANILLA;
            case "inherit" -> null;
            default -> throw new IllegalArgumentException(
                    "drag 只能为 off、vanilla 或 inherit：" + value);
        };
    }

    private static GravityOptions.JumpMode parseJump(String value) {
        return switch (value) {
            case "realistic" -> GravityOptions.JumpMode.REALISTIC;
            case "constant_height" -> GravityOptions.JumpMode.CONSTANT_HEIGHT;
            case "inherit" -> null;
            default -> throw new IllegalArgumentException(
                    "jump 只能为 realistic、constant_height 或 inherit：" + value);
        };
    }

    private static GravityOptions.FallDamageMode parseFall(String value) {
        return switch (value) {
            case "calibrated" -> GravityOptions.FallDamageMode.CALIBRATED;
            case "vanilla" -> GravityOptions.FallDamageMode.VANILLA;
            case "inherit" -> null;
            default -> throw new IllegalArgumentException(
                    "fall 只能为 calibrated、vanilla 或 inherit：" + value);
        };
    }
}
