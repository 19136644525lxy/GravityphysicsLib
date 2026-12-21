package github.yifei.gravityphysicslib.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import github.yifei.gravityphysicslib.api.GravityOptions;
import github.yifei.gravityphysicslib.api.GravityPresets;
import github.yifei.gravityphysicslib.api.GravityState;
import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.GravityOptionParser;
import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;

import java.util.Collection;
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
                .then(Commands.literal("default")
                        .then(defaultScope("global", true))
                        .then(defaultScope("dimension", false)))
                .then(Commands.literal("state")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.literal("preset")
                                        .then(Commands.argument("name", StringArgument.word())
                                                .executes(context -> applyPreset(context, 0, false))
                                                .then(Commands.literal("options")
                                                        .then(Commands.argument("options", StringArgument.word())
                                                                .executes(context -> applyPreset(context, 0, true))
                                                                .then(Commands.argument("priority", IntegerArgument.integer())
                                                                        .executes(context -> applyPreset(context,
                                                                                IntegerArgument.getInteger(context, "priority"), true)))))
                                                .then(Commands.argument("priority", IntegerArgument.integer())
                                                        .executes(context -> applyPreset(context,
                                                                IntegerArgument.getInteger(context, "priority"), false)))))
                                .then(Commands.literal("custom")
                                        .then(Commands.argument("factor", DoubleArgument.doubleArg(0.0, 40.0))
                                                .executes(context -> applyCustom(context, 0, false))
                                                .then(Commands.literal("options")
                                                        .then(Commands.argument("options", StringArgument.word())
                                                                .executes(context -> applyCustom(context, 0, true))
                                                                .then(Commands.argument("priority", IntegerArgument.integer())
                                                                        .executes(context -> applyCustom(context,
                                                                                IntegerArgument.getInteger(context, "priority"), true)))))
                                                .then(Commands.argument("priority", IntegerArgument.integer())
                                                        .executes(context -> applyCustom(context,
                                                                IntegerArgument.getInteger(context, "priority"), false)))))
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

    private static LiteralArgumentBuilder<CommandSourceStack> defaultScope(String scope, boolean global) {
        return Commands.literal(scope)
                .then(Commands.literal("preset")
                        .then(Commands.argument("name", StringArgument.word())
                                .executes(context -> applyPresetDefault(context, global, false))
                                .then(Commands.literal("options")
                                        .then(Commands.argument("options", StringArgument.word())
                                                .executes(context -> applyPresetDefault(context, global, true))))))
                .then(Commands.literal("custom")
                        .then(Commands.argument("factor", DoubleArgument.doubleArg(0.0, 40.0))
                                .executes(context -> applyCustomDefault(context, global, false))
                                .then(Commands.literal("options")
                                        .then(Commands.argument("options", StringArgument.word())
                                                .executes(context -> applyCustomDefault(context, global, true))))))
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
        source.sendSuccess(() -> Component.translatable(
                "gravityphysicslib.command.status",
                activeLabel(active),
                settings.defaultFactor(),
                describeDefault(global),
                describeDefault(dimension),
                dragModeLabel(settings.dragMode()),
                jumpModeLabel(settings.jumpMode()),
                fallDamageModeLabel(settings.fallDamageMode()),
                Component.translatable(settings.chunkSkipEnabled()
                        ? "gravityphysicslib.command.state.on"
                        : "gravityphysicslib.command.state.off")), false);
        return active ? 1 : 0;
    }

    private static int reload(CommandSourceStack source) {
        GravityManager.INSTANCE.reloadConfig(source.getServer());
        source.sendSuccess(() -> Component.translatable(
                "gravityphysicslib.command.reload.success"), true);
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
                settings.defaultFactor()), false);
        return active ? 1 : 0;
    }

    private static Component describeDefault(Optional<GravityState> state) {
        if (state.isPresent()) {
            GravityState value = state.get();
            return Component.translatable(
                    "gravityphysicslib.command.default.describe", value.id(), value.factor());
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
                                          boolean global, boolean withOptions) {
        double factor = DoubleArgument.getDouble(context, "factor");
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
                state.id(), state.factor()), true);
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
                                   int priority, boolean withOptions) {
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
        return apply(context, state, priority);
    }

    private static int applyCustom(CommandContext<CommandSourceStack> context,
                                   int priority, boolean withOptions) {
        double factor = DoubleArgument.getDouble(context, "factor");
        GravityOptions options = readOptions(context, withOptions);
        if (options == null) {
            return 0;
        }
        GravityState state = new GravityState("custom", factor, priority, options);
        return apply(context, state, priority);
    }

    private static GravityOptions readOptions(CommandContext<CommandSourceStack> context,
                                              boolean withOptions) {
        if (!withOptions) {
            return GravityOptions.INHERIT;
        }
        try {
            return GravityOptionParser.parse(StringArgument.getString(context, "options"));
        } catch (GravityOptionParser.ParseException exception) {
            context.getSource().sendFailure(Component.translatable(
                    "gravityphysicslib.command.options.invalid",
                    Component.translatable(exception.translationKey(), exception.args())));
            return null;
        } catch (IllegalArgumentException exception) {
            context.getSource().sendFailure(Component.translatable(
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
