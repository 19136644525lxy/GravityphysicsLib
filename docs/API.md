# GravityPhysicsLib API 使用说明

版本：0.1.0-alpha（API_VERSION `0.1`）。仅在服务端逻辑中调用；客户端获取的状态不是权威值。

## 1. 接入

将对应加载器的 `GravityPhysicsLib-MC26.4-<Platform>-0.1.0-alpha.jar` 作为 `compileOnly` 依赖加入你的模组工程；运行时把 GravityPhysicsLib 作为必需或可选前置。加载器元数据中模组 ID 为 `gravityphysicslib`，Java 包为 `github.yifei.gravityphysicslib`。

当前未发布到公共 Maven；请用本地文件依赖，或等待发布后使用正式坐标。

## 2. 读取与设置实体重力

```java
import github.yifei.gravityphysicslib.api.GravityPhysicsLibApi;
import github.yifei.gravityphysicslib.api.GravityPresets;
import github.yifei.gravityphysicslib.api.GravityService;
import github.yifei.gravityphysicslib.api.GravityState;
import net.minecraft.world.entity.Entity;

GravityService gravity = GravityPhysicsLibApi.service();

// 必须在服务端线程调用；客户端返回 VANILLA 占位状态。
if (gravity.isActive(entity.level())) {
    GravityState current = gravity.getEffectiveState(entity);
    // 给实体施加 30 秒月球重力，优先级 10。
    gravity.setEntityState(entity, GravityPresets.MOON, 10, 20 * 30);
}
```

要点：

- `gravity.setEntityState(entity, state, priority)` 永久生效，`setEntityState(entity, state, priority, durationTicks)` 使用服务端 tick 计数，`durationTicks <= 0` 表示永久。
- `clearEntityState(entity, priority)` 清除指定优先级；`clearEntityStates(entity)` 清除实体的全部覆盖。
- `state.priority()` 用于比较优先级：数值较大的覆盖较低者；同优先级时，实体状态覆盖默认层。手动传入 `state.withPriority(n)` 或使用带 `priority` 参数的方法。
- `GravityState` 的 `factor` 为相对地球重力的倍数，范围 `[0, 40]`；`factor 1.0 = 9.81 m/s² = 0.024525 blocks/tick²`。`GravityState.custom(factor)` 生成 id 为 `custom`、优先级 0 的状态。
- 内置预设：`VANILLA`（原版生物 0.08 重力）、`EARTH`、`MOON`、`MARS`、`JUPITER`、`ZERO_G`。
- `GravityState` 还携带 `GravityOptions options`（`dragMode`、`jumpMode`、`fallDamageMode`，均可为 null 表示继承全局配置；三参构造默认 `GravityOptions.INHERIT`；`withPriority` 保留 options）。示例见第 6 节。
- 仅当存档已激活现实重力模式时，设置与读取才有意义；未激活时 `getEffectiveState` 返回 `VANILLA`，`activate(level)` 把当前存档永久设为激活且不可关闭。

## 3. 默认层

```java
gravity.setGlobalDefault(overworld, GravityPresets.EARTH);
gravity.setDimensionDefault(overworld, GravityPresets.MOON);
gravity.clearDimensionDefault(overworld);
```

- 解析顺序（高 → 低）：实体状态/`GravityProvider`（按优先级数值比较）> 维度默认 > 全局默认 > 配置 `defaultFactor`。
- 默认层的优先级由实现固定为最低层（内部使用接近 `Integer.MIN_VALUE` 的值）；传入默认层的状态优先级会被忽略。实体/来源的优先级只要高于默认层即可覆盖。
- 默认层写入 `GravityWorldData`（`data/gravityphysicslib/world.dat`），随存档保存；状态/默认层的 `options` 也会持久化，缺失或无法识别的选项按继承处理。

## 4. 动态来源与事件

```java
gravity.registerProvider(new GravityProvider() {
    @Override
    public int priority() {
        return 100;
    }

    @Override
    public Optional<GravityState> resolve(Entity entity) {
        return entity.isInLava()
                ? Optional.of(new GravityState("lava_event", 0.5, 0))
                : Optional.empty();
    }
});
```

- `GravityProvider.priority()` 是来源的层优先级；返回状态自带的 `priority` 会被替换为该值。多个来源按 `priority()` 降序查询，高优先级先占用层；同优先级时先注册者胜出。来源抛出异常会被记录并跳过，不影响其他来源。
- `GravityComputeEvent.EVENT`（Architectury `EventFactory.of` 链）在最终状态确定后触发，可执行 `compute(entity, state)` 返回替换状态或 `null` 保持原值。解析结果按实体缓存（默认 `cacheTtlTicks=20`，见第 7 节），因此监听器不是在每次查询时都触发；依赖外部状态的监听器应在输入变化后调用 `invalidateEffectiveState(entity)` 或 `invalidateAllEffectiveStates()`，否则最多等待 TTL 到期后才重新计算。
- 缓存会校验实体实例与维度；实体状态/默认层/provider 列表/配置/激活状态变化会自动失效对应缓存或全部缓存。provider 的 `resolve` 若依赖时间、天气、群系等外部条件，同样需要主动失效，或接受默认 20 tick 的最长延迟。
- `GravityChangeEvent.EVENT.stateChange(entity, oldState, newState, clearing)` 返回 `EventResult`；调用 `EventResult.interruptFalse()` 可取消本次状态修改。`newState` 在清除时为 `null`。
- 事件与来源只在服务端调用；客户端无权威状态。

