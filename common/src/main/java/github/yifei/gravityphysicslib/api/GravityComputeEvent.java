package github.yifei.gravityphysicslib.api;

import dev.architectury.event.Event;
import dev.architectury.event.EventFactory;
import net.minecraft.world.entity.Entity;

/**
 * Fired after the normal resolution of an entity's effective state. Each
 * listener may return a replacement state; returning null keeps the current
 * one. Results are cached per entity for the configured cache TTL, so keep
 * listeners cheap and call {@link GravityService#invalidateAllEffectiveStates()}
 * after changing external inputs they depend on.
 */
@FunctionalInterface
public interface GravityComputeEvent {
    Event<GravityComputeEvent> EVENT = EventFactory.of(listeners -> (entity, state) -> {
        GravityState current = state;
        for (GravityComputeEvent listener : listeners) {
            GravityState next = listener.compute(entity, current);
            if (next != null) {
                current = next;
            }
        }
        return current;
    });

    GravityState compute(Entity entity, GravityState current);
}
