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
import github.yifei.gravityphysicslib.network.GravityOrientationPayload;
import github.yifei.gravityphysicslib.network.GravitySyncPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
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
import net.minecraft.world.level.block.state.BlockState;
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
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Server-authoritative implementation of the public gravity service.
 */
public final class GravityManager implements GravityService {
    public static final GravityManager INSTANCE = new GravityManager();

    /**
     * Client-only hook used by the mouse-look mixin. Returning {@code true}
     * means the local full-body attitude consumed the look delta.
     */
    @FunctionalInterface
    public interface ClientLookHandler {
        boolean handlePlayerTurn(Player player, float yawDelta, float pitchDelta);
    }

    private static final int SCAN_INTERVAL = 20;
    private static final int SYNC_INTERVAL = 10;
    private static final double SYNC_RADIUS_SQR = 512.0 * 512.0;
    private static final double ZERO_GRAVITY_MAX_SPEED = 0.8;
    private static final int STEERING_CACHE_TICKS = 4;
    private static final int STEERING_BLOCKED_CACHE_TICKS = 2;
    private static final double STEERING_CACHE_DOT = 0.95;
    private static final int PATH_MAX_NODES = 256;
    private static final int PATH_MAX_DISTANCE = 48;
    private static final int AGGRO_THROTTLE_TICKS = 10;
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
    private final Map<UUID, ZeroGravitySpin.State> mobPostures = new HashMap<>();
    private final Map<UUID, ZeroGravityOrientation.Pose> playerPoses = new HashMap<>();
    /** Players whose full 3D pose is driven by their own client's look input. */
    private final Set<UUID> orientationSynced = new HashSet<>();
    /** Subset of synced players whose pose belongs to opt-in elytra banking. */
    private final Set<UUID> elytraSynced = new HashSet<>();
    private final Map<UUID, PathPlan> pathPlans = new HashMap<>();
    private final ZeroGravityMobPathBudget pathBudget = new ZeroGravityMobPathBudget();
    private final Map<Level, String> dimensionKeys = new IdentityHashMap<>();
    private MinecraftServer cachedDataServer;
    private GravityWorldData cachedWorldData;
    private volatile Map<UUID, ClientGravity> clientGravity = Map.of();
    private final Map<UUID, RenderPosture> renderPostures = new ConcurrentHashMap<>();
    private final Map<UUID, RenderPose> renderPoses = new ConcurrentHashMap<>();
    private volatile double clientTerminalVelocity;
    private volatile GravityState configFallback = fallbackState(GravityConfig.get());
    private int scanTimer;
    private int syncTimer;
    private boolean clientSyncDirty;
    private volatile ClientLookHandler clientLookHandler;
    private final Random shuffleRandom = new Random();
    private int lastShuffleCountdownSecond = -1;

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
        return isActive(serverLevel.getServer());
    }

    /** Server-wide activation flag, independent of the command source's dimension. */
    public boolean isActive(MinecraftServer server) {
        return data(server).isActive();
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

    public GravityWorldData.ShuffleData getShuffleState(MinecraftServer server) {
        return data(server).getShuffle();
    }

    /**
     * Starts the saved-world random preset game and applies the first preset.
     * Returns {@code null} when gravity is not enabled or the game is already running.
     */
    public GravityState startShuffle(MinecraftServer server, int intervalSeconds) {
        GravityWorldData data = data(server);
        if (!data.isActive() || data.getShuffle().running()) {
            return null;
        }
        GravityState selected = pickShufflePreset(data.getShuffle().currentPreset());
        if (selected == null) {
            return null;
        }
        int interval = GravityShuffle.clampInterval(intervalSeconds);
        data.setShuffle(new GravityWorldData.ShuffleData(true, false, interval,
                GravityShuffle.ticksForSeconds(interval), selected.id()));
        lastShuffleCountdownSecond = -1;
        applyShuffleDefault(server, selected);
        return selected;
    }

    public boolean pauseShuffle(MinecraftServer server) {
        GravityWorldData data = data(server);
        GravityWorldData.ShuffleData state = data.getShuffle();
        if (!state.running() || state.paused()) {
            return false;
        }
        data.setShuffle(state.withPaused(true));
        clearShuffleCountdown(server);
        return true;
    }

    public boolean resumeShuffle(MinecraftServer server) {
        GravityWorldData data = data(server);
        GravityWorldData.ShuffleData state = data.getShuffle();
        if (!state.running() || !state.paused()) {
            return false;
        }
        data.setShuffle(state.withPaused(false));
        lastShuffleCountdownSecond = -1;
        return true;
    }

    /**
     * Changes the interval of a running game and restarts the countdown from
     * the new interval. A paused game stays paused. Returns {@code false} when
     * the game is not running or the interval is unchanged.
     */
    public boolean setShuffleInterval(MinecraftServer server, int intervalSeconds) {
        GravityWorldData data = data(server);
        GravityWorldData.ShuffleData state = data.getShuffle();
        if (!state.running()) {
            return false;
        }
        int interval = GravityShuffle.clampInterval(intervalSeconds);
        if (state.intervalSeconds() == interval) {
            return false;
        }
        data.setShuffle(state.withIntervalSeconds(interval));
        clearShuffleCountdown(server);
        return true;
    }

    /** Stops the game and immediately restores Earth gravity as the global default. */
    public boolean stopShuffle(MinecraftServer server) {
        GravityWorldData data = data(server);
        if (!data.getShuffle().running()) {
            return false;
        }
        data.setShuffle(GravityWorldData.ShuffleData.stopped());
        applyShuffleDefault(server, GravityPresets.EARTH);
        GravityShuffleMessages.clearTitle(server);
        lastShuffleCountdownSecond = -1;
        return true;
    }

    private void clearShuffleCountdown(MinecraftServer server) {
        if (lastShuffleCountdownSecond >= 0) {
            GravityShuffleMessages.clearTitle(server);
        }
        lastShuffleCountdownSecond = -1;
    }

    private void applyShuffleDefault(MinecraftServer server, GravityState state) {
        data(server).setGlobalDefault(new GravityWorldData.StoredDefault(
                state.id(), state.factor(), state.options()));
        refreshDefaults(server);
    }

    private GravityState pickShufflePreset(String previousId) {
        List<String> ids = new ArrayList<>(GravityPresets.all().keySet());
        ids.sort(String::compareTo);
        String previous = GravityPresetDisplay.normalize(previousId);
        List<String> candidates = new ArrayList<>(ids.size());
        for (String id : ids) {
            if (id != null && !id.equalsIgnoreCase(previous)) {
                candidates.add(id);
            }
        }
        if (candidates.isEmpty()) {
            candidates.addAll(ids);
        }
        if (candidates.isEmpty()) {
            return null;
        }
        String selectedId = candidates.get(shuffleRandom.nextInt(candidates.size()));
        return GravityPresets.byId(selectedId).orElse(null);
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
        lastShuffleCountdownSecond = -1;
        configFallback = fallbackState(settings);
        transientStates.clear();
        transit.clear();
        chunkAnchors.clear();
        lastClientSync.clear();
        clientGravity = Map.of();
        clientTerminalVelocity = 0.0;
        gravityCache.clear();
        steeringPlans.clear();
        mobPostures.clear();
        playerPoses.clear();
        orientationSynced.clear();
        elytraSynced.clear();
        pathPlans.clear();
        dimensionKeys.clear();
        applyAllEntities(server);
        syncAllPlayers(server, true);
    }

    public void reloadConfig(MinecraftServer server) {
        GravityConfig.Settings settings = GravityConfig.reload();
        configFallback = fallbackState(settings);
        gravityCache.clear();
        steeringPlans.clear();
        mobPostures.clear();
        playerPoses.clear();
        orientationSynced.clear();
        elytraSynced.clear();
        pathPlans.clear();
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
        tickShuffle(server);
        pathBudget.beginTick();
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer player : level.players()) {
                tickTransit(player, settings);
                pruneElytraPose(player);
            }
        }
        if (++scanTimer >= SCAN_INTERVAL) {
            scanTimer = 0;
            if (data(server).isActive()) {
                boolean trackPresent = !gravityCache.isEmpty()
                        || !transit.isEmpty() || !steeringPlans.isEmpty()
                        || !mobPostures.isEmpty() || !playerPoses.isEmpty()
                        || !pathPlans.isEmpty();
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
                    mobPostures.keySet().removeIf(uuid -> !present.contains(uuid));
                    playerPoses.keySet().removeIf(uuid -> !present.contains(uuid));
                    orientationSynced.removeIf(uuid -> !present.contains(uuid));
                    elytraSynced.removeIf(uuid -> !present.contains(uuid));
                    pathPlans.keySet().removeIf(uuid -> !present.contains(uuid));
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

    private void tickShuffle(MinecraftServer server) {
        GravityWorldData data = data(server);
        GravityWorldData.ShuffleData state = data.getShuffle();
        if (!state.running()) {
            return;
        }
        if (!data.isActive()) {
            data.setShuffle(GravityWorldData.ShuffleData.stopped());
            GravityShuffleMessages.clearTitle(server);
            lastShuffleCountdownSecond = -1;
            return;
        }
        if (state.paused()) {
            return;
        }
        int remaining = state.ticksRemaining() - 1;
        if (remaining > 0) {
            data.setShuffle(state.withTicksRemaining(remaining));
            updateShuffleCountdownTitle(server, remaining);
            return;
        }
        GravityShuffleMessages.clearTitle(server);
        lastShuffleCountdownSecond = -1;
        GravityState next = pickShufflePreset(state.currentPreset());
        int interval = state.intervalSeconds();
        if (next == null) {
            data.setShuffle(state.withTicksRemaining(GravityShuffle.ticksForSeconds(interval)));
            return;
        }
        data.setShuffle(new GravityWorldData.ShuffleData(true, false, interval,
                GravityShuffle.ticksForSeconds(interval), next.id()));
        applyShuffleDefault(server, next);
        GravityShuffleMessages.broadcastToAll(server,
                GravityShuffleMessages.rotated(next, interval));
        GravityShuffleMessages.broadcastPresetTitle(server, next.id());
    }

    private void updateShuffleCountdownTitle(MinecraftServer server, int ticksRemaining) {
        int countdown = GravityShuffle.countdownSeconds(ticksRemaining);
        if (countdown <= 0) {
            lastShuffleCountdownSecond = -1;
            return;
        }
        if (countdown == lastShuffleCountdownSecond) {
            return;
        }
        lastShuffleCountdownSecond = countdown;
        GravityShuffleMessages.broadcastCountdownTitle(server, countdown);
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
        if (entity instanceof Player player) {
            updatePlayerPosture(player);
        }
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

    /**
     * Whether vanilla travel must be suppressed for this mob because the
     * authoritative zero-gravity controller replaces it. This is evaluated on
     * the server only, including for mob subclasses that override travel and
     * skip LivingEntity.travel (such as Ghast and Phantom).
     */
    public boolean shouldSuppressZeroGravityMobTravel(Mob mob) {
        if (mob == null || mob.level().isClientSide() || !mob.isAlive() || mob.isNoAi()
                || mob.isNoGravity() || mob.isPassenger() || mob.isSpectator()
                || mob.isFallFlying() || mob.isInWater() || mob.isInLava()) {
            return false;
        }
        return isZeroGravity(mob);
    }

    /**
     * Authoritative server-side zero-gravity movement for every Mob. It runs at
     * the end of aiStep so it also handles mobs that override travel. Vanilla
     * travel is cancelled for these mobs; therefore this method always applies
     * the current velocity (or a small control correction) exactly once per
     * tick, even when there is no target, input or wander impulse.
     */
    public void applyZeroGravityMobControl(LivingEntity entity) {
        if (!(entity instanceof Mob mob) || mob.level().isClientSide()) {
            return;
        }
        UUID uuid = mob.getUUID();
        if (!isPostureEligible(mob)) {
            mobPostures.remove(uuid);
            pathPlans.remove(uuid);
            return;
        }
        GravityConfig.Settings settings = GravityConfig.get();
        double thrust = settings.zeroGravityThrust();
        boolean hasThrust = thrust > 0.0 && Double.isFinite(thrust);
        ZeroGravityMobSteering.Mobility mobility = classifyMob(mob);
        double maxSpeed = ZeroGravityMobSteering.maxSpeed(mobility);
        double thrustScale = ZeroGravityMobSteering.thrustScale(mobility);
        Vec3 current = mob.getDeltaMovement();
        double mx = current.x;
        double my = current.y;
        double mz = current.z;
        double fromX = mob.getX();
        double fromY = mob.getY() + mob.getBbHeight() * 0.5;
        double fromZ = mob.getZ();

        LivingEntity rawTarget = mob.getTarget();
        LivingEntity target = isValidPursuitTarget(mob, rawTarget) ? rawTarget : null;
        if (target == null && settings.zeroGravityMobAggro() && mob instanceof Enemy) {
            target = tryAcquireAggro(mob, settings);
            if (target != null) {
                mob.setTarget(target);
            }
        }

        double directionX = 0.0;
        double directionY = 0.0;
        double directionZ = 0.0;
        boolean hasDirection = false;
        if (target != null) {
            double targetX = target.getX();
            double targetY = target.getY() + target.getBbHeight() * 0.5;
            double targetZ = target.getZ();
            double dx = targetX - fromX;
            double dy = targetY - fromY;
            double dz = targetZ - fromZ;
            double stopDistance = ZeroGravityMobSteering.PURSUIT_STOP_DISTANCE;
            if (dx * dx + dy * dy + dz * dz > stopDistance * stopDistance) {
                ZeroGravityMobSteering.Direction direction = pursueDirection(
                        mob, target, fromX, fromY, fromZ, dx, dy, dz, settings);
                if (direction != null) {
                    if (hasThrust) {
                        double maxAcceleration = thrust * thrustScale;
                        double vx = direction.x() * maxSpeed - mx;
                        double vy = direction.y() * maxSpeed - my;
                        double vz = direction.z() * maxSpeed - mz;
                        double correctionLengthSqr = vx * vx + vy * vy + vz * vz;
                        if (correctionLengthSqr > maxAcceleration * maxAcceleration) {
                            double scale = maxAcceleration / Math.sqrt(correctionLengthSqr);
                            vx *= scale;
                            vy *= scale;
                            vz *= scale;
                        }
                        mx += vx;
                        my += vy;
                        mz += vz;
                    }
                    directionX = direction.x();
                    directionY = direction.y();
                    directionZ = direction.z();
                    hasDirection = true;
                }
            } else {
                // Brake gently instead of drifting through the target.
                mx *= 0.75;
                my *= 0.75;
                mz *= 0.75;
                directionX = dx;
                directionY = dy;
                directionZ = dz;
                hasDirection = true;
            }
        }

        if (!hasDirection) {
            boolean hasInput = mob.xxa != 0.0F || mob.zza != 0.0F
                    || mob.isJumping() || mob.isShiftKeyDown();
            if (hasInput) {
                if (hasThrust) {
                    Vec3 look = mob.getLookAngle();
                    double yaw = Math.toRadians(mob.getYRot());
                    double forward = mob.zza * thrust * thrustScale;
                    double strafe = mob.xxa * thrust * thrustScale;
                    double vertical = ((mob.isJumping() ? 1.0 : 0.0)
                            - (mob.isShiftKeyDown() ? 1.0 : 0.0)) * thrust * thrustScale;
                    double ax = look.x * forward + Math.cos(yaw) * strafe;
                    double ay = look.y * forward + vertical;
                    double az = look.z * forward + Math.sin(yaw) * strafe;
                    mx += ax;
                    my += ay;
                    mz += az;
                    directionX = ax;
                    directionY = ay;
                    directionZ = az;
                    hasDirection = true;
                }
            } else if (settings.zeroGravityMobWander() && hasThrust) {
                long mostSignificantBits = uuid.getMostSignificantBits();
                long leastSignificantBits = uuid.getLeastSignificantBits();
                int tickCount = mob.tickCount;
                if (ZeroGravityMobWander.isImpulseTick(
                        mostSignificantBits, leastSignificantBits, tickCount)) {
                    ZeroGravityMobWander.Impulse impulse = ZeroGravityMobWander.impulse(
                            mostSignificantBits, leastSignificantBits, tickCount, thrust);
                    if (impulse != null) {
                        ZeroGravityMobSteering.Direction direction = safeSteeringDirection(
                                mob, fromX, fromY, fromZ,
                                impulse.x(), impulse.y(), impulse.z());
                        if (direction != null) {
                            double magnitude = Math.sqrt(impulse.x() * impulse.x()
                                    + impulse.y() * impulse.y()
                                    + impulse.z() * impulse.z()) * thrustScale;
                            mx += direction.x() * magnitude;
                            my += direction.y() * magnitude;
                            mz += direction.z() * magnitude;
                            directionX = direction.x();
                            directionY = direction.y();
                            directionZ = direction.z();
                            hasDirection = true;
                        }
                    }
                }
            }
        }

        double movementLengthSqr = mx * mx + my * my + mz * mz;
        if (movementLengthSqr > maxSpeed * maxSpeed) {
            double scale = maxSpeed / Math.sqrt(movementLengthSqr);
            mx *= scale;
            my *= scale;
            mz *= scale;
            movementLengthSqr = maxSpeed * maxSpeed;
        }
        if (!hasDirection && movementLengthSqr > 1.0E-12) {
            directionX = mx;
            directionY = my;
            directionZ = mz;
            hasDirection = true;
        }
        moveZeroGravity(mob, mx, my, mz);
        if (hasDirection) {
            updateMobPosture(mob, directionX, directionY, directionZ, true);
        } else {
            updateMobPosture(mob, 0.0, 0.0, 0.0, false);
        }
    }

    private boolean isPostureEligible(LivingEntity entity) {
        if (!entity.isAlive() || entity.isNoGravity() || entity.isPassenger()
                || entity.isSpectator() || entity.isSleeping() || entity.isFallFlying()
                || entity.isInWater() || entity.isInLava()) {
            return false;
        }
        if (entity instanceof Player player && player.getAbilities().flying) {
            return false;
        }
        if (entity instanceof Mob mob && mob.isNoAi()) {
            return false;
        }
        return isZeroGravity(entity);
    }

    /**
     * Whether this player may look past the vanilla [-90, 90] pitch limit.
     * Requires the unlimited-look option and either active elytra gliding
     * (any gravity) or the same eligibility as zero-gravity posture (alive,
     * actually in zero gravity, not a passenger, sleeping, in water/lava,
     * gliding, or flying in creative). Gliding only unlocks pitch; it keeps
     * the vanilla elytra pose and does not enable full-body attitude.
     */
    public boolean canUseFreeLook(Player player) {
        return player != null
                && (GravityViewPolicy.allowUnlimitedPitch(
                        GravityConfig.get().zeroGravityUnlimitedLook(),
                        player.isFallFlying(),
                        isPostureEligible(player))
                || isPlayerElytraRollEligible(player));
    }

    /** Public eligibility check shared by the client attitude controller. */
    public boolean isPlayerPostureEligible(Player player) {
        return player != null && isPostureEligible(player);
    }

    /**
     * Whether the opt-in flight-stick attitude may drive this gliding player,
     * regardless of the world's gravity multiplier. It is a visual/flight-input
     * feature only and never requires the zero-gravity posture rules.
     */
    public boolean isPlayerElytraRollEligible(Player player) {
        return player != null && GravityConfig.get().elytraRollEnabled()
                && player.isAlive() && player.isFallFlying()
                && !player.isSpectator() && !player.isPassenger()
                && !player.isAutoSpinAttack();
    }

    /** Installed by the client-only Minecraft mixin; absent on dedicated servers. */
    public void setClientLookHandler(ClientLookHandler handler) {
        this.clientLookHandler = handler;
    }

    /**
     * Lets the local client consume mouse look as a rotation of the full body.
     * Always returns {@code false} on a dedicated server or before the client
     * handler is installed, in which case vanilla/legacy rotation runs.
     */
    public boolean handleClientPlayerTurn(Player player, float yawDelta, float pitchDelta) {
        ClientLookHandler handler = this.clientLookHandler;
        return handler != null && handler.handlePlayerTurn(player, yawDelta, pitchDelta);
    }

    /**
     * Applies a pose streamed by the owning client. Only eligible zero-gravity
     * or opt-in elytra players in a server world are accepted. An identical
     * keepalive snapshot for the same controller does not dirty the global
     * broadcast; a real change replaces the stored pose and schedules one.
     */
    public void applyClientOrientation(Player player, GravityOrientationPayload payload) {
        if (!(player instanceof ServerPlayer serverPlayer) || payload == null) {
            return;
        }
        boolean zeroGravity = GravityConfig.get().zeroGravityTumbling()
                && isPostureEligible(serverPlayer);
        boolean elytraFlight = isPlayerElytraRollEligible(serverPlayer);
        if (!zeroGravity && !elytraFlight) {
            return;
        }
        ZeroGravityOrientation.Pose incoming = payload.toPose();
        UUID uuid = serverPlayer.getUUID();
        ZeroGravityOrientation.Pose previous = playerPoses.get(uuid);
        boolean sameController = elytraSynced.contains(uuid) == !zeroGravity;
        if (previous != null && previous.equals(incoming)
                && orientationSynced.contains(uuid) && sameController) {
            return;
        }
        playerPoses.put(uuid, incoming);
        orientationSynced.add(uuid);
        if (zeroGravity) {
            elytraSynced.remove(uuid);
        } else {
            elytraSynced.add(uuid);
        }
        clientSyncDirty = true;
    }

    private LivingEntity tryAcquireAggro(Mob mob, GravityConfig.Settings settings) {
        if (!(mob instanceof Enemy) || !(mob.level() instanceof ServerLevel level)) {
            return null;
        }
        int offset = Math.floorMod(mob.getUUID().hashCode(), AGGRO_THROTTLE_TICKS);
        if (Math.floorMod(mob.tickCount + offset, AGGRO_THROTTLE_TICKS) != 0) {
            return null;
        }
        double range = settings.zeroGravityMobAggroRange();
        double bestSqr = range * range;
        LivingEntity best = null;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || !mob.canAttack(player)) {
                continue;
            }
            double distanceSqr = mob.distanceToSqr(player);
            if (distanceSqr <= bestSqr) {
                bestSqr = distanceSqr;
                best = player;
            }
        }
        return best;
    }

    private ZeroGravityMobSteering.Direction pursueDirection(
            Mob mob, LivingEntity target, double fromX, double fromY, double fromZ,
            double dx, double dy, double dz, GravityConfig.Settings settings) {
        double goalX = dx;
        double goalY = dy;
        double goalZ = dz;
        if (settings.zeroGravityMobPathfinding()) {
            Waypoint waypoint = pathWaypoint(mob, target, fromX, fromY, fromZ,
                    target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ());
            if (waypoint != null) {
                goalX = waypoint.x() - fromX;
                goalY = waypoint.y() - fromY;
                goalZ = waypoint.z() - fromZ;
            }
        }
        return safeSteeringDirection(mob, fromX, fromY, fromZ, goalX, goalY, goalZ);
    }

    private Waypoint pathWaypoint(Mob mob, LivingEntity target,
                                  double fromX, double fromY, double fromZ,
                                  double targetX, double targetY, double targetZ) {
        UUID uuid = mob.getUUID();
        int now = mob.tickCount;
        PathPlan plan = pathPlans.get(uuid);
        UUID targetId = target.getUUID();
        boolean sameOwnerAndTarget = plan != null && plan.owner() == mob
                && plan.targetId().equals(targetId);
        int ageTicks = sameOwnerAndTarget ? now - plan.createdAtTick() : 0;
        if (!ZeroGravityMobPathBudget.isPlanFresh(sameOwnerAndTarget, ageTicks)) {
            if (!pathBudget.tryAcquireSearch()) {
                return null;
            }
            Level level = mob.level();
            List<ZeroGravityPathfinder.Cell> cells = ZeroGravityPathfinder.find(
                    Mth.floor(fromX), Mth.floor(fromY), Mth.floor(fromZ),
                    Mth.floor(targetX), Mth.floor(targetY), Mth.floor(targetZ),
                    PATH_MAX_NODES, PATH_MAX_DISTANCE, (x, y, z) -> {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (!level.isInWorldBounds(pos)) {
                            return false;
                        }
                        return level.getBlockState(pos)
                                .getCollisionShape(level, pos).isEmpty();
                    });
            plan = new PathPlan(mob, targetId, now, List.copyOf(cells));
            pathPlans.put(uuid, plan);
        }
        for (ZeroGravityPathfinder.Cell cell : plan.cells()) {
            double cx = cell.x() + 0.5;
            double cy = cell.y() + 0.5;
            double cz = cell.z() + 0.5;
            double dx = cx - fromX;
            double dy = cy - fromY;
            double dz = cz - fromZ;
            if (dx * dx + dy * dy + dz * dz > 0.35 * 0.35) {
                return new Waypoint(cx, cy, cz);
            }
        }
        return null;
    }

    private void updateMobPosture(Mob mob, double dx, double dy, double dz,
                                  boolean hasDirection) {
        UUID uuid = mob.getUUID();
        double previousYawRadians = Math.toRadians(mob.getYRot());
        if (hasDirection) {
            float yaw = ZeroGravityMobPosture.yawTowards(dx, dy, dz, mob.getYRot());
            float pitch = ZeroGravityMobPosture.pitchTowards(dx, dy, dz, mob.getXRot());
            mob.setYRot(yaw);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
            mob.setXRot(pitch);
        }
        ZeroGravitySpin.State previous = mobPostures.get(uuid);
        ZeroGravitySpin.State state = previous != null
                ? previous
                : ZeroGravitySpin.seeded(uuid.getMostSignificantBits(),
                        uuid.getLeastSignificantBits());
        double lateral = hasDirection
                ? dx * -Math.cos(previousYawRadians)
                        + dz * -Math.sin(previousYawRadians)
                : 0.0;
        double pitchAccel = hasDirection ? -dy * 0.12 : 0.0;
        double rollAccel = lateral * 0.08;
        mobPostures.put(uuid, ZeroGravitySpin.step(state, pitchAccel, 0.0, rollAccel,
                ZeroGravitySpin.DEFAULT_DAMPING, ZeroGravitySpin.MAX_RATE_DEGREES_PER_TICK));
    }

    /**
     * Server-side pose bookkeeping. Players running this mod's client stream
     * their complete mouse-steered quaternion, which is kept untouched here.
     * A player without that stream is given a neutral pose derived from the
     * entity's current yaw/pitch so rendering still has a valid orientation.
     * Called from the server-side travel hook so it also runs when no thrust is
     * requested.
     */
    private void updatePlayerPosture(Player player) {
        if (player.level().isClientSide()) {
            return;
        }
        UUID uuid = player.getUUID();
        GravityConfig.Settings settings = GravityConfig.get();
        if (elytraSynced.contains(uuid)) {
            if (isPlayerElytraRollEligible(player) && orientationSynced.contains(uuid)) {
                // Opt-in elytra banking can run in any gravity. Keep the pose
                // streamed by the gliding client instead of a zero-g fallback.
                return;
            }
            elytraSynced.remove(uuid);
            orientationSynced.remove(uuid);
            playerPoses.remove(uuid);
        }
        if (!settings.zeroGravityTumbling() || !isPostureEligible(player)) {
            playerPoses.remove(uuid);
            orientationSynced.remove(uuid);
            return;
        }
        ZeroGravityOrientation.Pose previous = playerPoses.get(uuid);
        if (previous != null && orientationSynced.contains(uuid)) {
            // The local client owns full 3D mouse steering; do not overwrite it
            // with the server's coarser entity yaw/pitch rotation.
            return;
        }
        playerPoses.put(uuid, ZeroGravityOrientation.viewPose(
                player.getXRot(), player.getYRot()));
    }

    /** Clears an elytra pose as soon as its flight, passenger state or opt-in option ends. */
    private void pruneElytraPose(ServerPlayer player) {
        UUID uuid = player.getUUID();
        if (elytraSynced.contains(uuid) && !isPlayerElytraRollEligible(player)) {
            elytraSynced.remove(uuid);
            orientationSynced.remove(uuid);
            playerPoses.remove(uuid);
            clientSyncDirty = true;
        }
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
        long syncedAtNanos = System.nanoTime();
        for (GravitySyncPayload.Entry entry : payload.entries()) {
            next.put(entry.entityId(), new ClientGravity(
                    entry.customGravity(), entry.gravity(), entry.noAirDrag(),
                    entry.terminalVelocity(), entry.zeroGravity(),
                    entry.postureYaw(), entry.posturePitch(), entry.postureRoll(),
                    entry.postureYawRate(), entry.posturePitchRate(),
                    entry.postureRollRate(), syncedAtNanos, entry.orientation()));
        }
        clientGravity = Map.copyOf(next);
        if (!renderPostures.isEmpty()) {
            renderPostures.keySet().retainAll(next.keySet());
        }
        if (!renderPoses.isEmpty()) {
            renderPoses.keySet().retainAll(next.keySet());
        }
    }

    public boolean hasClientPosture(Entity entity) {
        if (entity == null) {
            return false;
        }
        ClientGravity gravity = clientGravity.get(entity.getUUID());
        return gravity != null && gravity.postureYaw() != null
                && gravity.posturePitch() != null && gravity.postureRoll() != null;
    }

    public float clientPostureYaw(Entity entity) {
        ClientGravity gravity = entity == null ? null : clientGravity.get(entity.getUUID());
        return gravity == null || gravity.postureYaw() == null ? 0.0F : gravity.postureYaw();
    }

    public float clientPosturePitch(Entity entity) {
        ClientGravity gravity = entity == null ? null : clientGravity.get(entity.getUUID());
        return gravity == null || gravity.posturePitch() == null ? 0.0F : gravity.posturePitch();
    }

    public float clientPostureRoll(Entity entity) {
        ClientGravity gravity = entity == null ? null : clientGravity.get(entity.getUUID());
        return gravity == null || gravity.postureRoll() == null ? 0.0F : gravity.postureRoll();
    }

    /** Whether a synced rigid-body orientation is available for this entity. */
    public boolean hasClientOrientation(Entity entity) {
        if (entity == null) {
            return false;
        }
        ClientGravity gravity = clientGravity.get(entity.getUUID());
        return gravity != null && gravity.orientation() != null;
    }

    /**
     * Returns the smoothed full-body quaternion pose for a synced player, or
     * null when the server did not send a rigid-body orientation for it. Player
     * poses are steered by mouse deltas on the owning client, so rates are not
     * used to extrapolate orientation here; only a short visual smoothing is
     * applied between snapshots.
     */
    public ZeroGravityOrientation.Pose clientOrientation(Entity entity) {
        if (entity == null) {
            return null;
        }
        ClientGravity gravity = clientGravity.get(entity.getUUID());
        if (gravity == null || gravity.orientation() == null) {
            return null;
        }
        GravitySyncPayload.Entry.Orientation orientation = gravity.orientation();
        ZeroGravityOrientation.Pose synced = new ZeroGravityOrientation.Pose(
                orientation.x(), orientation.y(), orientation.z(), orientation.w(),
                orientation.wx(), orientation.wy(), orientation.wz());
        UUID uuid = entity.getUUID();
        long now = System.nanoTime();
        RenderPose previous = renderPoses.get(uuid);
        ZeroGravityOrientation.Pose smoothed = synced;
        if (previous != null) {
            double elapsedSeconds = Math.max(0.0,
                    Math.min(0.25, (now - previous.updatedAtNanos()) / 1_000_000_000.0));
            float alpha = (float) (1.0 - Math.exp(-elapsedSeconds * 24.0));
            smoothed = ZeroGravityOrientation.nlerp(
                    new ZeroGravityOrientation.Pose(previous.x(), previous.y(),
                            previous.z(), previous.w(), 0.0F, 0.0F, 0.0F),
                    synced, alpha);
        }
        renderPoses.put(uuid, new RenderPose(smoothed.x(), smoothed.y(),
                smoothed.z(), smoothed.w(), now));
        return smoothed;
    }

    /**
     * Returns the extrapolated visual pose for a synced living entity, or null
     * when no synced posture is available (older servers, entities outside the
     * sync radius, or non-living entities).
     */
    public ZeroGravityTumble.Angles clientPostureAngles(Entity entity) {
        return clientPostureAngles(entity,
                entity instanceof Player player ? player.getXRot() : 0.0F);
    }

    /**
     * Variant used by the renderer so player body pitch follows the
     * interpolated view pitch of the current frame.
     */
    public ZeroGravityTumble.Angles clientPostureAngles(Entity entity, float lookPitch) {
        if (entity == null) {
            return null;
        }
        if (entity instanceof Player) {
            ZeroGravityOrientation.Pose orientation = clientOrientation(entity);
            if (orientation != null) {
                return ZeroGravityOrientation.euler(orientation);
            }
        }
        ClientGravity gravity = clientGravity.get(entity.getUUID());
        if (gravity == null || gravity.postureYaw() == null
                || gravity.posturePitch() == null || gravity.postureRoll() == null) {
            return null;
        }
        ZeroGravitySpin.State state = new ZeroGravitySpin.State(
                gravity.posturePitch(), gravity.postureYaw(), gravity.postureRoll(),
                gravity.posturePitchRate() == null ? 0.0F : gravity.posturePitchRate(),
                gravity.postureYawRate() == null ? 0.0F : gravity.postureYawRate(),
                gravity.postureRollRate() == null ? 0.0F : gravity.postureRollRate());
        double elapsedTicks = Math.max(0.0,
                (System.nanoTime() - gravity.syncedAtNanos()) / 50_000_000.0);
        ZeroGravitySpin.State predicted = entity instanceof Player
                ? ZeroGravitySpin.extrapolatePlayer(state, (float) elapsedTicks)
                : ZeroGravitySpin.extrapolate(
                        state, (float) elapsedTicks,
                        ZeroGravitySpin.MAX_RATE_DEGREES_PER_TICK);
        float targetPitch = predicted.pitch();
        if (entity instanceof Player) {
            targetPitch = ZeroGravitySpin.playerTargetPitch(
                    lookPitch, predicted.pitch());
        }
        float targetRoll = predicted.roll();
        float targetYaw = predicted.yaw();
        UUID uuid = entity.getUUID();
        long now = System.nanoTime();
        RenderPosture previous = renderPostures.get(uuid);
        float pitch = targetPitch;
        float roll = targetRoll;
        float yaw = targetYaw;
        if (previous != null) {
            double elapsedSeconds = Math.max(0.0,
                    Math.min(0.25, (now - previous.updatedAtNanos()) / 1_000_000_000.0));
            float alpha = (float) (1.0 - Math.exp(-elapsedSeconds * 18.0));
            pitch = previous.pitch()
                    + shortestAngleDelta(targetPitch - previous.pitch()) * alpha;
            roll = previous.roll()
                    + shortestAngleDelta(targetRoll - previous.roll()) * alpha;
            yaw = previous.yaw()
                    + shortestAngleDelta(targetYaw - previous.yaw()) * alpha;
        }
        renderPostures.put(uuid, new RenderPosture(pitch, roll, yaw, now));
        return new ZeroGravityTumble.Angles(pitch, roll, yaw);
    }

    private static float shortestAngleDelta(float delta) {
        return ZeroGravityTumble.wrapDegrees(delta);
    }

    public void removePlayer(UUID playerId) {
        lastClientSync.remove(playerId);
        releaseChunkAnchor(playerId);
        transit.remove(playerId);
        gravityCache.invalidate(playerId);
        mobPostures.remove(playerId);
        playerPoses.remove(playerId);
        orientationSynced.remove(playerId);
        elytraSynced.remove(playerId);
        renderPoses.remove(playerId);
        pathPlans.remove(playerId);
    }

    public void onDimensionChanged(ServerPlayer player) {
        releaseChunkAnchor(player.getUUID());
        transit.remove(player.getUUID());
        playerPoses.remove(player.getUUID());
        orientationSynced.remove(player.getUUID());
        elytraSynced.remove(player.getUUID());
        renderPoses.remove(player.getUUID());
    }

    public void onServerStopping() {
        releaseAllChunkAnchors();
        steeringPlans.clear();
        mobPostures.clear();
        playerPoses.clear();
        orientationSynced.clear();
        elytraSynced.clear();
        pathPlans.clear();
        dimensionKeys.clear();
        cachedWorldData = null;
        cachedDataServer = null;
        lastShuffleCountdownSecond = -1;
        clearClientSync();
    }

    public void clearClientSync() {
        clientGravity = Map.of();
        clientTerminalVelocity = 0.0;
        lastClientSync.clear();
        renderPostures.clear();
        renderPoses.clear();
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
        if (!(player.level() instanceof ServerLevel level)) {
            return GravitySyncPayload.EMPTY;
        }
        GravityConfig.Settings settings = GravityConfig.get();
        boolean active = isActive(level);
        boolean tumbling = settings.zeroGravityTumbling();
        boolean elytraRoll = settings.elytraRollEnabled();
        List<GravitySyncPayload.Entry> entries = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity.distanceToSqr(player) > SYNC_RADIUS_SQR) {
                continue;
            }
            GravityState state = active ? getEffectiveState(entity) : null;
            boolean living = entity instanceof LivingEntity;
            Double customGravity = state != null && !living && !entity.isNoGravity()
                    ? state.acceleration() : null;
            boolean noAirDrag = state != null && !living
                    && resolveDragMode(state, settings) == GravityOptions.DragMode.OFF;
            Double terminalOverride = state != null ? state.options().terminalVelocity() : null;
            boolean zeroGravity = !entity.isNoGravity() && state != null
                    && state.factor() == 0.0;
            UUID uuid = entity.getUUID();
            // A gliding client owns its attitude in any gravity. Keep streaming
            // that pose even when the world's gravity simulation is inactive;
            // the entry only carries orientation, never a gravity override.
            boolean trackedPose = entity instanceof Player
                    && orientationSynced.contains(uuid) && playerPoses.containsKey(uuid)
                    && ((tumbling && isPostureEligible((Player) entity))
                    || (elytraRoll && elytraSynced.contains(uuid)
                    && isPlayerElytraRollEligible((Player) entity)));
            boolean includeForLiving = living && (zeroGravity || trackedPose);
            if (customGravity == null && !noAirDrag && terminalOverride == null
                    && !includeForLiving) {
                continue;
            }
            Float postureYaw = null;
            Float posturePitch = null;
            Float postureRoll = null;
            Float postureYawRate = null;
            Float posturePitchRate = null;
            Float postureRollRate = null;
            GravitySyncPayload.Entry.Orientation orientation = null;
            if (entity instanceof Player && trackedPose) {
                ZeroGravityOrientation.Pose pose = playerPoses.get(uuid);
                if (pose != null) {
                    ZeroGravityTumble.Angles angles = ZeroGravityOrientation.euler(pose);
                    postureYaw = angles.yaw();
                    posturePitch = angles.pitch();
                    postureRoll = angles.roll();
                    postureYawRate = pose.wy();
                    posturePitchRate = pose.wx();
                    postureRollRate = pose.wz();
                    orientation = new GravitySyncPayload.Entry.Orientation(
                            pose.x(), pose.y(), pose.z(), pose.w(),
                            pose.wx(), pose.wy(), pose.wz());
                }
            } else if (zeroGravity && entity instanceof LivingEntity) {
                ZeroGravitySpin.State posture = mobPostures.get(uuid);
                if (posture != null) {
                    postureYaw = posture.yaw();
                    posturePitch = posture.pitch();
                    postureRoll = posture.roll();
                    postureYawRate = posture.yawRate();
                    posturePitchRate = posture.pitchRate();
                    postureRollRate = posture.rollRate();
                }
            }
            entries.add(new GravitySyncPayload.Entry(entity.getUUID(), customGravity != null,
                    customGravity == null ? 0.0 : customGravity, noAirDrag, terminalOverride,
                    zeroGravity, postureYaw, posturePitch, postureRoll,
                    postureYawRate, posturePitchRate, postureRollRate, orientation));
        }
        entries.sort(Comparator.comparing(GravitySyncPayload.Entry::entityId));
        return new GravitySyncPayload(entries, active ? settings.terminalVelocity() : 0.0);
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
                                 Double terminalVelocity, boolean zeroGravity,
                                 Float postureYaw, Float posturePitch, Float postureRoll,
                                 Float postureYawRate, Float posturePitchRate,
                                 Float postureRollRate, long syncedAtNanos,
                                 GravitySyncPayload.Entry.Orientation orientation) {
    }

    private record RenderPosture(float pitch, float roll, float yaw, long updatedAtNanos) {
    }

    private record RenderPose(float x, float y, float z, float w, long updatedAtNanos) {
    }

    private record PathPlan(Entity owner, UUID targetId, int createdAtTick,
                            List<ZeroGravityPathfinder.Cell> cells) {
    }

    private record Waypoint(double x, double y, double z) {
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
