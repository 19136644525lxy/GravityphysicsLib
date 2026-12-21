package github.yifei.gravityphysicslib.api;

/**
 * Optional per-state overrides for physical behaviour. A null component means
 * "inherit the value from the global configuration"; use {@link #INHERIT} to
 * inherit all three. Instances are immutable.
 */
public record GravityOptions(DragMode dragMode, JumpMode jumpMode, FallDamageMode fallDamageMode) {
    public enum DragMode { OFF, VANILLA }

    public enum JumpMode { REALISTIC, CONSTANT_HEIGHT }

    public enum FallDamageMode { CALIBRATED, VANILLA }

    public static final GravityOptions INHERIT = new GravityOptions(null, null, null);

    public GravityOptions {
        // null components are intentional: they mean "inherit global config".
    }

    public GravityOptions withDragMode(DragMode mode) {
        return new GravityOptions(mode, jumpMode, fallDamageMode);
    }

    public GravityOptions withJumpMode(JumpMode mode) {
        return new GravityOptions(dragMode, mode, fallDamageMode);
    }

    public GravityOptions withFallDamageMode(FallDamageMode mode) {
        return new GravityOptions(dragMode, jumpMode, mode);
    }

    public boolean overridesAnything() {
        return dragMode != null || jumpMode != null || fallDamageMode != null;
    }
}
