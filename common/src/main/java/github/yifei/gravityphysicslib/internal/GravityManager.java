package github.yifei.gravityphysicslib.internal;

import dev.architectury.event.EventResult;
import dev.architectury.networking.NetworkManager;
import github.yifei.gravityphysicslib.GravityPhysicsLib;
import github.yifei.gravityphysicslib.api.GravityChangeEvent;
import github.yifei.gravityphysicslib.api.GravityComputeEvent;
import github.yifei.gravityphysicslib.api.GravityOptions;
import github.yifei.gravityphysicslib.api.GravityPhysics;
import github.yifei.gravityphysicslib.api.GravityPresets;
import github.yifei.gravityphysicslib.api.GravityProvider;
import github.yifei.gravityphysicslib.api.GravityService;
import github.yifei.gravityphysicslib.api.GravityState;
import github.yifei.gravityphysicslib.api.GravityVector;
import github.yifei.gravityphysicslib.api.GravityZone;
import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.network.GravitySyncPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Server-authoritative implementation of the public gravity service.
 */
public final class GravityManager implements GravityService {
    public static final GravityManager INSTANCE = new GravityManager();

    private static final int SCAN_INTERVAL = 20;
    private static final int SYNC_INTERVAL = 10;
    private static final double SYNC_RADIUS_SQR = 512.0 * 512.0;
    private static final double ZERO_GRAVITY_MAX_SPEED = 0.8;
    private static final int STEERING_CACHE_TICKS = 4;
    private static final int STEERING_BLOCKED_CACHE_TICKS = 2;
    private static final double STEERING_CACHE_DOT = 0.95;
    // addTicketWithRadius uses level = FULL(33) - radius. Radius 2 therefore
    // gives level 31 (ENTITY_TICKING) at the player's chunk and a local 5x5
    // chunk bubble, instead of loading the full view distance while skipping.
    private static final int CHUNK_ANCHOR_RADIUS = 2;
    private static final Identifier GRAVITY_MODIFIER =
            Identifier.fromNamespaceAndPath(GravityPhysicsLib.MOD_ID, "gravity");
    private static final Identifier AIR_DRAG_MODIFIER =
            Identifier.fromNamespaceAndPath(GravityPhysicsLib.MOD_ID, "air_drag");
    private static final Identifier JUMP_MODIFIER =
            Identifier.fromNamespaceAndPath(GravityPhysicsLib.MOD_ID, "jump_strength");
    private static final int PRIORITY_CONFIG_DEFAULT = Integer.MIN_VALUE;
    private static final int PRIORITY_GLOBAL_DEFAULT = Integer.MIN_VALUE + 1;
    private static final int PRIORITY_DIMENSION_DEFAULT = Integer.MIN_VALUE + 2;

    private final List<GravityProvider> providers = new CopyOnWriteArrayList<>();
    private final EffectiveGravityCache gravityCache = new EffectiveGravityCache();
    private final Map<String, Map<Integer, GravityWorldData.StoredState>> transientStates = new HashMap<>();
    private final Map<UUID, ChunkSkipTracker> transit = new HashMap<>();
    private final Map<UUID, ChunkAnchor> chunkAnchors = new HashMap<>();
    private final Map<UUID, GravitySyncPayload> lastClientSync = new HashMap<>();
    private final Map<UUID, SteeringPlan> steeringPlans = new HashMap<>();
    private final Map<Level, String> dimensionKeys = new IdentityHashMap<>();
    private MinecraftServer cachedDataServer;
    private GravityWorldData cachedWorldData;
    private volatile Map<UUID, ClientGravity> clientGravity = Map.of();
    private volatile double clientTerminalVelocity;
    private volatile GravityState configFallback = fallbackState(GravityConfig.get());
    private int scanTimer;
    private int syncTimer;
    private boolean clientSyncDirty;

    private GravityManager() {
    }

    // ------------------------------------------------------------------
    // GravityService
    // ------------------------------------------------------------------

    @Override
    public boolean isActive(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return data(serverLevel.getServer()).isActive();
    }

