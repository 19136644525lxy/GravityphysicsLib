package github.yifei.gravityphysicslib;

import dev.architectury.event.events.common.CommandRegistrationEvent;
import dev.architectury.event.events.common.EntityEvent;
import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.platform.Platform;
import dev.architectury.event.EventResult;
import github.yifei.gravityphysicslib.command.GravityCommands;
import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.GravityManager;
import github.yifei.gravityphysicslib.network.GravityNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.BooleanSupplier;

/** Common initializer shared by the Fabric and NeoForge entrypoints. */
public final class GravityPhysicsLib {
    public static final String MOD_ID = "gravityphysicslib";
    public static final String NAME = "GravityPhysicsLib";
    public static final String CHINESE_NAME = "重力物理库";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static volatile BooleanSupplier dependencyProbe = () -> false;

    private GravityPhysicsLib() {
    }

    public static void init(BooleanSupplier probe) {
        dependencyProbe = probe == null ? () -> false : probe;
        GravityConfig.load(Platform.getConfigFolder());
        GravityNetwork.register();
        CommandRegistrationEvent.EVENT.register((dispatcher, context, selection) ->
                GravityCommands.register(dispatcher));
        LifecycleEvent.SERVER_STARTED.register(server ->
                GravityManager.INSTANCE.onServerStarted(server));
        LifecycleEvent.SERVER_STOPPING.register(server ->
                GravityManager.INSTANCE.onServerStopping());
        EntityEvent.ADD.register((entity, level) -> {
            if (level instanceof ServerLevel) {
                GravityManager.INSTANCE.onEntityAdded(entity);
            }
            return EventResult.pass();
        });
        TickEvent.SERVER_POST.register(server ->
                GravityManager.INSTANCE.onServerTick(server));
        PlayerEvent.PLAYER_JOIN.register(GravityPhysicsLib::scheduleClientSync);
        PlayerEvent.PLAYER_RESPAWN.register((player, conquered, reason) ->
                scheduleClientSync(player));
        PlayerEvent.CHANGE_DIMENSION.register((player, from, to) -> {
            GravityManager.INSTANCE.onDimensionChanged(player);
            scheduleClientSync(player);
        });
        PlayerEvent.PLAYER_QUIT.register(player ->
                GravityManager.INSTANCE.removePlayer(player.getUUID()));
        LOGGER.info("{} ({}) common initialized", NAME, CHINESE_NAME);
    }

    private static void scheduleClientSync(ServerPlayer player) {
        GravityManager.INSTANCE.onEntityAdded(player);
        MinecraftServer server = player.level().getServer();
        if (server != null) {
            server.execute(() -> GravityManager.INSTANCE.syncPlayer(player, true));
        }
    }

    public static boolean hasRequiredDependency() {
        try {
            return dependencyProbe.getAsBoolean();
        } catch (RuntimeException exception) {
            LOGGER.warn("Could not inspect mod dependencies", exception);
            return false;
        }
    }
}
