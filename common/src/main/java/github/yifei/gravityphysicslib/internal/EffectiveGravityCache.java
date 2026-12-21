package github.yifei.gravityphysicslib.internal;

import github.yifei.gravityphysicslib.api.GravityState;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Per-entity cache of resolved effective gravity states. Server-thread only;
 * entries are validated against the owner instance and dimension and expire
 * at the configured TTL or the winning state's duration, whichever comes
 * first.
 */
final class EffectiveGravityCache {
    private record Entry(Object owner, String dimension, GravityState state, long expiresAtTicks) {
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    GravityState get(UUID id, Object owner, String dimension, long nowTicks) {
        Entry entry = entries.get(id);
        if (entry == null) {
            return null;
        }
        if (entry.owner() != owner || !Objects.equals(entry.dimension(), dimension)) {
            entries.remove(id);
            return null;
        }
        if (entry.expiresAtTicks() > 0L && nowTicks >= entry.expiresAtTicks()) {
            entries.remove(id);
            return null;
        }
        return entry.state();
    }

    void put(UUID id, Object owner, String dimension, GravityState state, long expiresAtTicks) {
        entries.put(id, new Entry(owner, dimension, state, Math.max(0L, expiresAtTicks)));
    }

    void invalidate(UUID id) {
        entries.remove(id);
    }

    void clear() {
        entries.clear();
    }

    void retainAll(Set<UUID> entityIds) {
        entries.keySet().retainAll(entityIds);
    }

    int size() {
        return entries.size();
    }

    boolean isEmpty() {
        return entries.isEmpty();
    }
}
