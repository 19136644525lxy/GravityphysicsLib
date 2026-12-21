package github.yifei.gravityphysicslib.api;

/**
 * Optional per-state overrides for physical behaviour. A null component means
 * "inherit the value from the global configuration"; use {@link #INHERIT} to
 * inherit every field. {@code terminalVelocity} is a maximum downward speed in
 * blocks/tick; null inherits the configured value and 0 explicitly disables the
 * cap. Instances are immutable.
 */
public record GravityOptions(DragMode dragMode, JumpMode jumpMode, FallDamageMode fallDamageMode,
                             Double terminalVelocity) {
    public enum DragMode { OFF, VANILLA }

    public enum JumpMode { REALISTIC, CONSTANT_HEIGHT }

    public enum FallDamageMode { CALIBRATED, VANILLA }

    public static final GravityOptions INHERIT = new GravityOptions(null, null, null, null);

    public GravityOptions {
        if (terminalVelocity != null
                && (!Double.isFinite(terminalVelocity)
                || terminalVelocity < 0.0
                || terminalVelocity > GravityPhysics.MAX_TERMINAL_VELOCITY)) {
            throw new IllegalArgumentException(
                    "Terminal velocity must be finite and between 0 and "
                            + GravityPhysics.MAX_TERMINAL_VELOCITY + ": " + terminalVelocity);
        }
    }

    public GravityOptions(DragMode dragMode, JumpMode jumpMode, FallDamageMode fallDamageMode) {
        this(dragMode, jumpMode, fallDamageMode, null);
    }

    public GravityOptions withDragMode(DragMode mode) {
        return new GravityOptions(mode, jumpMode, fallDamageMode, terminalVelocity);
    }

    public GravityOptions withJumpMode(JumpMode mode) {
        return new GravityOptions(dragMode, mode, fallDamageMode, terminalVelocity);
    }

    public GravityOptions withFallDamageMode(FallDamageMode mode) {
        return new GravityOptions(dragMode, jumpMode, mode, terminalVelocity);
    }

    public GravityOptions withTerminalVelocity(Double velocity) {
        return new GravityOptions(dragMode, jumpMode, fallDamageMode, velocity);
    }

    public boolean overridesAnything() {
        return dragMode != null || jumpMode != null || fallDamageMode != null
                || terminalVelocity != null;
    }
}
