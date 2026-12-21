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
            source.sendSuccess(() -> Component.literal("此存档已经启用现实重力（不可关闭）。"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.literal(
                "启用现实重力后，此存档将无法关闭现实重力模式。请执行 /gravityphysicslib enable confirm 确认。"), false);
        return 0;
    }

    private static int activate(CommandSourceStack source) {
        boolean changed = GravityManager.INSTANCE.activate(source.getLevel());
        source.sendSuccess(() -> Component.literal(changed
                ? "现实重力已在此存档启用（不可关闭）。"
                : "此存档已经启用现实重力。"), true);
        return changed ? 1 : 0;
    }

    private static int status(CommandSourceStack source) {
        boolean active = GravityManager.INSTANCE.isActive(source.getLevel());
        GravityConfig.Settings settings = GravityConfig.get();
        Optional<GravityState> global = GravityManager.INSTANCE.getGlobalDefault(source.getLevel());
        Optional<GravityState> dimension = GravityManager.INSTANCE.getDimensionDefault(source.getLevel());
        source.sendSuccess(() -> Component.literal(
                "GravityPhysicsLib 状态：" + (active ? "已启用" : "未启用")
                        + "；默认重力系数=" + settings.defaultFactor()
                        + "；全局默认=" + describeDefault(global)
                        + "；当前维度默认=" + describeDefault(dimension)
                        + "；空气阻力=" + settings.dragMode()
                        + "；跳跃=" + settings.jumpMode()
                        + "；摔落伤害=" + settings.fallDamageMode()
                        + "；高速区块跳过=" + (settings.chunkSkipEnabled() ? "开" : "关")), false);
        return active ? 1 : 0;
    }

    private static int reload(CommandSourceStack source) {
        GravityManager.INSTANCE.reloadConfig(source.getServer());
        source.sendSuccess(() -> Component.literal("重力配置已重新加载。"), true);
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
            source.sendSuccess(() -> Component.literal(
                    "实体 " + entity.getName().getString() + " 的有效重力：" + state.id()
                            + "（系数=" + state.factor()
                            + "，加速度=" + state.acceleration() + " 格/tick²"
                            + "，优先级=" + state.priority()
                            + "；当前存档" + (active ? "已启用" : "未启用") + "）"), false);
            return 1;
        }
        boolean active = GravityManager.INSTANCE.isActive(source.getLevel());
        GravityConfig.Settings settings = GravityConfig.get();
        Optional<GravityState> global = GravityManager.INSTANCE.getGlobalDefault(source.getLevel());
        Optional<GravityState> dimension = GravityManager.INSTANCE.getDimensionDefault(source.getLevel());
        source.sendSuccess(() -> Component.literal(
                "GravityPhysicsLib：" + (active ? "已启用" : "未启用")
                        + "；全局默认=" + describeDefault(global)
                        + "；当前维度 " + source.getLevel().dimension().identifier()
                        + " 默认=" + describeDefault(dimension)
                        + "；配置回退系数=" + settings.defaultFactor()), false);
        return active ? 1 : 0;
    }

    private static String describeDefault(Optional<GravityState> state) {
        return state.map(value -> value.id() + "（系数 " + value.factor() + "）")
                .orElse("未设置（回退）");
    }

    private static int applyPresetDefault(CommandContext<CommandSourceStack> context,
                                          boolean global, boolean withOptions) {
        String name = StringArgument.getString(context, "name");
        GravityState state = GravityPresets.byId(name).orElse(null);
        if (state == null) {
            context.getSource().sendFailure(Component.literal(
                    "未知预设：" + name + "。可用：" + String.join(", ", GravityPresets.all().keySet())));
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
        source.sendSuccess(() -> Component.literal(
                (global ? "已设置全局默认重力：" : "已设置当前维度默认重力：")
                        + state.id() + "（系数 " + state.factor() + "）。"), true);
        return 1;
    }

    private static int clearDefault(CommandContext<CommandSourceStack> context, boolean global) {
        CommandSourceStack source = context.getSource();
        if (global) {
            GravityManager.INSTANCE.clearGlobalDefault(source.getLevel());
        } else {
            GravityManager.INSTANCE.clearDimensionDefault(source.getLevel());
        }
        source.sendSuccess(() -> Component.literal(global
                ? "已清除全局默认重力。"
                : "已清除当前维度的默认重力。"), true);
        return 1;
    }

    private static int applyPreset(CommandContext<CommandSourceStack> context,
                                   int priority, boolean withOptions) {
        String name = StringArgument.getString(context, "name");
        GravityState state = GravityPresets.byId(name).orElse(null);
        if (state == null) {
            context.getSource().sendFailure(Component.literal(
                    "未知预设：" + name + "。可用：" + String.join(", ", GravityPresets.all().keySet())));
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
        } catch (IllegalArgumentException exception) {
            context.getSource().sendFailure(Component.literal("无效的重力选项：" + exception.getMessage()));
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
        context.getSource().sendSuccess(() -> Component.literal(
                "已对 " + entities.size() + " 个实体应用重力状态 " + state.id()
                        + "（系数 " + state.factor() + "，优先级 " + priority + "）。"), true);
        context.getSource().sendSuccess(() -> Component.literal(
                "提示：实体级状态只作用于当前选中的实体；之后新生成的实体（包括新掉落物）请用 "
                        + "/gravityphysicslib default global|dimension 设置默认重力。"), false);
        return entities.size();
    }

    private static int clearAll(CommandContext<CommandSourceStack> context) {
        try {
            Collection<? extends Entity> entities = EntityArgument.getEntities(context, "targets");
            for (Entity entity : entities) {
                GravityManager.INSTANCE.clearEntityStates(entity);
            }
            context.getSource().sendSuccess(() -> Component.literal(
                    "已清除 " + entities.size() + " 个实体的全部自定义重力状态。"), true);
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
            context.getSource().sendSuccess(() -> Component.literal(
                    "已清除 " + entities.size() + " 个实体优先级 " + priority + " 的重力状态。"), true);
            return entities.size();
        } catch (CommandSyntaxException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
    }
}
