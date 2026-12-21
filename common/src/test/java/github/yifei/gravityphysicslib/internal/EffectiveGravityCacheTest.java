package github.yifei.gravityphysicslib.internal;

import github.yifei.gravityphysicslib.api.GravityPresets;
import github.yifei.gravityphysicslib.api.GravityState;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffectiveGravityCacheTest {
    private static final UUID ENTITY_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void returnsStateUntilExpiryTick() {
        EffectiveGravityCache cache = new EffectiveGravityCache();
        Object owner = new Object();
        GravityState state = GravityPresets.MOON;

        cache.put(ENTITY_ID, owner, "minecraft:overworld", state, 100L);

        assertSame(state, cache.get(ENTITY_ID, owner, "minecraft:overworld", 99L));
        assertNull(cache.get(ENTITY_ID, owner, "minecraft:overworld", 100L));
        assertEquals(0, cache.size());
    }

    @Test
    void permanentEntryIsReturnedAtAnyTick() {
        EffectiveGravityCache cache = new EffectiveGravityCache();
        Object owner = new Object();

        cache.put(ENTITY_ID, owner, "minecraft:overworld", GravityPresets.EARTH, 0L);

        assertSame(GravityPresets.EARTH, cache.get(ENTITY_ID, owner, "minecraft:overworld", 1_000_000L));
    }

    @Test
    void differentOwnerOrDimensionIsAMissAndRemovesTheEntry() {
        EffectiveGravityCache cache = new EffectiveGravityCache();
        Object owner = new Object();
        Object replacement = new Object();
        cache.put(ENTITY_ID, owner, "minecraft:overworld", GravityPresets.MARS, 0L);

        assertNull(cache.get(ENTITY_ID, replacement, "minecraft:overworld", 1L));
        assertEquals(0, cache.size());

        cache.put(ENTITY_ID, owner, "minecraft:overworld", GravityPresets.MARS, 0L);
        assertNull(cache.get(ENTITY_ID, owner, "minecraft:the_nether", 1L));
        assertEquals(0, cache.size());
    }

    @Test
    void invalidateAndClearRemoveEntries() {
        EffectiveGravityCache cache = new EffectiveGravityCache();
        Object owner = new Object();
        cache.put(ENTITY_ID, owner, "minecraft:overworld", GravityPresets.EARTH, 0L);

        cache.invalidate(ENTITY_ID);
        assertNull(cache.get(ENTITY_ID, owner, "minecraft:overworld", 1L));

        cache.put(ENTITY_ID, owner, "minecraft:overworld", GravityPresets.EARTH, 0L);
        cache.clear();
        assertEquals(0, cache.size());
    }

    @Test
    void retainAllDropsUnloadedEntities() {
        EffectiveGravityCache cache = new EffectiveGravityCache();
        UUID kept = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID dropped = UUID.fromString("00000000-0000-0000-0000-000000000003");
        Object owner = new Object();
        cache.put(ENTITY_ID, owner, "minecraft:overworld", GravityPresets.EARTH, 0L);
        cache.put(kept, owner, "minecraft:overworld", GravityPresets.EARTH, 0L);
        cache.put(dropped, owner, "minecraft:overworld", GravityPresets.EARTH, 0L);

        cache.retainAll(Set.of(ENTITY_ID, kept));

        assertEquals(2, cache.size());
        assertSame(GravityPresets.EARTH, cache.get(kept, owner, "minecraft:overworld", 1L));
        assertNull(cache.get(dropped, owner, "minecraft:overworld", 1L));
    }

    @Test
    void reportsEmptyStateAndRecoversAfterClear() {
        EffectiveGravityCache cache = new EffectiveGravityCache();
        Object owner = new Object();
        assertTrue(cache.isEmpty());

        cache.put(ENTITY_ID, owner, "minecraft:overworld", GravityPresets.EARTH, 0L);
        assertFalse(cache.isEmpty());

        cache.retainAll(Set.of());
        assertTrue(cache.isEmpty());
        assertEquals(0, cache.size());
    }
}
