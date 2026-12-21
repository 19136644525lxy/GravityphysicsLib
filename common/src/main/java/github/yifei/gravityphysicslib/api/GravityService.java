package github.yifei.gravityphysicslib.api;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * Loader-independent entry point for other mods.
 */
public interface GravityService {
    boolean isActive(Level level);

    GravityState getEffectiveState(Entity entity);

    GravityVector getEffectiveGravity(Entity entity);

    /** The effective downward acceleration in blocks/tick^2. */
    double getEffectiveAcceleration(Entity entity);

    /** The effective downward acceleration in metres/second^2. */
    double getEffectiveAccelerationMetersPerSecondSquared(Entity entity);

    void setEntityState(Entity entity, GravityState state, int priority);

    /**
     * @param durationTicks positive duration in ticks, or a non-positive
     *                      value for a permanent state
     */
    void setEntityState(Entity entity, GravityState state, int priority, int durationTicks);

    /** Installs an entity state whose acceleration is given in metres/second^2. */
    void setEntityStateFromMetersPerSecondSquared(Entity entity, String id, double acceleration,
                                                  int priority);

    void setEntityStateFromMetersPerSecondSquared(Entity entity, String id, double acceleration,
                                                  int priority, int durationTicks);

    void clearEntityState(Entity entity, int priority);

    void clearEntityStates(Entity entity);

    /** The effective terminal velocity (blocks/tick); 0 disables the cap. */
    double getEffectiveTerminalVelocity(Entity entity);

    boolean activate(Level level);

    void registerProvider(GravityProvider provider);

    void unregisterProvider(GravityProvider provider);

    /**
     * The persisted fallback used when no entity state, provider or dimension
     * default applies. Without a persisted default the mod falls back to the
     * configured default factor.
     */
    Optional<GravityState> getGlobalDefault(Level context);

    void setGlobalDefault(Level context, GravityState state);

    void clearGlobalDefault(Level context);

    /**
     * The persisted fallback for the dimension of {@code level}. The state's
     * priority is ignored: defaults always sit below entity states and
     * providers in the resolution chain.
     */
    Optional<GravityState> getDimensionDefault(Level level);

    void setDimensionDefault(Level level, GravityState state);

    void clearDimensionDefault(Level level);

    /** Zones persisted in the dimension of {@code level}. */
    List<GravityZone> getZones(Level level);

    void setZone(Level level, GravityZone zone);

    boolean removeZone(Level level, String zoneId);

    void clearZones(Level level);

    /**
     * Drops the cached effective state of one entity. Call this when a
     * provider or compute listener depends on external state that changed
     * since the last query.
     */
    void invalidateEffectiveState(Entity entity);

    /**
     * Drops all cached effective states. Call this after adding or removing a
     * compute listener or otherwise changing resolution inputs for everyone.
     */
    void invalidateAllEffectiveStates();
}
