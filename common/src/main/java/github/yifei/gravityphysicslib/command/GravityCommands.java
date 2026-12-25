package github.yifei.gravityphysicslib.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import github.yifei.gravityphysicslib.api.GravityOptions;
import github.yifei.gravityphysicslib.api.GravityPhysics;
import github.yifei.gravityphysicslib.api.GravityPresets;
import github.yifei.gravityphysicslib.api.GravityState;
import github.yifei.gravityphysicslib.api.GravityZone;
import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.GravityOptionParser;
import github.yifei.gravityphysicslib.internal.GravityManager;
import github.yifei.gravityphysicslib.internal.GravityShuffle;
import github.yifei.gravityphysicslib.internal.GravityShuffleMessages;
import github.yifei.gravityphysicslib.internal.GravityWorldData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** The /gravityphysicslib command tree. */
public final class GravityCommands {
    private static final PermissionCheck.Require ADMIN =
            new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);

    private GravityCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("gravityphysicslib")
                .requires(Commands.hasPermission(ADMIN))
                .then(enableLiteral("enable"))
                .then(enableLiteral("activate"))
                .then(Commands.literal("status")
                        .executes(context -> status(context.getSource())))
                .then(Commands.literal("query")
                        .executes(context -> query(context.getSource(), null))
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(GravityCommands::queryEntity)))
                .then(Commands.literal("reload")
                        .executes(context -> reload(context.getSource())))
                .then(shuffleCommand())
                .then(Commands.literal("default")
                        .then(defaultScope("global", true))
                        .then(defaultScope("dimension", false)))
                .then(Commands.literal("zone")
                        .then(Commands.literal("list")
                                .executes(context -> listZones(context.getSource())))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("zone", StringArgument.word())
                                        .suggests(zoneSuggestions())
                                        .executes(context -> removeZone(context))))
                        .then(Commands.literal("clear")
                                .executes(context -> clearZones(context.getSource())))
                        .then(Commands.literal("add")
                                .then(Commands.argument("zone", StringArgument.word())
                                        .then(Commands.argument("x", DoubleArgument.doubleArg())
                                                .then(Commands.argument("y", DoubleArgument.doubleArg())
                                                        .then(Commands.argument("z", DoubleArgument.doubleArg())
                                                                .then(Commands.argument("radius",
                                                                                DoubleArgument.doubleArg(0.01, 100000.0))
                                                                        .then(zonePresetNode())
                                                                        .then(zoneCustomNode()))))))))
                .then(Commands.literal("state")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.literal("preset")
                                        .then(Commands.argument("name", StringArgument.word())
                                                .suggests(presetSuggestions())
                                                .executes(context -> applyPreset(context, 0, null))
                                                .then(Commands.literal("options")
                                                        .then(Commands.argument("options", StringArgument.greedyString())
                                                                .executes(GravityCommands::applyPresetWithOptions)))
                                                .then(Commands.argument("priority", IntegerArgument.integer())
                                                        .executes(context -> applyPreset(context,
                                                                IntegerArgument.getInteger(context, "priority"), null)))))
                                .then(Commands.literal("custom")
                                        .then(Commands.argument("value", DoubleArgument.doubleArg(0.0,
                                                        GravityPhysics.MAX_FACTOR * GravityPhysics.REAL_GRAVITY))
                                                .executes(context -> applyCustom(context, 0, null, false))
                                                .then(Commands.literal("mps2")
                                                        .executes(context -> applyCustom(context, 0, null, true))
                                                        .then(optionNode(context -> applyCustomWithOptions(context, true)))
                                                        .then(Commands.argument("priority", IntegerArgument.integer())
                                                                .executes(context -> applyCustom(context,
                                                                        IntegerArgument.getInteger(context, "priority"),
                                                                        null, true))))
                                                .then(optionNode(context -> applyCustomWithOptions(context, false)))
                                                .then(Commands.argument("priority", IntegerArgument.integer())
                                                        .executes(context -> applyCustom(context,
                                                                IntegerArgument.getInteger(context, "priority"),
                                                                null, false)))))
                                .then(Commands.literal("clear")
                                        .executes(context -> clearAll(context))
                                        .then(Commands.argument("priority", IntegerArgument.integer())
                                                .executes(context -> clearOne(context,
                                                        IntegerArgument.getInteger(context, "priority"))))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> enableLiteral(String name) {
        return Commands.literal(name)
                .executes(context -> enableHint(context.getSource()))
                .then(Commands.literal("confirm")
                        .executes(context -> activate(context.getSource())));
    }

    /** Suggests every built-in and config-defined preset name, evaluated on demand on the server. */
    private static SuggestionProvider<CommandSourceStack> presetSuggestions() {
        return SuggestionProviders.serverOnly((server, context, builder) ->
                SuggestionContext.suggest(GravityPresets.all().keySet(), builder));
    }

    private static SuggestionProvider<CommandSourceStack> zoneSuggestions() {
        return SuggestionProviders.serverOnly((server, context, builder) ->
                SuggestionContext.suggest(
                        GravityManager.INSTANCE.getZones(context.getSource().level())
                                .stream().map(GravityZone::id).toList(), builder));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> optionNode(
            Command<CommandSourceStack> handler) {
        return Commands.literal("options")
                .then(Commands.argument("options", StringArgument.greedyString())
                        .executes(handler));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> zonePresetNode() {
        return Commands.literal("preset")
                .then(Commands.argument("name", StringArgument.word())
                        .suggests(presetSuggestions())
                        .executes(context -> addZonePreset(context, 0, null))
                        .then(optionNode(GravityCommands::addZonePresetWithOptions))
                        .then(Commands.argument("priority", IntegerArgument.integer())
                                .executes(context -> addZonePreset(context,
                                        IntegerArgument.getInteger(context, "priority"), null))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> zoneCustomNode() {
        return Commands.literal("custom")
                        .then(Commands.argument("value", DoubleArgument.doubleArg(0.0,
                                        GravityPhysics.MAX_FACTOR * GravityPhysics.REAL_GRAVITY))
                                .executes(context -> addZoneCustom(context, 0, null, false))
                                .then(Commands.literal("mps2")
                                        .executes(context -> addZoneCustom(context, 0, null, true))
                                        .then(optionNode(GravityCommands::addZoneCustomMps2WithOptions))
                                        .then(Commands.argument("priority", IntegerArgument.integer())
                                                .executes(context -> addZoneCustom(context,
                                                        IntegerArgument.getInteger(context, "priority"),
                                                        null, true))))
                                .then(optionNode(GravityCommands::addZoneCustomWithOptions))
                                .then(Commands.argument("priority", IntegerArgument.integer())
                                        .executes(context -> addZoneCustom(context,
                                                IntegerArgument.getInteger(context, "priority"),
                                                null, false))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> defaultScope(String scope, boolean global) {
        return Commands.literal(scope)
                .then(Commands.literal("preset")
                        .then(Commands.argument("name", StringArgument.word())
                                .suggests(presetSuggestions())
                                .executes(context -> applyPresetDefault(context, global, false))
                                .then(Commands.literal("options")
                                        .then(Commands.argument("options", StringArgument.greedyString())
                                                .executes(context -> applyPresetDefault(context, global, true))))))
                .then(Commands.literal("custom")
                        .then(Commands.argument("value", DoubleArgument.doubleArg(0.0,
                                        GravityPhysics.MAX_FACTOR * GravityPhysics.REAL_GRAVITY))
                                .executes(context -> applyCustomDefault(context, global, false, false))
                                .then(Commands.literal("mps2")
                                        .executes(context -> applyCustomDefault(context, global, false, true))
                                        .then(optionNode(context -> applyCustomDefault(context,
                                                global, true, true))))
                                .then(optionNode(context -> applyCustomDefault(context,
                                        global, true, false)))))
                .then(Commands.literal("clear")
                        .executes(context -> clearDefault(context, global)));
    }

    private static int enableHint(CommandSourceStack source) {
        if (GravityManager.INSTANCE.isActive(source.getLevel())) {
            source.sendSuccess(() -> Component.translatable(
                    "gravityphysicslib.command.enable.already_active"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(
                "gravityphysicslib.command.enable.hint"), false);
        return 0;
    }

    private static int activate(CommandSourceStack source) {
        boolean changed = GravityManager.INSTANCE.activate(source.getLevel());
        source.sendSuccess(() -> Component.translatable(changed
                ? "gravityphysicslib.command.enable.activated"
                : "gravityphysicslib.command.enable.already_enabled"), true);
        return changed ? 1 : 0;
    }

    private static int status(CommandSourceStack source) {
        boolean active = GravityManager.INSTANCE.isActive(source.getLevel());
        GravityConfig.Settings settings = GravityConfig.get();
        Optional<GravityState> global = GravityManager.INSTANCE.getGlobalDefault(source.getLevel());
        Optional<GravityState> dimension = GravityManager.INSTANCE.getDimensionDefault(source.getLevel());
        int zones = GravityManager.INSTANCE.getZones(source.getLevel()).size();
        source.sendSuccess(() -> Component.translatable(
                "gravityphysicslib.command.status",
                activeLabel(active),
                settings.defaultFactor(),
                GravityPhysics.metersPerSecondSquaredForFactor(settings.defaultFactor()),
                describeDefault(global),
                describeDefault(dimension),
                dragModeLabel(settings.dragMode()),
                jumpModeLabel(settings.jumpMode()),
                fallDamageModeLabel(settings.fallDamageMode()),
                Component.translatable(settings.chunkSkipEnabled()
                        ? "gravityphysicslib.command.state.on"
                        : "gravityphysicslib.command.state.off"),
                settings.terminalVelocity(),
                zones), false);
        return active ? 1 : 0;
    }

    private static int reload(CommandSourceStack source) {
        GravityManager.INSTANCE.reloadConfig(source.getServer());
        source.sendSuccess(() -> Component.translatable(
                "gravityphysicslib.command.reload.success"), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> shuffleCommand() {
        return Commands.literal("shuffle")
                .then(Commands.literal("start")
                        .executes(context -> shuffleStart(context,
                                GravityShuffle.DEFAULT_INTERVAL_SECONDS))
                        .then(Commands.argument("seconds",
                                        IntegerArgument.integer(GravityShuffle.MIN_INTERVAL_SECONDS,
                                                GravityShuffle.MAX_INTERVAL_SECONDS))
                                .executes(context -> shuffleStart(context,
                                        IntegerArgument.getInteger(context, "seconds")))))
                .then(Commands.literal("pause")
                        .executes(GravityCommands::shufflePause))
                .then(Commands.literal("resume")
                        .executes(GravityCommands::shuffleResume))
                .then(Commands.literal("stop")
                        .executes(GravityCommands::shuffleStop))
                .then(Commands.literal("status")
                        .executes(GravityCommands::shuffleStatus))
                .then(shuffleIntervalLiteral("interval"))
                .then(shuffleIntervalLiteral("time"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> shuffleIntervalLiteral(String name) {
        return Commands.literal(name)
                .then(Commands.argument("seconds",
                                IntegerArgument.integer(GravityShuffle.MIN_INTERVAL_SECONDS,
                                        GravityShuffle.MAX_INTERVAL_SECONDS))
                        .executes(context -> shuffleInterval(context,
                                IntegerArgument.getInteger(context, "seconds"))));
    }

    private static boolean shuffleEnabled(CommandSourceStack source) {
        if (GravityManager.INSTANCE.isActive(source.getServer())) {
            return true;
        }
        source.sendSuccess(GravityShuffleMessages::notActive, false);
        return false;
    }

    private static void broadcastShuffle(CommandSourceStack source, Component message) {
        GravityShuffleMessages.broadcastToAll(source.getServer(), message);
        if (!source.isPlayer()) {
            source.sendSuccess(() -> message, false);
        }
    }

    private static int shuffleStart(CommandContext<CommandSourceStack> context, int seconds) {
        CommandSourceStack source = context.getSource();
        if (!shuffleEnabled(source)) {
            return 0;
        }
        GravityWorldData.ShuffleData current =
                GravityManager.INSTANCE.getShuffleState(source.getServer());
        if (current.running()) {
            source.sendSuccess(() -> GravityShuffleMessages.alreadyRunning(
                    current.currentPreset(),
                    GravityShuffle.remainingSeconds(current.ticksRemaining()),
                    current.paused()), false);
            return 0;
        }
        int interval = GravityShuffle.clampInterval(seconds);
        GravityState selected = GravityManager.INSTANCE.startShuffle(source.getServer(), interval);
        if (selected == null) {
            source.sendSuccess(GravityShuffleMessages::noPresets, false);
            return 0;
        }
        broadcastShuffle(source, GravityShuffleMessages.started(selected, interval));
        GravityShuffleMessages.broadcastPresetTitle(source.getServer(), selected.id());
        return 1;
    }

    private static int shufflePause(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!shuffleEnabled(source)) {
            return 0;
        }
        GravityWorldData.ShuffleData state =
                GravityManager.INSTANCE.getShuffleState(source.getServer());
        if (!state.running()) {
            source.sendSuccess(GravityShuffleMessages::notRunning, false);
            return 0;
        }
        if (!GravityManager.INSTANCE.pauseShuffle(source.getServer())) {
            source.sendSuccess(GravityShuffleMessages::alreadyPaused, false);
            return 0;
        }
        int remaining = GravityShuffle.remainingSeconds(state.ticksRemaining());
        broadcastShuffle(source,
                GravityShuffleMessages.paused(state.currentPreset(), remaining));
        return 1;
    }

    private static int shuffleResume(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!shuffleEnabled(source)) {
            return 0;
        }
        GravityWorldData.ShuffleData state =
                GravityManager.INSTANCE.getShuffleState(source.getServer());
        if (!state.running()) {
            source.sendSuccess(GravityShuffleMessages::notRunning, false);
            return 0;
        }
        if (!GravityManager.INSTANCE.resumeShuffle(source.getServer())) {
            source.sendSuccess(GravityShuffleMessages::notPaused, false);
            return 0;
        }
        int remaining = GravityShuffle.remainingSeconds(state.ticksRemaining());
        broadcastShuffle(source,
                GravityShuffleMessages.resumed(state.currentPreset(), remaining));
        return 1;
    }

    private static int shuffleStop(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!shuffleEnabled(source)) {
            return 0;
        }
        if (!GravityManager.INSTANCE.stopShuffle(source.getServer())) {
            source.sendSuccess(GravityShuffleMessages::notRunning, false);
            return 0;
        }
        broadcastShuffle(source, GravityShuffleMessages.stopped());
        return 1;
    }

    private static int shuffleStatus(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!shuffleEnabled(source)) {
            return 0;
        }
        GravityWorldData.ShuffleData state =
                GravityManager.INSTANCE.getShuffleState(source.getServer());
        if (!state.running()) {
            source.sendSuccess(GravityShuffleMessages::statusStopped, false);
            return 0;
        }
        int remaining = GravityShuffle.remainingSeconds(state.ticksRemaining());
        Component message = state.paused()
                ? GravityShuffleMessages.statusPaused(state.currentPreset(),
                        state.intervalSeconds(), remaining)
                : GravityShuffleMessages.statusRunning(state.currentPreset(),
                        state.intervalSeconds(), remaining);
        source.sendSuccess(() -> message, false);
        return 1;
    }

    private static int shuffleInterval(CommandContext<CommandSourceStack> context, int seconds) {
        CommandSourceStack source = context.getSource();
        if (!shuffleEnabled(source)) {
            return 0;
        }
        GravityWorldData.ShuffleData state =
                GravityManager.INSTANCE.getShuffleState(source.getServer());
        if (!state.running()) {
            source.sendSuccess(GravityShuffleMessages::notRunning, false);
            return 0;
        }
        int interval = GravityShuffle.clampInterval(seconds);
        if (state.intervalSeconds() == interval) {
            source.sendSuccess(() -> GravityShuffleMessages.intervalUnchanged(interval), false);
            return 0;
        }
        if (!GravityManager.INSTANCE.setShuffleInterval(source.getServer(), interval)) {
            source.sendSuccess(GravityShuffleMessages::notRunning, false);
            return 0;
        }
        int remaining = GravityShuffle.remainingSeconds(
                GravityManager.INSTANCE.getShuffleState(source.getServer()).ticksRemaining());
        Component message = state.paused()
                ? GravityShuffleMessages.intervalChangedPaused(interval, remaining)
                : GravityShuffleMessages.intervalChanged(interval, remaining);
        broadcastShuffle(source, message);
        return 1;
    }

    private static int queryEntity(CommandContext<CommandSourceStack> context) {
        Entity entity;
        try {
            entity = EntityArgument.getEntity(context, "target");
        } catch (CommandSyntaxException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
        return query(context.getSource(), entity);
    }

    private static int query(CommandSourceStack source, Entity entity) {
        if (entity != null) {
            GravityState state = GravityManager.INSTANCE.getEffectiveState(entity);
            boolean active = GravityManager.INSTANCE.isActive(source.getLevel());
            source.sendSuccess(() -> Component.translatable(
                    "gravityphysicslib.command.query.entity",
                    entity.getName(),
                    state.id(),
                    state.factor(),
                    state.acceleration(),
                    state.metersPerSecondSquared(),
                    GravityManager.INSTANCE.getEffectiveTerminalVelocity(entity),
                    state.priority(),
                    activeLabel(active)), false);
            return 1;
        }
        boolean active = GravityManager.INSTANCE.isActive(source.getLevel());
        GravityConfig.Settings settings = GravityConfig.get();
        Optional<GravityState> global = GravityManager.INSTANCE.getGlobalDefault(source.getLevel());
        Optional<GravityState> dimension = GravityManager.INSTANCE.getDimensionDefault(source.getLevel());
        source.sendSuccess(() -> Component.translatable(
                "gravityphysicslib.command.query.global",
                activeLabel(active),
                describeDefault(global),
                source.getLevel().dimension().identifier().toString(),
                describeDefault(dimension),
                settings.defaultFactor(),
                GravityPhysics.metersPerSecondSquaredForFactor(settings.defaultFactor()),
                settings.terminalVelocity(),
                GravityManager.INSTANCE.getZones(source.getLevel()).size()), false);
        return active ? 1 : 0;
    }

    private static Component describeDefault(Optional<GravityState> state) {
        if (state.isPresent()) {
            GravityState value = state.get();
            return Component.translatable(
                    "gravityphysicslib.command.default.describe",
                    value.id(), value.factor(), value.metersPerSecondSquared());
        }
        return Component.translatable("gravityphysicslib.command.default.unset");
    }

    private static int applyPresetDefault(CommandContext<CommandSourceStack> context,
                                          boolean global, boolean withOptions) {
        String name = StringArgument.getString(context, "name");
        GravityState state = GravityPresets.byId(name).orElse(null);
        if (state == null) {
            context.getSource().sendFailure(Component.translatable(
                    "gravityphysicslib.command.preset.unknown",
                    name, String.join(", ", GravityPresets.all().keySet())));
            return 0;
        }
        GravityOptions options = readOptions(context, withOptions);
        if (options == null) {
            return 0;
        }
        if (withOptions) {
            state = state.withOptions(options);
        }
        return applyDefault(context, global, state);
    }

    private static int applyCustomDefault(CommandContext<CommandSourceStack> context,
                                          boolean global, boolean withOptions, boolean mps2) {
        Double factor = readFactor(context, mps2);
        if (factor == null) {
            return 0;
        }
        GravityOptions options = readOptions(context, withOptions);
        if (options == null) {
            return 0;
        }
        return applyDefault(context, global, new GravityState("custom", factor, 0, options));
    }

    private static int applyDefault(CommandContext<CommandSourceStack> context, boolean global, GravityState state) {
        CommandSourceStack source = context.getSource();
        if (global) {
            GravityManager.INSTANCE.setGlobalDefault(source.getLevel(), state);
        } else {
            GravityManager.INSTANCE.setDimensionDefault(source.getLevel(), state);
        }
        source.sendSuccess(() -> Component.translatable(global
                ? "gravityphysicslib.command.default.set.global"
                : "gravityphysicslib.command.default.set.dimension",
                state.id(), state.factor(), state.metersPerSecondSquared()), true);
        return 1;
    }

    private static int clearDefault(CommandContext<CommandSourceStack> context, boolean global) {
        CommandSourceStack source = context.getSource();
        if (global) {
            GravityManager.INSTANCE.clearGlobalDefault(source.getLevel());
        } else {
            GravityManager.INSTANCE.clearDimensionDefault(source.getLevel());
        }
        source.sendSuccess(() -> Component.translatable(global
                ? "gravityphysicslib.command.default.clear.global"
                : "gravityphysicslib.command.default.clear.dimension"), true);
        return 1;
    }

    private static int applyPreset(CommandContext<CommandSourceStack> context,
                                   int priority, GravityOptions options) {
        String name = StringArgument.getString(context, "name");
        GravityState state = GravityPresets.byId(name).orElse(null);
        if (state == null) {
            context.getSource().sendFailure(Component.translatable(
                    "gravityphysicslib.command.preset.unknown",
                    name, String.join(", ", GravityPresets.all().keySet())));
            return 0;
        }
        if (options != null) {
            state = state.withOptions(options);
        }
        return apply(context, state, priority);
    }

    private static int applyPresetWithOptions(CommandContext<CommandSourceStack> context) {
        SplitOptions split = splitOptionsAndPriority(StringArgument.getString(context, "options"));
        GravityOptions options = parseOptions(context.getSource(), split.options());
        if (options == null) {
            return 0;
        }
        return applyPreset(context, split.priority(), options);
    }

    private static int applyCustom(CommandContext<CommandSourceStack> context,
                                   int priority, GravityOptions options, boolean mps2) {
        Double factor = readFactor(context, mps2);
        if (factor == null) {
            return 0;
        }
        GravityState state = new GravityState("custom", factor, priority,
                options == null ? GravityOptions.INHERIT : options);
        return apply(context, state, priority);
    }

    private static int applyCustomWithOptions(CommandContext<CommandSourceStack> context,
                                              boolean mps2) {
        SplitOptions split = splitOptionsAndPriority(StringArgument.getString(context, "options"));
        GravityOptions options = parseOptions(context.getSource(), split.options());
        if (options == null) {
            return 0;
        }
        return applyCustom(context, split.priority(), options, mps2);
    }

    private static Double readFactor(CommandContext<CommandSourceStack> context, boolean mps2) {
        double value = DoubleArgument.getDouble(context, "value");
        if (!mps2) {
            if (!Double.isFinite(value) || value > GravityPhysics.MAX_FACTOR) {
                context.getSource().sendFailure(Component.translatable(
                        "gravityphysicslib.command.factor.too_large",
                        value, GravityPhysics.MAX_FACTOR,
                        GravityPhysics.MAX_FACTOR * GravityPhysics.REAL_GRAVITY));
                return null;
            }
            return value;
        }
        double factor = GravityPhysics.factorForMetersPerSecondSquared(value);
        if (!Double.isFinite(factor) || factor > GravityPhysics.MAX_FACTOR + 1.0E-9) {
            context.getSource().sendFailure(Component.translatable(
                    "gravityphysicslib.command.factor.too_large",
                    value, GravityPhysics.MAX_FACTOR,
                    GravityPhysics.MAX_FACTOR * GravityPhysics.REAL_GRAVITY));
            return null;
        }
        return Math.min(factor, GravityPhysics.MAX_FACTOR);
    }

    private record SplitOptions(String options, int priority) {
    }

    /**
     * Options are parsed as a greedy string so that '=' and ',' (which Brigadier's
     * word argument rejects) work. A trailing integer token is treated as the priority.
     */
    private static SplitOptions splitOptionsAndPriority(String raw) {
        String trimmed = raw.trim();
        int split = -1;
        for (int i = trimmed.length() - 1; i >= 0; i--) {
            if (Character.isWhitespace(trimmed.charAt(i))) {
                split = i;
                break;
            }
        }
        if (split > 0) {
            String tail = trimmed.substring(split + 1);
            try {
                return new SplitOptions(trimmed.substring(0, split).trim(), Integer.parseInt(tail));
            } catch (NumberFormatException ignored) {
                // Not a priority; let the options parser report the full text.
            }
        }
        return new SplitOptions(trimmed, 0);
    }

    private static GravityOptions readOptions(CommandContext<CommandSourceStack> context,
                                              boolean withOptions) {
        if (!withOptions) {
            return GravityOptions.INHERIT;
        }
        return parseOptions(context.getSource(), StringArgument.getString(context, "options"));
    }

    private static GravityOptions parseOptions(CommandSourceStack source, String text) {
        try {
            return GravityOptionParser.parse(text);
        } catch (GravityOptionParser.ParseException exception) {
            source.sendFailure(Component.translatable(
                    "gravityphysicslib.command.options.invalid",
                    Component.translatable(exception.translationKey(), exception.args())));
            return null;
        } catch (IllegalArgumentException exception) {
            source.sendFailure(Component.translatable(
                    "gravityphysicslib.command.options.invalid", exception.getMessage()));
            return null;
        }
    }

    private static int apply(CommandContext<CommandSourceStack> context, GravityState state, int priority) {
        Collection<? extends Entity> entities;
        try {
            entities = EntityArgument.getEntities(context, "targets");
        } catch (CommandSyntaxException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
        for (Entity entity : entities) {
            GravityManager.INSTANCE.setEntityState(entity, state, priority);
        }
        context.getSource().sendSuccess(() -> Component.translatable(
                "gravityphysicslib.command.state.applied",
                entities.size(), state.id(), state.factor(), priority), true);
        context.getSource().sendSuccess(() -> Component.translatable(
                "gravityphysicslib.command.state.hint"), false);
        return entities.size();
    }

    private static int clearAll(CommandContext<CommandSourceStack> context) {
        try {
            Collection<? extends Entity> entities = EntityArgument.getEntities(context, "targets");
            for (Entity entity : entities) {
                GravityManager.INSTANCE.clearEntityStates(entity);
            }
            context.getSource().sendSuccess(() -> Component.translatable(
                    "gravityphysicslib.command.clear.all", entities.size()), true);
            return entities.size();
        } catch (CommandSyntaxException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
    }

    private static int clearOne(CommandContext<CommandSourceStack> context, int priority) {
        try {
            Collection<? extends Entity> entities = EntityArgument.getEntities(context, "targets");
            for (Entity entity : entities) {
                GravityManager.INSTANCE.clearEntityState(entity, priority);
            }
            context.getSource().sendSuccess(() -> Component.translatable(
                    "gravityphysicslib.command.clear.one", entities.size(), priority), true);
            return entities.size();
        } catch (CommandSyntaxException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
    }

    private static int addZonePreset(CommandContext<CommandSourceStack> context,
                                     int priority, GravityOptions options) {
        CommandSourceStack source = context.getSource();
        String name = StringArgument.getString(context, "name");
        GravityState state = GravityPresets.byId(name).orElse(null);
        if (state == null) {
            source.sendFailure(Component.translatable(
                    "gravityphysicslib.command.preset.unknown",
                    name, String.join(", ", GravityPresets.all().keySet())));
            return 0;
        }
        if (options != null) {
            state = state.withOptions(options);
        }
        return addZone(context, state.withPriority(priority));
    }

    private static int addZonePresetWithOptions(CommandContext<CommandSourceStack> context) {
        SplitOptions split = splitOptionsAndPriority(StringArgument.getString(context, "options"));
        GravityOptions options = parseOptions(context.getSource(), split.options());
        return options == null ? 0 : addZonePreset(context, split.priority(), options);
    }

    private static int addZoneCustom(CommandContext<CommandSourceStack> context,
                                     int priority, GravityOptions options, boolean mps2) {
        Double factor = readFactor(context, mps2);
        if (factor == null) {
            return 0;
        }
        GravityState state = new GravityState("custom", factor, priority,
                options == null ? GravityOptions.INHERIT : options);
        return addZone(context, state);
    }

    private static int addZoneCustomWithOptions(CommandContext<CommandSourceStack> context) {
        SplitOptions split = splitOptionsAndPriority(StringArgument.getString(context, "options"));
        GravityOptions options = parseOptions(context.getSource(), split.options());
        return options == null ? 0 : addZoneCustom(context, split.priority(), options, false);
    }

    private static int addZoneCustomMps2WithOptions(CommandContext<CommandSourceStack> context) {
        SplitOptions split = splitOptionsAndPriority(StringArgument.getString(context, "options"));
        GravityOptions options = parseOptions(context.getSource(), split.options());
        return options == null ? 0 : addZoneCustom(context, split.priority(), options, true);
    }

    private static int addZone(CommandContext<CommandSourceStack> context, GravityState state) {
        CommandSourceStack source = context.getSource();
        String id = StringArgument.getString(context, "zone").trim();
        double x = DoubleArgument.getDouble(context, "x");
        double y = DoubleArgument.getDouble(context, "y");
        double z = DoubleArgument.getDouble(context, "z");
        double radius = DoubleArgument.getDouble(context, "radius");
        try {
            GravityZone zone = new GravityZone(id, x, y, z, radius, state);
            GravityManager.INSTANCE.setZone(source.getLevel(), zone);
            source.sendSuccess(() -> Component.translatable(
                    "gravityphysicslib.command.zone.added",
                    zone.id(), zone.x(), zone.y(), zone.z(), zone.radius(),
                    state.id(), state.factor(), state.metersPerSecondSquared(),
                    state.priority()), true);
            return 1;
        } catch (IllegalArgumentException exception) {
            source.sendFailure(Component.translatable(
                    "gravityphysicslib.command.zone.invalid", exception.getMessage()));
            return 0;
        }
    }

    private static int removeZone(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String id = StringArgument.getString(context, "zone").trim();
        if (GravityManager.INSTANCE.removeZone(source.getLevel(), id)) {
            source.sendSuccess(() -> Component.translatable(
                    "gravityphysicslib.command.zone.removed", id), true);
            return 1;
        }
        source.sendFailure(Component.translatable(
                "gravityphysicslib.command.zone.not_found", id));
        return 0;
    }

    private static int listZones(CommandSourceStack source) {
        List<GravityZone> zones = GravityManager.INSTANCE.getZones(source.getLevel());
        if (zones.isEmpty()) {
            source.sendSuccess(() -> Component.translatable(
                    "gravityphysicslib.command.zone.list.empty"), false);
            return 0;
        }
        for (GravityZone zone : zones) {
            GravityState state = zone.state();
            source.sendSuccess(() -> Component.translatable(
                    "gravityphysicslib.command.zone.list.entry",
                    zone.id(), zone.x(), zone.y(), zone.z(), zone.radius(),
                    state.id(), state.factor(), state.metersPerSecondSquared(),
                    state.priority()), false);
        }
        return zones.size();
    }

    private static int clearZones(CommandSourceStack source) {
        int count = GravityManager.INSTANCE.getZones(source.getLevel()).size();
        GravityManager.INSTANCE.clearZones(source.getLevel());
        source.sendSuccess(() -> Component.translatable(
                "gravityphysicslib.command.zone.cleared", count), true);
        return count;
    }

    private static Component activeLabel(boolean active) {
        return Component.translatable(active
                ? "gravityphysicslib.command.state.active"
                : "gravityphysicslib.command.state.inactive");
    }

    private static Component dragModeLabel(GravityConfig.DragMode mode) {
        return Component.translatable(switch (mode) {
            case OFF -> "gravityphysicslib.mode.drag.off";
            case VANILLA -> "gravityphysicslib.mode.drag.vanilla";
        });
    }

    private static Component jumpModeLabel(GravityConfig.JumpMode mode) {
        return Component.translatable(switch (mode) {
            case REALISTIC -> "gravityphysicslib.mode.jump.realistic";
            case CONSTANT_HEIGHT -> "gravityphysicslib.mode.jump.constant_height";
        });
    }

    private static Component fallDamageModeLabel(GravityConfig.FallDamageMode mode) {
        return Component.translatable(switch (mode) {
            case CALIBRATED -> "gravityphysicslib.mode.fall.calibrated";
            case VANILLA -> "gravityphysicslib.mode.fall.vanilla";
        });
    }
}
