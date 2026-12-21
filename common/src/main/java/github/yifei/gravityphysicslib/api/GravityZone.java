package github.yifei.gravityphysicslib.api;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/**
 * A spherical gravity field in one dimension. The zone's state priority decides
 * which zone wins when several overlap (higher priority wins, then the first
 * placed zone on a tie). The zone itself is persisted with the save.
 */
public record GravityZone(String id, double x, double y, double z, double radius,
                          GravityState state) {
    public GravityZone {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(state, "state");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Gravity zone id must not be blank");
        }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Gravity zone position must be finite");
        }
        if (!Double.isFinite(radius) || radius <= 0.0) {
            throw new IllegalArgumentException("Gravity zone radius must be finite and > 0");
        }
    }

    /** Whether a point lies inside this zone (boundary included). */
    public boolean contains(double px, double py, double pz) {
        double dx = px - x;
        double dy = py - y;
        double dz = pz - z;
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    public boolean contains(Entity entity) {
        Vec3 position = entity.position();
        return contains(position.x, position.y, position.z);
    }

    public GravityZone withState(GravityState newState) {
        return new GravityZone(id, x, y, z, radius, newState);
    }
}
