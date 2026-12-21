package github.yifei.gravityphysicslib.api;

import dev.architectury.event.Event;
import dev.architectury.event.EventFactory;
import dev.architectury.event.EventResult;
import net.minecraft.world.entity.Entity;

/**
 * Fired before an entity-level state is installed or cleared. Returning
 * {@link EventResult#interruptFalse()} cancels the change.
 */
@FunctionalInterface
public interface GravityChangeEvent {
    Event<GravityChangeEvent> EVENT = EventFactory.createEventResult(GravityChangeEvent.class);

    EventResult stateChange(Entity entity, GravityState oldState, GravityState newState, boolean clearing);
}
