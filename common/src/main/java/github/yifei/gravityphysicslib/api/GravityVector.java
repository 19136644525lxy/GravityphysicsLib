package github.yifei.gravityphysicslib.api;

/**
 * Gravity acceleration vector in blocks/tick^2. The y axis points up, so
 * downward gravity has a negative y component.
 */
public record GravityVector(double x, double y, double z) {
    public static final GravityVector ZERO = new GravityVector(0.0, 0.0, 0.0);

    public static GravityVector downward(double acceleration) {
        return acceleration <= 0.0 ? ZERO : new GravityVector(0.0, -acceleration, 0.0);
    }

    public double magnitude() {
        return Math.sqrt(x * x + y * y + z * z);
    }
}
