package github.yifei.gravityphysicslib.api;

import java.util.Objects;

/**
 * A gravity multiplier relative to Earth gravity. factor 1.0 is 9.81 m/s^2,
 * 0.0 is zero gravity. The id is the caller-facing state name, priority is
 * used when the state is installed through the service, and options can
 * override drag, jump and fall-damage behaviour for this state. A null
 * option inherits the global configuration.
 */
public record GravityState(String id, double factor, int priority, GravityOptions options) {
    public GravityState {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Gravity state id must not be blank");
        }
        if (!Double.isFinite(factor) || factor < 0.0) {
            throw new IllegalArgumentException("Gravity factor must be finite and >= 0: " + factor);
        }
        if (factor > GravityPhysics.MAX_FACTOR) {
            throw new IllegalArgumentException("Gravity factor must be <= " + GravityPhysics.MAX_FACTOR);
        }
        options = options == null ? GravityOptions.INHERIT : options;
    }

    public GravityState(String id, double factor, int priority) {
        this(id, factor, priority, GravityOptions.INHERIT);
    }

    public static GravityState of(String id, double factor, int priority) {
        return new GravityState(id, factor, priority);
    }

    public static GravityState of(String id, double factor, int priority, GravityOptions options) {
        return new GravityState(id, factor, priority, options);
    }

    public static GravityState custom(double factor) {
        return new GravityState("custom", factor, 0);
    }

    /** Creates a state from an acceleration expressed in metres per second squared. */
    public static GravityState fromMetersPerSecondSquared(String id, double acceleration,
                                                          int priority) {
        return new GravityState(id, GravityPhysics.factorForMetersPerSecondSquared(acceleration),
                priority);
    }

    public static GravityState fromMetersPerSecondSquared(String id, double acceleration,
                                                          int priority, GravityOptions options) {
        return new GravityState(id, GravityPhysics.factorForMetersPerSecondSquared(acceleration),
                priority, options);
    }

    public GravityState withPriority(int newPriority) {
        return new GravityState(id, factor, newPriority, options);
    }

    public GravityState withOptions(GravityOptions newOptions) {
        return new GravityState(id, factor, priority, newOptions);
    }

    public double acceleration() {
        return GravityPhysics.accelerationForFactor(factor);
    }

    /** The downward acceleration in metres per second squared. */
    public double metersPerSecondSquared() {
        return GravityPhysics.metersPerSecondSquaredForFactor(factor);
    }

    public GravityVector vector() {
        return GravityVector.downward(acceleration());
    }

    public boolean isVanilla() {
        return GravityPresets.VANILLA_ID.equals(id);
    }
}