    @Override
    public GravityState getEffectiveState(Entity entity) {
        Objects.requireNonNull(entity, "entity");
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return GravityPresets.VANILLA;
        }
        MinecraftServer server = serverLevel.getServer();
        GravityWorldData data = data(server);
        if (!data.isActive()) {
            return GravityPresets.VANILLA;
        }
        GravityConfig.Settings settings = GravityConfig.get();
        int cacheTtl = settings.cacheTtlTicks();
        long now = server.getTickCount();
        String dimension = dimensionKey(entity.level());
        boolean hasZones = data.getZones().containsKey(dimension);
        // Zones may change at any tick, so their entries live for a single
        // tick: repeated hooks for the same entity still share one resolution
        // while a zone change becomes visible on the following tick.
        int effectiveTtl = hasZones ? Math.min(cacheTtl, 1) : cacheTtl;
        EffectiveGravityCache cache = effectiveTtl > 0 ? gravityCache : null;
        if (cache != null) {
            GravityState cached = cache.get(entity.getUUID(), entity, dimension, now);
            if (cached != null) {
                return cached;
            }
        }
        ResolvedGravity resolved = resolveState(entity, server, data, dimension, settings);
        GravityState computed = GravityComputeEvent.EVENT.invoker().compute(entity, resolved.state());
        GravityState state = computed == null ? resolved.state() : computed;
        if (cache != null) {
            long ttlExpiry = now + effectiveTtl;
            long expiry = resolved.earliestExpiry() == 0L
                    ? ttlExpiry
                    : Math.min(resolved.earliestExpiry(), ttlExpiry);
            cache.put(entity.getUUID(), entity, dimension, state, expiry);
        }
        return state;
    }

    @Override
    public GravityVector getEffectiveGravity(Entity entity) {
        return getEffectiveState(entity).vector();
    }

    @Override
    public double getEffectiveAcceleration(Entity entity) {
        return getEffectiveState(entity).acceleration();
    }

    @Override
    public double getEffectiveAccelerationMetersPerSecondSquared(Entity entity) {
        return getEffectiveState(entity).metersPerSecondSquared();
    }

    @Override
    public void setEntityState(Entity entity, GravityState state, int priority) {
        setEntityState(entity, state, priority, 0);
    }

    @Override
    public void setEntityState(Entity entity, GravityState state, int priority, int durationTicks) {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(state, "state");
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        MinecraftServer server = serverLevel.getServer();
        GravityWorldData data = data(server);
        GravityState newState = state.withPriority(priority);
        GravityState oldState = getEffectiveState(entity);
        EventResult result = GravityChangeEvent.EVENT.invoker()
                .stateChange(entity, oldState, newState, false);
        if (result != null && result.isFalse()) {
            return;
        }
        long expiresAt = durationTicks > 0
                ? (long) server.getTickCount() + durationTicks
                : 0L;
        GravityWorldData.StoredState stored = new GravityWorldData.StoredState(
                newState.id(), newState.factor(), priority, expiresAt, newState.options());
        stateMap(server, data)
                .computeIfAbsent(entity.getUUID().toString(), ignored -> new HashMap<>())
                .put(priority, stored);
        markStatesDirty(server, data);
        gravityCache.invalidate(entity.getUUID());
        applyEntity(entity);
        syncAllPlayers(server, false);
    }

    @Override
    public void setEntityStateFromMetersPerSecondSquared(Entity entity, String id,
                                                         double acceleration, int priority) {
        setEntityStateFromMetersPerSecondSquared(entity, id, acceleration, priority, 0);
    }

    @Override
    public void setEntityStateFromMetersPerSecondSquared(Entity entity, String id,
                                                         double acceleration, int priority,
                                                         int durationTicks) {
        setEntityState(entity,
                GravityState.fromMetersPerSecondSquared(id, acceleration, priority),
                priority, durationTicks);
    }

    @Override
    public void clearEntityState(Entity entity, int priority) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        MinecraftServer server = serverLevel.getServer();
        GravityWorldData data = data(server);
        Map<Integer, GravityWorldData.StoredState> states =
                stateMap(server, data).get(entity.getUUID().toString());
        if (states == null || !states.containsKey(priority)) {
            return;
        }
        GravityState oldState = getEffectiveState(entity);
        EventResult result = GravityChangeEvent.EVENT.invoker()
                .stateChange(entity, oldState, null, true);
        if (result != null && result.isFalse()) {
            return;
        }
        states.remove(priority);
        if (states.isEmpty()) {
            stateMap(server, data).remove(entity.getUUID().toString());
        }
        markStatesDirty(server, data);
        gravityCache.invalidate(entity.getUUID());
        applyEntity(entity);
        syncAllPlayers(server, false);
    }

    @Override
    public void clearEntityStates(Entity entity) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        MinecraftServer server = serverLevel.getServer();
        GravityWorldData data = data(server);
        Map<Integer, GravityWorldData.StoredState> states =
                stateMap(server, data).get(entity.getUUID().toString());
        if (states == null || states.isEmpty()) {
            return;
        }
        GravityState oldState = getEffectiveState(entity);
        EventResult result = GravityChangeEvent.EVENT.invoker()
                .stateChange(entity, oldState, null, true);
        if (result != null && result.isFalse()) {
            return;
        }
        stateMap(server, data).remove(entity.getUUID().toString());
        markStatesDirty(server, data);
        gravityCache.invalidate(entity.getUUID());
        applyEntity(entity);
        syncAllPlayers(server, false);
    }

    @Override
    public double getEffectiveTerminalVelocity(Entity entity) {
        Objects.requireNonNull(entity, "entity");
        if (entity.level().isClientSide()) {
            ClientGravity state = clientGravity.get(entity.getUUID());
            if (state != null && state.terminalVelocity() != null) {
                return state.terminalVelocity();
            }
            return clientTerminalVelocity;
        }
        if (!(entity.level() instanceof ServerLevel serverLevel)
                || !data(serverLevel.getServer()).isActive()) {
            return 0.0;
        }
        return resolveTerminalVelocity(getEffectiveState(entity), GravityConfig.get());
    }

    @Override
    public boolean activate(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        MinecraftServer server = serverLevel.getServer();
        GravityWorldData data = data(server);
        if (data.isActive()) {
            return false;
        }
        data.setActive(true);
        data.setDirty();
        gravityCache.clear();
        applyAllEntities(server);
        syncAllPlayers(server, true);
        return true;
    }

    @Override
    public Optional<GravityState> getGlobalDefault(Level context) {
        if (!(context instanceof ServerLevel level)) {
            return Optional.empty();
        }
        GravityWorldData.StoredDefault stored = data(level.getServer()).getGlobalDefault();
        return stored == null
                ? Optional.empty()
                : Optional.of(stored.toState(PRIORITY_GLOBAL_DEFAULT));
    }

    @Override
    public void setGlobalDefault(Level context, GravityState state) {
        Objects.requireNonNull(state, "state");
        if (!(context instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        data(server).setGlobalDefault(new GravityWorldData.StoredDefault(
                state.id(), state.factor(), state.options()));
        refreshDefaults(server);
    }

    @Override
    public void clearGlobalDefault(Level context) {
        if (!(context instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        data(server).setGlobalDefault(null);
        refreshDefaults(server);
    }

    @Override
    public Optional<GravityState> getDimensionDefault(Level level) {
        if (!(level instanceof ServerLevel)) {
            return Optional.empty();
        }
        GravityWorldData.StoredDefault stored =
                data(level.getServer()).getDimensionDefaults().get(dimensionKey(level));
        return stored == null
                ? Optional.empty()
                : Optional.of(stored.toState(PRIORITY_DIMENSION_DEFAULT));
    }

    @Override
    public void setDimensionDefault(Level level, GravityState state) {
        Objects.requireNonNull(state, "state");
        if (!(level instanceof ServerLevel)) {
            return;
        }
        MinecraftServer server = level.getServer();
        data(server).setDimensionDefault(dimensionKey(level),
                new GravityWorldData.StoredDefault(state.id(), state.factor(), state.options()));
        refreshDefaults(server);
    }

    @Override
    public void clearDimensionDefault(Level level) {
        if (!(level instanceof ServerLevel)) {
            return;
        }
        MinecraftServer server = level.getServer();
        data(server).setDimensionDefault(dimensionKey(level), null);
        refreshDefaults(server);
    }

    @Override
    public List<GravityZone> getZones(Level level) {
        if (!(level instanceof ServerLevel)) {
            return List.of();
        }
        Map<String, GravityWorldData.StoredZone> stored =
                data(level.getServer()).getZones().get(dimensionKey(level));
        if (stored == null || stored.isEmpty()) {
            return List.of();
        }
        List<GravityZone> zones = new ArrayList<>(stored.size());
        for (GravityWorldData.StoredZone zone : stored.values()) {
            zones.add(zone.toZone());
        }
        return List.copyOf(zones);
    }

    @Override
    public void setZone(Level level, GravityZone zone) {
        Objects.requireNonNull(zone, "zone");
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        data(serverLevel.getServer()).setZone(dimensionKey(level),
                GravityWorldData.StoredZone.from(zone));
        refreshDefaults(serverLevel.getServer());
    }

    @Override
    public boolean removeZone(Level level, String zoneId) {
        if (!(level instanceof ServerLevel serverLevel) || zoneId == null) {
            return false;
        }
        boolean removed = data(serverLevel.getServer())
                .removeZone(dimensionKey(level), zoneId);
        if (removed) {
            refreshDefaults(serverLevel.getServer());
        }
        return removed;
    }

    @Override
    public void clearZones(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        data(serverLevel.getServer()).clearZones(dimensionKey(level));
        refreshDefaults(serverLevel.getServer());
    }

    private void refreshDefaults(MinecraftServer server) {
        gravityCache.clear();
        applyAllEntities(server);
        syncAllPlayers(server, true);
    }

    @Override
    public void registerProvider(GravityProvider provider) {
        Objects.requireNonNull(provider, "provider");
        if (!providers.contains(provider)) {
            providers.add(provider);
            gravityCache.clear();
        }
    }

    @Override
    public void unregisterProvider(GravityProvider provider) {
        if (providers.remove(provider)) {
            gravityCache.clear();
        }
    }

    // ------------------------------------------------------------------
    // Lifecycle hooks
    // ------------------------------------------------------------------

    public void onServerStarted(MinecraftServer server) {
        GravityConfig.Settings settings = GravityConfig.get();
        GravityWorldData data = data(server);
        if (!settings.persistentEntityStates() && !data.getEntityStates().isEmpty()) {
            data.getEntityStates().clear();
            data.setDirty();
        }
        if (!data.isActive()
                && settings.autoActivateForDependents()
                && GravityPhysicsLib.hasRequiredDependency()) {
            data.setActive(true);
            data.setDirty();
            GravityPhysicsLib.LOGGER.info("Activated realistic gravity for a save with a dependent mod");
        }
        scanTimer = 0;
        syncTimer = 0;
        clientSyncDirty = false;
        configFallback = fallbackState(settings);
        transientStates.clear();
        transit.clear();
        chunkAnchors.clear();
        lastClientSync.clear();
        clientGravity = Map.of();
        clientTerminalVelocity = 0.0;
        gravityCache.clear();
        steeringPlans.clear();
        dimensionKeys.clear();
        applyAllEntities(server);
        syncAllPlayers(server, true);
    }

    public void reloadConfig(MinecraftServer server) {
        GravityConfig.Settings settings = GravityConfig.reload();
        configFallback = fallbackState(settings);
        gravityCache.clear();
        GravityWorldData data = data(server);
        if (!settings.persistentEntityStates()) {
            if (!data.getEntityStates().isEmpty()) {
                data.getEntityStates().clear();
                data.setDirty();
            }
        } else if (!transientStates.isEmpty()) {
            transientStates.forEach((uuid, states) ->
                    data.getEntityStates()
                            .computeIfAbsent(uuid, ignored -> new HashMap<>())
                            .putAll(states));
            transientStates.clear();
            data.setDirty();
        }
        applyAllEntities(server);
        syncAllPlayers(server, true);
    }

    public void onServerTick(MinecraftServer server) {
        GravityConfig.Settings settings = GravityConfig.get();
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer player : level.players()) {
                tickTransit(player, settings);
            }
        }
        if (++scanTimer >= SCAN_INTERVAL) {
            scanTimer = 0;
            if (data(server).isActive()) {
                boolean trackPresent = !gravityCache.isEmpty()
                        || !transit.isEmpty() || !steeringPlans.isEmpty();
                Set<UUID> present = trackPresent ? new HashSet<>() : null;
                for (ServerLevel level : server.getAllLevels()) {
                    for (Entity entity : level.getAllEntities()) {
                        if (present != null) {
                            present.add(entity.getUUID());
                        }
                        if (entity instanceof LivingEntity living) {
                            applyAttributes(living);
                        }
                    }
                }
                if (present != null) {
                    gravityCache.retainAll(present);
                    steeringPlans.keySet().removeIf(uuid -> !present.contains(uuid));
                    transit.keySet().removeIf(uuid -> {
                        if (!present.contains(uuid)) {
                            releaseChunkAnchor(uuid);
                            return true;
                        }
                        return false;
                    });
                }
            }
        }
        if (clientSyncDirty) {
            clientSyncDirty = false;
            syncAllPlayers(server, false);
        }
        if (++syncTimer >= SYNC_INTERVAL) {
            syncTimer = 0;
            if (data(server).isActive()) {
                syncAllPlayers(server, false);
            }
        }
    }

    /**
     * Applies gravity attributes as soon as a newly added entity or joining
     * player is known to the server, without waiting for the periodic scan.
     */
    public void onEntityAdded(Entity entity) {
        gravityCache.invalidate(entity.getUUID());
        applyEntity(entity);
        if (!(entity instanceof LivingEntity)
                && entity.level() instanceof ServerLevel level
                && isActive(level)) {
            clientSyncDirty = true;
        }
    }

    private void applyAllEntities(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof LivingEntity living) {
                    applyAttributes(living);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Physics hooks (called by mixins)
    // ------------------------------------------------------------------

    /** Returns a replacement gravity for non-living entities, or null for vanilla/attribute handling. */
    public Double customGravity(Entity entity) {
        if (entity instanceof LivingEntity) {
            return null;
        }
        if (entity.level().isClientSide()) {
            if (entity.isNoGravity()) {
                return null;
            }
            ClientGravity state = clientGravity.get(entity.getUUID());
            return state != null && state.customGravity() ? state.gravity() : null;
        }
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        GravityWorldData data = data(serverLevel.getServer());
        if (!data.isActive() || entity.isNoGravity()) {
            return null;
        }
        return getEffectiveState(entity).acceleration();
    }

    /**
     * Called at the head of {@code Entity.tick} on both sides. In zero gravity
     * a grounded entity would otherwise stay glued to the floor because zero
     * gravity only removes the downward acceleration; it never creates upward
     * velocity. Give such entities a small upward kick so they leave the ground
     * and then drift freely under zero gravity and zero air drag.
     */
    public void applyZeroGravityLift(Entity entity) {
        if (!entity.onGround()) {
            return;
        }
        double lift = GravityConfig.get().zeroGravityLift();
        if (lift <= 0.0) {
            return;
        }
        boolean sleeping = entity instanceof LivingEntity living && living.isSleeping();
        boolean flying = entity instanceof Player player && player.getAbilities().flying;
        boolean noGravity = entity.isNoGravity();
        boolean passenger = entity.isPassenger();
        boolean spectator = entity.isSpectator();
        boolean zeroGravity = !noGravity && !passenger && !spectator && !sleeping && !flying
                && isZeroGravity(entity);
        if (!ZeroGravityLift.shouldLift(
                entity.onGround(),
                noGravity,
                passenger,
                spectator,
                sleeping,
                flying,
                zeroGravity,
                lift)) {
            return;
        }
        Vec3 movement = entity.getDeltaMovement();
        double y = ZeroGravityLift.liftVelocity(movement.y, lift);
        if (y != movement.y) {
            entity.setDeltaMovement(movement.x, y, movement.z);
        }
    }

    public boolean isZeroGravity(Entity entity) {
        if (entity.isNoGravity()) {
            return false;
        }
        if (entity.level().isClientSide()) {
            ClientGravity synced = clientGravity.get(entity.getUUID());
            if (synced != null) {
                return synced.zeroGravity();
            }
            if (entity instanceof LivingEntity living) {
                AttributeInstance gravity = living.getAttribute(Attributes.GRAVITY);
                if (gravity == null) {
                    return false;
                }
                AttributeModifier modifier = gravity.getModifier(GRAVITY_MODIFIER);
                return modifier != null && modifier.amount() <= -1.0 + 1.0E-6
                        && gravity.getValue() <= 1.0E-9;
            }
            return false;
        }
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        // Inactive saves resolve to VANILLA (factor > 0), so no separate
        // active check is needed here.
        return getEffectiveState(entity).factor() == 0.0;
    }

    public boolean useNoAirDrag(Entity entity) {
        if (entity.level().isClientSide()) {
            ClientGravity state = clientGravity.get(entity.getUUID());
            return state != null && state.noAirDrag();
        }
        if (!(entity.level() instanceof ServerLevel) || !isActive(entity.level())) {
            return false;
        }
        return resolveDragMode(getEffectiveState(entity), GravityConfig.get())
                == GravityOptions.DragMode.OFF;
    }

    /**
     * Called at the head of {@code Entity.move}. Caps downward movement to the
     * effective terminal velocity while leaving upward and horizontal motion
     * untouched.
     */
    public Vec3 clampTerminalVelocity(Entity entity, Vec3 delta) {
        if (delta.y >= 0.0 || entity.isSpectator() || entity.isPassenger()
                || entity.isNoGravity() || entity.isInWater() || entity.isInLava()) {
            return delta;
        }
        if (entity instanceof Player player && player.getAbilities().flying) {
            return delta;
        }
        if (entity instanceof LivingEntity living && living.isFallFlying()) {
            return delta;
        }
        double terminal = getEffectiveTerminalVelocity(entity);
        if (terminal <= 0.0 || delta.y >= -terminal) {
            return delta;
        }
        Vec3 clamped = new Vec3(delta.x, -terminal, delta.z);
        entity.setDeltaMovement(clamped);
        return clamped;
    }

    /**
     * Replaces vanilla travel in zero gravity when the entity supplies movement
     * input. Forward/backward follows the 3D look direction, strafing follows
     * yaw, and jump/shift move along the vertical axis. Without input this
     * returns false so vanilla zero-gravity drift (and elytra/fluid flight)
     * keeps working unchanged.
     */
    public boolean applyZeroGravityFlight(LivingEntity entity, Vec3 input) {
        if (entity.isPassenger() || entity.isSpectator() || entity.isSleeping()
                || entity.isFallFlying() || entity.isInWater() || entity.isInLava()) {
            return false;
        }
        if (entity instanceof Player player && player.getAbilities().flying) {
            return false;
        }
        GravityConfig.Settings settings = GravityConfig.get();
        double thrust = settings.zeroGravityThrust();
        if (!(thrust > 0.0) || !Double.isFinite(thrust)) {
            return false;
        }
        Mob mob = entity instanceof Mob m ? m : null;
        LivingEntity target = mob != null && !mob.isNoAi() ? mob.getTarget() : null;
        boolean jump = entity.isJumping();
        boolean shift = entity.isShiftKeyDown();
        boolean hasInput = input.x != 0.0 || input.z != 0.0 || jump || shift;
        boolean hasTarget = isValidPursuitTarget(mob, target);
        if (!hasInput && !hasTarget) {
            return false;
        }
        if (!isZeroGravity(entity)) {
            return false;
        }
        ZeroGravityMobSteering.Mobility mobility = mob == null ? null : classifyMob(mob);
        Vec3 current = entity.getDeltaMovement();
        if (mob != null && hasTarget) {
            double fromX = mob.getX();
            double fromY = mob.getY() + mob.getBbHeight() * 0.5;
            double fromZ = mob.getZ();
            double dx = target.getX() - fromX;
            double dy = target.getY() + target.getBbHeight() * 0.5 - fromY;
            double dz = target.getZ() - fromZ;
            double stopDistance = ZeroGravityMobSteering.PURSUIT_STOP_DISTANCE;
            if (dx * dx + dy * dy + dz * dz > stopDistance * stopDistance) {
                ZeroGravityMobSteering.Direction pursuitDirection =
                        safeSteeringDirection(mob, fromX, fromY, fromZ, dx, dy, dz);
                if (pursuitDirection != null) {
                    double maxSpeed = ZeroGravityMobSteering.maxSpeed(mobility);
                    double maxAcceleration = thrust
                            * ZeroGravityMobSteering.thrustScale(mobility);
                    double vx = pursuitDirection.x() * maxSpeed - current.x;
                    double vy = pursuitDirection.y() * maxSpeed - current.y;
                    double vz = pursuitDirection.z() * maxSpeed - current.z;
                    double correctionLengthSqr = vx * vx + vy * vy + vz * vz;
                    if (correctionLengthSqr > maxAcceleration * maxAcceleration) {
                        double scale = maxAcceleration / Math.sqrt(correctionLengthSqr);
                        vx *= scale;
                        vy *= scale;
                        vz *= scale;
                    }
                    double mx = current.x + vx;
                    double my = current.y + vy;
                    double mz = current.z + vz;
                    double movementLengthSqr = mx * mx + my * my + mz * mz;
                    if (movementLengthSqr > maxSpeed * maxSpeed) {
                        double scale = maxSpeed / Math.sqrt(movementLengthSqr);
                        mx *= scale;
                        my *= scale;
                        mz *= scale;
                    }
                    moveZeroGravity(mob, mx, my, mz);
                    return true;
                }
            }
        }
        if (!hasInput) {
            return false;
        }
        Vec3 look = entity.getLookAngle();
        double yaw = Math.toRadians(entity.getYRot());
        double forward = input.z * thrust;
        double strafe = input.x * thrust;
        double vertical = ((jump ? 1.0 : 0.0) - (shift ? 1.0 : 0.0)) * thrust;
        double ax = look.x * forward + Math.cos(yaw) * strafe;
        double ay = look.y * forward + vertical;
        double az = look.z * forward + Math.sin(yaw) * strafe;
        if (mob != null) {
            double scale = ZeroGravityMobSteering.thrustScale(mobility);
            ax *= scale;
            ay *= scale;
            az *= scale;
        }
        double mx = current.x + ax;
        double my = current.y + ay;
        double mz = current.z + az;
        double maxSpeed = mob != null
                ? ZeroGravityMobSteering.maxSpeed(mobility) : ZERO_GRAVITY_MAX_SPEED;
        double movementLengthSqr = mx * mx + my * my + mz * mz;
        if (movementLengthSqr > maxSpeed * maxSpeed) {
            double scale = maxSpeed / Math.sqrt(movementLengthSqr);
            mx *= scale;
            my *= scale;
            mz *= scale;
        }
        moveZeroGravity(entity, mx, my, mz);
        return true;
    }

    /** Server-side idle drift for mobs whose own AI supplies no movement input. */
    public void applyZeroGravityMobDrift(LivingEntity entity) {
        if (!(entity instanceof Mob mob)) {
            return;
        }
        GravityConfig.Settings settings = GravityConfig.get();
        if (!settings.zeroGravityMobWander() || mob.level().isClientSide() || !mob.isAlive()
                || mob.isNoAi() || mob.isNoGravity() || mob.isPassenger() || mob.isSpectator()
                || mob.isFallFlying() || mob.isInWater() || mob.isInLava()) {
            return;
        }
        if (mob.xxa != 0.0F || mob.zza != 0.0F || mob.isJumping() || mob.isShiftKeyDown()) {
            return;
        }
        double thrust = settings.zeroGravityThrust();
        if (!(thrust > 0.0) || !Double.isFinite(thrust)) {
            return;
        }
        UUID uuid = mob.getUUID();
        long mostSignificantBits = uuid.getMostSignificantBits();
        long leastSignificantBits = uuid.getLeastSignificantBits();
        int tickCount = mob.tickCount;
        if (!ZeroGravityMobWander.isImpulseTick(
                mostSignificantBits, leastSignificantBits, tickCount)) {
            return;
        }
        if (!isZeroGravity(mob)) {
            return;
        }
        ZeroGravityMobWander.Impulse impulse = ZeroGravityMobWander.impulse(
                mostSignificantBits, leastSignificantBits, tickCount, thrust);
        if (impulse == null) {
            return;
        }
        ZeroGravityMobSteering.Mobility mobility = classifyMob(mob);
        double maxSpeed = ZeroGravityMobSteering.maxSpeed(mobility);
        Vec3 current = mob.getDeltaMovement();
        if (current.lengthSqr() >= maxSpeed * maxSpeed) {
            return;
        }
        ZeroGravityMobSteering.Direction safeDirection = safeSteeringDirection(
                mob,
                mob.getX(),
                mob.getY() + mob.getBbHeight() * 0.5,
                mob.getZ(),
                impulse.x(), impulse.y(), impulse.z());
        if (safeDirection == null) {
            return;
        }
        double magnitude = Math.sqrt(impulse.x() * impulse.x()
                + impulse.y() * impulse.y() + impulse.z() * impulse.z())
                * ZeroGravityMobSteering.thrustScale(mobility);
        double mx = current.x + safeDirection.x() * magnitude;
        double my = current.y + safeDirection.y() * magnitude;
        double mz = current.z + safeDirection.z() * magnitude;
        double movementLengthSqr = mx * mx + my * my + mz * mz;
        if (movementLengthSqr > maxSpeed * maxSpeed) {
            double scale = maxSpeed / Math.sqrt(movementLengthSqr);
            mx *= scale;
            my *= scale;
            mz *= scale;
        }
        moveZeroGravity(mob, mx, my, mz);
    }

    private static boolean isValidPursuitTarget(Mob mob, LivingEntity target) {
        return mob != null && target != null && target != mob && target.isAlive()
                && !target.isSpectator() && target.level() == mob.level()
                && mob.distanceToSqr(target) <= ZeroGravityMobSteering.PURSUIT_RANGE_SQR;
    }

    private static ZeroGravityMobSteering.Mobility classifyMob(Mob mob) {
        PathNavigation navigation = mob.getNavigation();
        if (navigation == null) {
            return ZeroGravityMobSteering.Mobility.GROUND;
        }
        return ZeroGravityMobSteering.classify(
                navigation instanceof FlyingPathNavigation,
                navigation instanceof WaterBoundPathNavigation);
    }

    private static void moveZeroGravity(Entity entity, double x, double y, double z) {
        entity.setDeltaMovement(x, y, z);
        entity.move(MoverType.SELF, new Vec3(x, y, z));
    }

    /**
     * Samples a short ray toward the desired direction and returns the first
     * obstacle-free candidate from the avoidance fan. A short-lived per-mob
     * cache avoids repeating the same block ray casts on every tick; the cache
     * is discarded when the desired direction turns substantially or expires.
     */
    private ZeroGravityMobSteering.Direction safeSteeringDirection(
            Mob mob, double fromX, double fromY, double fromZ,
            double dx, double dy, double dz) {
        ZeroGravityMobSteering.Frame frame = ZeroGravityMobSteering.frame(dx, dy, dz);
        if (frame == null) {
            return null;
        }
        boolean cacheable = !mob.level().isClientSide();
        int now = mob.tickCount;
        if (cacheable) {
            SteeringPlan cached = steeringPlans.get(mob.getUUID());
            if (cached != null && cached.owner() == mob && now < cached.expiresAtTick()
                    && frame.x() * cached.goalX() + frame.y() * cached.goalY()
                    + frame.z() * cached.goalZ() >= STEERING_CACHE_DOT) {
                return cached.direction();
            }
        }
        double probe = Math.max(1.25, mob.getBbHeight() * 0.5 + 0.5);
        Level level = mob.level();
        Vec3 from = new Vec3(fromX, fromY, fromZ);
        ZeroGravityMobSteering.Direction chosen = null;
        for (int index = 0; index < ZeroGravityMobSteering.AVOIDANCE_DIRECTION_COUNT; index++) {
            ZeroGravityMobSteering.Direction direction =
                    ZeroGravityMobSteering.avoidanceDirection(frame, index);
            if (direction == null) {
                continue;
            }
            Vec3 to = from.add(direction.x() * probe, direction.y() * probe, direction.z() * probe);
            BlockHitResult hit = level.clip(new ClipContext(
                    from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
            if (hit == null || hit.getType() == HitResult.Type.MISS) {
                chosen = direction;
                break;
            }
        }
        if (cacheable) {
            int ttl = chosen == null ? STEERING_BLOCKED_CACHE_TICKS : STEERING_CACHE_TICKS;
            steeringPlans.put(mob.getUUID(), new SteeringPlan(
                    mob, now + ttl, frame.x(), frame.y(), frame.z(), chosen));
        }
        return chosen;
    }

    /** Called by the S2C receiver after it is queued onto the client main thread. */
    public void applyClientSync(GravitySyncPayload payload) {
        clientTerminalVelocity = payload.defaultTerminalVelocity();
        Map<UUID, ClientGravity> next = new HashMap<>();
        for (GravitySyncPayload.Entry entry : payload.entries()) {
            next.put(entry.entityId(), new ClientGravity(
                    entry.customGravity(), entry.gravity(), entry.noAirDrag(),
                    entry.terminalVelocity(), entry.zeroGravity()));
        }
        clientGravity = Map.copyOf(next);
    }

    public void removePlayer(UUID playerId) {
        lastClientSync.remove(playerId);
        releaseChunkAnchor(playerId);
        transit.remove(playerId);
        gravityCache.invalidate(playerId);
    }

    public void onDimensionChanged(ServerPlayer player) {
        releaseChunkAnchor(player.getUUID());
        transit.remove(player.getUUID());
    }

    public void onServerStopping() {
        releaseAllChunkAnchors();
        steeringPlans.clear();
        dimensionKeys.clear();
        cachedWorldData = null;
        cachedDataServer = null;
        clearClientSync();
    }

    public void clearClientSync() {
        clientGravity = Map.of();
        clientTerminalVelocity = 0.0;
        lastClientSync.clear();
        gravityCache.clear();
    }

    /** Sends a full non-living gravity snapshot to one player when its contents changed. */
    public void syncPlayer(ServerPlayer player, boolean force) {
        if (!NetworkManager.canPlayerReceive(player, GravitySyncPayload.TYPE)) {
            return;
        }
        GravitySyncPayload payload = buildClientSnapshot(player);
        if (!force && payload.equals(lastClientSync.get(player.getUUID()))) {
            return;
        }
        lastClientSync.put(player.getUUID(), payload);
        NetworkManager.sendToPlayer(player, payload);
    }

    public void syncAllPlayers(MinecraftServer server, boolean force) {
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer player : level.players()) {
                syncPlayer(player, force);
            }
        }
    }

    private GravitySyncPayload buildClientSnapshot(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level) || !isActive(level)) {
            return GravitySyncPayload.EMPTY;
        }
        List<GravitySyncPayload.Entry> entries = new ArrayList<>();
        GravityConfig.Settings settings = GravityConfig.get();
        for (Entity entity : level.getAllEntities()) {
            if (entity == player || entity.distanceToSqr(player) > SYNC_RADIUS_SQR) {
                continue;
            }
            GravityState state = getEffectiveState(entity);
            boolean living = entity instanceof LivingEntity;
            Double customGravity = !living && !entity.isNoGravity()
                    ? state.acceleration() : null;
            boolean noAirDrag = !living
                    && resolveDragMode(state, settings) == GravityOptions.DragMode.OFF;
            Double terminalOverride = state.options().terminalVelocity();
            boolean zeroGravity = !entity.isNoGravity() && state.factor() == 0.0;
            boolean includeForLiving = living && zeroGravity;
            if (customGravity == null && !noAirDrag && terminalOverride == null
                    && !includeForLiving) {
                continue;
            }
            entries.add(new GravitySyncPayload.Entry(entity.getUUID(), customGravity != null,
                    customGravity == null ? 0.0 : customGravity, noAirDrag, terminalOverride,
                    zeroGravity));
        }
        entries.sort(Comparator.comparing(GravitySyncPayload.Entry::entityId));
        return new GravitySyncPayload(entries, settings.terminalVelocity());
    }

    public double adjustFallDistance(Entity entity, double fallDistance) {
        if (!(entity.level() instanceof ServerLevel)
                || !isActive(entity.level())) {
            return fallDistance;
        }
        GravityState state = getEffectiveState(entity);
        if (resolveFallDamageMode(state, GravityConfig.get())
                != GravityOptions.FallDamageMode.CALIBRATED) {
            return fallDistance;
        }
        return GravityPhysics.calibratedFallDistance(fallDistance, state.factor());
    }

    // ------------------------------------------------------------------
    // Entity attributes
    // ------------------------------------------------------------------

    private void applyEntity(Entity entity) {
        if (entity instanceof LivingEntity living) {
            applyAttributes(living);
        }
    }

    private void applyAttributes(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel) || !isActive(entity.level())) {
            removeModifier(entity, Attributes.GRAVITY, GRAVITY_MODIFIER);
            removeModifier(entity, Attributes.AIR_DRAG_MODIFIER, AIR_DRAG_MODIFIER);
            removeModifier(entity, Attributes.JUMP_STRENGTH, JUMP_MODIFIER);
            return;
        }
        GravityConfig.Settings settings = GravityConfig.get();
        GravityState state = getEffectiveState(entity);
        double targetGravity = Math.clamp(state.acceleration(), 0.0, 1.0);
        AttributeInstance gravity = entity.getAttribute(Attributes.GRAVITY);
        if (gravity != null) {
            double base = gravity.getBaseValue();
            if (base > 0.0) {
                setMultiplier(gravity, GRAVITY_MODIFIER, targetGravity / base - 1.0);
            }
        }
        if (resolveDragMode(state, settings) == GravityOptions.DragMode.OFF) {
            AttributeInstance airDrag = entity.getAttribute(Attributes.AIR_DRAG_MODIFIER);
            if (airDrag != null) {
                setMultiplier(airDrag, AIR_DRAG_MODIFIER, -1.0);
            }
        } else {
            removeModifier(entity, Attributes.AIR_DRAG_MODIFIER, AIR_DRAG_MODIFIER);
        }
        if (resolveJumpMode(state, settings) == GravityOptions.JumpMode.CONSTANT_HEIGHT) {
            AttributeInstance jump = entity.getAttribute(Attributes.JUMP_STRENGTH);
            if (jump != null) {
                double scale = targetGravity > 0.0
                        ? Math.sqrt(targetGravity / GravityPhysics.VANILLA_LIVING_GRAVITY)
                        : 0.0;
                setMultiplier(jump, JUMP_MODIFIER, scale - 1.0);
            }
        } else {
            removeModifier(entity, Attributes.JUMP_STRENGTH, JUMP_MODIFIER);
        }
    }

    private static void setMultiplier(AttributeInstance instance, Identifier id, double amount) {
        if (Math.abs(amount) < 1.0E-9) {
            if (instance.getModifier(id) != null) {
                instance.removeModifier(id);
            }
            return;
        }
        AttributeModifier existing = instance.getModifier(id);
        if (existing != null
                && existing.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                && Math.abs(existing.amount() - amount) < 1.0E-9) {
            return;
        }
        instance.addOrUpdateTransientModifier(new AttributeModifier(
                id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    static GravityOptions.DragMode resolveDragMode(GravityState state, GravityConfig.Settings settings) {
        GravityOptions.DragMode override = state.options().dragMode();
        if (override != null) {
            return override;
        }
        return switch (settings.dragMode()) {
            case OFF -> GravityOptions.DragMode.OFF;
            case VANILLA -> GravityOptions.DragMode.VANILLA;
        };
    }

    static GravityOptions.JumpMode resolveJumpMode(GravityState state, GravityConfig.Settings settings) {
        GravityOptions.JumpMode override = state.options().jumpMode();
        if (override != null) {
            return override;
        }
        return switch (settings.jumpMode()) {
            case REALISTIC -> GravityOptions.JumpMode.REALISTIC;
            case CONSTANT_HEIGHT -> GravityOptions.JumpMode.CONSTANT_HEIGHT;
        };
    }

    static GravityOptions.FallDamageMode resolveFallDamageMode(GravityState state,
                                                                GravityConfig.Settings settings) {
        GravityOptions.FallDamageMode override = state.options().fallDamageMode();
        if (override != null) {
            return override;
        }
        return switch (settings.fallDamageMode()) {
            case CALIBRATED -> GravityOptions.FallDamageMode.CALIBRATED;
            case VANILLA -> GravityOptions.FallDamageMode.VANILLA;
        };
    }

    static double resolveTerminalVelocity(GravityState state, GravityConfig.Settings settings) {
        Double override = state.options().terminalVelocity();
        return override != null ? override : settings.terminalVelocity();
    }

    private static void removeModifier(LivingEntity entity,
                                       net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
                                       Identifier id) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null && instance.getModifier(id) != null) {
            instance.removeModifier(id);
        }
    }

    // ------------------------------------------------------------------
    // Chunk-skip transit tracking
    // ------------------------------------------------------------------

    private void tickTransit(ServerPlayer player, GravityConfig.Settings settings) {
        Vec3 position = player.position();
        ChunkSkipTracker tracker = transit.computeIfAbsent(player.getUUID(),
                ignored -> new ChunkSkipTracker());
        boolean canSkip = settings.chunkSkipEnabled() && !player.isSpectator();
        boolean reloadChunks = tracker.update(
                new ChunkSkipTracker.Position(position.x, position.y, position.z),
                player.level().dimension(),
                canSkip,
                settings.highSpeedThreshold(),
                settings.stopSpeedThreshold(),
                settings.stopTicks());
        if (reloadChunks && player.level() instanceof ServerLevel level) {
            level.getChunkSource().move(player);
            releaseChunkAnchor(player.getUUID());
        } else if (player.level() instanceof ServerLevel serverLevel) {
            if (tracker.isSkipping(serverLevel.dimension())) {
                ensureChunkAnchor(player, serverLevel);
            } else {
                releaseChunkAnchor(player.getUUID());
            }
        }
    }

    public boolean shouldSkipChunkMove(ServerPlayer player) {
        GravityConfig.Settings settings = GravityConfig.get();
        if (!settings.chunkSkipEnabled() || player.isSpectator()) {
            return false;
        }
        ChunkSkipTracker tracker = transit.get(player.getUUID());
        if (tracker == null) {
            return false;
        }
        Vec3 position = player.position();
        boolean skipping = tracker.shouldStartSkipping(
                new ChunkSkipTracker.Position(position.x, position.y, position.z),
                player.level().dimension(),
                settings.highSpeedThreshold());
        if (skipping && player.level() instanceof ServerLevel level) {
            ensureChunkAnchor(player, level);
        }
        return skipping;
    }

    /**
     * Keeps the player's current chunk entity-ticking (and a small local load
     * bubble around it) while the normal view-distance player tickets stay at
     * the position where skipping began. Fireworks need a ticking chunk to
     * apply their elytra boost, and the client needs the current chunk tracked
     * to receive the firework entity.
     */
    private void ensureChunkAnchor(ServerPlayer player, ServerLevel level) {
        ChunkPos position = player.chunkPosition();
        ChunkAnchor current = chunkAnchors.get(player.getUUID());
        if (current != null && current.level() == level && current.pos().equals(position)) {
            return;
        }
        if (current != null) {
            releaseChunkAnchor(player.getUUID());
        }
            level.getChunkSource().addTicketWithRadius(
                    ChunkAnchorTickets.TICKET, position, CHUNK_ANCHOR_RADIUS);
        chunkAnchors.put(player.getUUID(), new ChunkAnchor(level, position));
    }

    private void releaseChunkAnchor(UUID playerId) {
        ChunkAnchor anchor = chunkAnchors.remove(playerId);
        if (anchor != null) {
            anchor.level().getChunkSource().removeTicketWithRadius(
                    ChunkAnchorTickets.TICKET, anchor.pos(), CHUNK_ANCHOR_RADIUS);
        }
    }

    private void releaseAllChunkAnchors() {
        for (ChunkAnchor anchor : chunkAnchors.values()) {
            anchor.level().getChunkSource().removeTicketWithRadius(
                    ChunkAnchorTickets.TICKET, anchor.pos(), CHUNK_ANCHOR_RADIUS);
        }
        chunkAnchors.clear();
    }

    /**
     * A teleport (including server rollback) must not be mistaken for fast
     * horizontal movement. Resetting the tracker makes the following chunk
     * move load the destination normally; the tick check establishes a fresh
     * baseline there.
     */
    public void onTeleportAccepted(ServerPlayer player) {
        releaseChunkAnchor(player.getUUID());
        ChunkSkipTracker tracker = transit.get(player.getUUID());
        if (tracker != null) {
            tracker.reset();
        }
    }

    @Override
    public void invalidateEffectiveState(Entity entity) {
        Objects.requireNonNull(entity, "entity");
        gravityCache.invalidate(entity.getUUID());
    }

    @Override
    public void invalidateAllEffectiveStates() {
        gravityCache.clear();
    }

    private record ClientGravity(boolean customGravity, double gravity, boolean noAirDrag,
                                 Double terminalVelocity, boolean zeroGravity) {
    }

    private record SteeringPlan(Entity owner, int expiresAtTick,
                                double goalX, double goalY, double goalZ,
                                ZeroGravityMobSteering.Direction direction) {
    }

    private record ChunkAnchor(ServerLevel level, ChunkPos pos) {
    }

    /**
     * Runtime-only ticket type for the local bubble kept around the current
     * player chunk during chunk skipping. It is non-persistent, so it is never
     * written into chunk ticket data and does not need a registry entry.
     * Initialization is delayed until the first server-side use: constructing
     * a TicketType triggers TicketType's static built-in ticket registration,
     * which requires the Minecraft bootstrap and must not run when the manager
     * class is loaded by unit tests.
     */
    private static final class ChunkAnchorTickets {
        private static final TicketType TICKET = new TicketType(
                TicketType.NO_TIMEOUT,
                TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION);
    }

    private record ResolvedGravity(GravityState state, long earliestExpiry) {
    }

    // ------------------------------------------------------------------
    // Resolution and storage helpers
    // ------------------------------------------------------------------

    private ResolvedGravity resolveState(Entity entity, MinecraftServer server, GravityWorldData data,
                                         String dimension, GravityConfig.Settings settings) {
        GravityWorldData.StoredDefault globalDefault = data.getGlobalDefault();
        GravityState best = globalDefault != null
                ? globalDefault.toState(PRIORITY_GLOBAL_DEFAULT)
                : configFallback;
        long earliestExpiry = 0L;
        GravityWorldData.StoredDefault dimensionDefault =
                data.getDimensionDefaults().get(dimension);
        if (dimensionDefault != null) {
            best = dimensionDefault.toState(PRIORITY_DIMENSION_DEFAULT);
        }
        Map<String, Map<Integer, GravityWorldData.StoredState>> statesByUuid =
                settings.persistentEntityStates() ? data.getEntityStates() : transientStates;
        String key = entity.getUUID().toString();
        Map<Integer, GravityWorldData.StoredState> states = statesByUuid.get(key);
        if (states != null) {
            Iterator<Map.Entry<Integer, GravityWorldData.StoredState>> iterator = states.entrySet().iterator();
            boolean removed = false;
                while (iterator.hasNext()) {
                    Map.Entry<Integer, GravityWorldData.StoredState> entry = iterator.next();
                    GravityWorldData.StoredState stored = entry.getValue();
                    if (stored.isExpired(server.getTickCount())) {
                        iterator.remove();
                        removed = true;
                        continue;
                    }
                    long expiresAt = stored.expiresAt();
                    if (expiresAt > 0L && (earliestExpiry == 0L || expiresAt < earliestExpiry)) {
                        earliestExpiry = expiresAt;
                    }
                    if (entry.getKey() > best.priority()) {
                        best = stored.toState().withPriority(entry.getKey());
                    }
            }
            if (removed) {
                if (states.isEmpty()) {
                    statesByUuid.remove(key);
                }
                markStatesDirty(server, data);
            }
        }
        // Zones sit above entity states on priority but below providers; a zone's
        // state carries its own priority, just like a provider's state does.
        Map<String, GravityWorldData.StoredZone> zones = data.getZones().get(dimension);
        if (zones != null) {
            Vec3 position = entity.position();
            GravityWorldData.StoredZone winner = null;
            int winnerPriority = best.priority();
            for (GravityWorldData.StoredZone stored : zones.values()) {
                if (stored.priority() > winnerPriority
                        && stored.contains(position.x, position.y, position.z)) {
                    winner = stored;
                    winnerPriority = stored.priority();
                }
            }
            if (winner != null) {
                best = winner.state().toState(winnerPriority);
            }
        }
        // With zero or one provider there is nothing to sort; avoid allocating
        // a snapshot list on the entity-tick hot path for the common case.
        List<GravityProvider> snapshot;
        if (providers.size() <= 1) {
            snapshot = providers;
        } else {
            snapshot = new ArrayList<>(providers);
            snapshot.sort(Comparator.comparingInt(GravityProvider::priority).reversed());
        }
        for (GravityProvider provider : snapshot) {
            try {
                int providerPriority = provider.priority();
                if (providerPriority <= best.priority()) {
                    continue;
                }
                Optional<GravityState> candidate = provider.resolve(entity);
                if (candidate != null && candidate.isPresent()) {
                    best = candidate.get().withPriority(providerPriority);
                }
            } catch (RuntimeException exception) {
                GravityPhysicsLib.LOGGER.error("A gravity provider failed for {}", entity, exception);
            }
        }
        return new ResolvedGravity(best, earliestExpiry);
    }

    private static GravityState fallbackState(GravityConfig.Settings settings) {
        return new GravityState("default", settings.defaultFactor(), PRIORITY_CONFIG_DEFAULT);
    }

    private Map<String, Map<Integer, GravityWorldData.StoredState>> stateMap(
            MinecraftServer server, GravityWorldData data) {
        return GravityConfig.get().persistentEntityStates()
                ? data.getEntityStates()
                : transientStates;
    }

    private void markStatesDirty(MinecraftServer server, GravityWorldData data) {
        if (GravityConfig.get().persistentEntityStates()) {
            data.setDirty();
        }
    }

    private GravityWorldData data(MinecraftServer server) {
        if (server == cachedDataServer && cachedWorldData != null) {
            return cachedWorldData;
        }
        GravityWorldData loaded = server.getDataStorage().computeIfAbsent(GravityWorldData.TYPE);
        cachedDataServer = server;
        cachedWorldData = loaded;
        dimensionKeys.clear();
        return loaded;
    }

    private String dimensionKey(Level level) {
        String key = dimensionKeys.get(level);
        if (key == null) {
            key = level.dimension().identifier().toString();
            dimensionKeys.put(level, key);
        }
        return key;
    }
}
