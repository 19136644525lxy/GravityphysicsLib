package github.yifei.gravityphysicslib.api;

import net.minecraft.world.entity.Entity;

import java.util.Optional;

/**
 * A dynamic gravity source. Providers are queried in descending
 * {@link #priority()} order and only when the current save has activated
 * realistic gravity.
 *
 * <p>{@link #priority()} is the layer priority of the returned state: the
 * state's own priority is replaced by it. Higher layers override lower ones;
 * when two providers have the same priority, the one registered first wins.</p>
 */
public interface GravityProvider {
    int priority();

    Optional<GravityState> resolve(Entity entity);
}