## 5. 命令

权限为 `Commands.GAMEMASTER`（OP 2 级，26.4 权限系统）：

- `/gravityphysicslib enable`：提示不可关闭；`/gravityphysicslib enable confirm` 真正激活当前存档（`activate`/`activate confirm` 为兼容别名）。
- `/gravityphysicslib status`：显示激活状态、默认层、模式、高速区块跳过开关。
- `/gravityphysicslib query [target]`：查询存档或单个实体的有效状态。
- `/gravityphysicslib state <targets> preset <name> [priority]`
- `/gravityphysicslib state <targets> custom <factor> [priority]`
- `/gravityphysicslib state <targets> clear [priority]`
- `/gravityphysicslib default global|dimension preset <name>`
- `/gravityphysicslib default global|dimension custom <factor>`
- `/gravityphysicslib default global|dimension clear`
- `/gravityphysicslib reload`

命令创建的预设或自定义状态使用 `GravityOptions.INHERIT`。需要按状态覆盖物理模式时，通过 API 设置带 options 的状态（或由 provider 返回、由 `GravityComputeEvent` 替换）。

## 6. 每状态物理选项

```java
import github.yifei.gravityphysicslib.api.GravityOptions;

GravityOptions options = GravityOptions.INHERIT
        .withDragMode(GravityOptions.DragMode.VANILLA)
        .withJumpMode(GravityOptions.JumpMode.CONSTANT_HEIGHT)
        .withFallDamageMode(GravityOptions.FallDamageMode.CALIBRATED);
GravityState moonWithOptions = GravityPresets.MOON.withOptions(options);
gravity.setEntityState(entity, moonWithOptions, 20);
```

- 三个字段分别可取 `GravityOptions.DragMode`（`OFF`/`VANILLA`）、`JumpMode`（`REALISTIC`/`CONSTANT_HEIGHT`）、`FallDamageMode`（`CALIBRATED`/`VANILLA`）；null 表示继承 `config/gravityphysicslib.json` 的对应配置。
- `GravityOptions.INHERIT` 三项全为 null；`overridesAnything()` 判断是否有任意覆盖。枚举值语义与第 7 节全局配置相同。
- 覆盖生效于该状态成为实体有效状态时：阻力影响生物属性与 `useNoAirDrag`/客户端快照，跳跃影响 `JUMP_STRENGTH` 属性，摔落伤害影响 `calculateFallDamage` 的校准判断；重力大小仍由状态的 `factor` 决定。
- 状态选项会随实体状态、全局/维度默认写入 `world.dat`；旧存档缺少选项字段时按继承读取。

## 7. 配置

`config/gravityphysicslib.json` 默认值：

| 键 | 默认 | 说明 |
|---|---|---|
| `autoActivateForDependents` | `true` | 存在以本模组为前置的模组时存档默认激活 |
| `defaultFactor` | `1.0` | 无默认层/实体状态时的回退倍率 |
| `dragMode` | `OFF` | `OFF` 无空气阻力；`VANILLA` 保留原版阻力 |
| `jumpMode` | `REALISTIC` | `REALISTIC` 跳跃速度不变（高度随重力变化）；`CONSTANT_HEIGHT` 保持原版跳高 |
| `fallDamageMode` | `CALIBRATED` | `CALIBRATED` 按重力等效落差计算伤害；`VANILLA` 不校准 |
| `chunkSkipEnabled` | `true` | 启用高速移动跳过途经区块 |
| `highSpeedThreshold` | `1.0` | 每 tick 水平位移超过此值开始跳过 |
| `stopSpeedThreshold` | `0.1` | 每 tick 水平位移不超过此值计为低速 |
| `stopTicks` | `10` | 连续低速多少 tick 后恢复加载 |
| `persistentEntityStates` | `true` | 实体状态是否写入存档；关闭时仅临时内存 |
| `cacheTtlTicks` | `20` | 每实体有效重力缓存的最长存活 tick，范围 0–1200；0 关闭缓存（每次查询重新解析） |

修改配置后可用 `/gravityphysicslib reload` 重新加载（不重载数据包/存档数据，但会重算所有活体属性并同步非生物快照）。

## 8. 已知限制

- 客户端 `getEffectiveState` 对非生物不查同步快照，返回 `VANILLA`；如果你的客户端代码需要显示状态，请在服务端查询并通过自己的方式同步。
- 高速移动跳过区块目前只在玩家当前区块维护 5×5 局部加载锚点（中心 entity-ticking）并保留实体追踪，以支持鞘翅/烟花；尚无区块期间的碰撞/落地仍走原版逻辑，自定义停止判定与实机验收未完成；详见 [RESEARCH.md](RESEARCH.md) 第 7 节。
- 有效重力按实体缓存：默认每实体最多 20 tick 重新解析一次，状态持续时间会提前使缓存失效；依赖外部状态的 provider/事件监听器未主动失效时存在最长一个 TTL 的延迟（见第 4 节与第 7 节）。
