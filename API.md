# GravityPhysicsLib API 参考

版本：`0.1.0-alpha`；API 常量 `GravityPhysicsLibApi.API_VERSION = "0.1"`。  
适用范围：Minecraft 26.4，Fabric / NeoForge，Java 25。API 只在**服务端**有权威语义；客户端查询返回原版占位值，见“客户端限制”。

## API 结构总览

```mermaid
flowchart TD
    Entry["GravityPhysicsLibApi.service()"] --> Service["GravityService"]
    Entry --> Data["核心数据类型"]
    Data --> State["GravityState"]
    Data --> Options["GravityOptions"]
    Data --> Vector["GravityVector"]
    Data --> Physics["GravityPhysics"]
    Data --> Presets["GravityPresets"]
    Data --> Zone["GravityZone"]
    Service --> Query["状态查询"]
    Service --> Entity["实体状态与持续时间"]
    Service --> Defaults["全局 / 维度默认层"]
    Service --> Zones["重力区域管理"]
    Service --> Providers["GravityProvider 动态来源"]
    Service --> Events["GravityChangeEvent / GravityComputeEvent"]
    Service --> PhysicsOps["终端速度与物理选项"]
    Service --> Lifecycle["激活与缓存"]
```

## 1. 添加依赖

### 1.1 Maven 仓库

测试分发使用 GitHub 仓库的 `maven` 分支作为 Maven 仓库：

```groovy
repositories {
    maven {
        url = uri("https://raw.githubusercontent.com/19136644525lxy/GravityphysicsLib/maven/")
    }
}
```

坐标为：

| 加载器 | 坐标 |
|---|---|
| Fabric | `github.yifei.gravityphysicslib:gravityphysicslib-fabric:0.1.0-alpha` |
| NeoForge | `github.yifei.gravityphysicslib:gravityphysicslib-neoforge:0.1.0-alpha` |

Fabric（Architectury Loom）：

```groovy
dependencies {
    // 只编译期依赖 API 时用 modCompileOnly；需要在运行时加载本模组时用 modImplementation。
    modImplementation "github.yifei.gravityphysicslib:gravityphysicslib-fabric:0.1.0-alpha"
}
```

NeoForge（ModDevGradle / ForgeGradle 风格）：

```groovy
dependencies {
    implementation "github.yifei.gravityphysicslib:gravityphysicslib-neoforge:0.1.0-alpha"
    // 仅编译期：compileOnly "github.yifei.gravityphysicslib:gravityphysicslib-neoforge:0.1.0-alpha"
}
```

注意：

- 你的模组还必须依赖 **Architectury API**（Fabric 端 `dev.architectury:architectury-fabric:23.2.3`，NeoForge 端 `dev.architectury:architectury-neoforge:23.2.3`）。Fabric 端还需要 Fabric Loader `>=0.20.1` 与 Fabric API `0.169.4+26.4`。NeoForge 端需要 `neoforge 26.4.0.32-beta` 这一行（或兼容的 26.4.x）。
- 如果使用 `compileOnly` / `modCompileOnly`，运行时需要服务器或整合包实际安装 GravityPhysicsLib；并在你的 `fabric.mod.json` 或 `neoforge.mods.toml` 中按需要声明 `depends` / `optional`。
- 也可以直接使用仓库 Releases 或构建产物中的 jar：
  - `GravityPhysicsLib-MC26.4-Fabric-0.1.0-alpha.jar`
  - `GravityPhysicsLib-MC26.4-NeoForge-0.1.0-alpha.jar`
- 模组 ID：`gravityphysicslib`；Java 包：`github.yifei.gravityphysicslib`。

### 1.2 直接 jar 依赖

将对应加载器的 jar 放入构建的 `libs/`，以本地文件方式加入依赖即可。API jar 中已包含 `github.yifei.gravityphysicslib.api` 下的全部公开接口。API 依赖不需要在运行时用反射加载；建议把本模组声明为前置（`depends`）或使用 `FabricLoader.getInstance().isModLoaded("gravityphysicslib")` / `ModList.get().isLoaded("gravityphysicslib")` 做软依赖判断。

## 2. 快速开始

```java
import github.yifei.gravityphysicslib.api.GravityPhysicsLibApi;
import github.yifei.gravityphysicslib.api.GravityPresets;
import github.yifei.gravityphysicslib.api.GravityService;
import github.yifei.gravityphysicslib.api.GravityState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

public void applyExample(ServerLevel level, Entity entity) {
    GravityService gravity = GravityPhysicsLibApi.service();

    // 必须在服务端调用；客户端返回 false，不会激活。
    if (!gravity.isActive(level)) {
        // 激活是单存档且不可关闭的，通常应由管理员命令触发。
        gravity.activate(level);
    }

    // 读取当前有效状态（包含实体状态、来源、默认层与事件的计算结果）
    GravityState current = gravity.getEffectiveState(entity);

    // 给实体施加 30 秒（600 tick）月球重力，优先级 10
    gravity.setEntityState(entity, GravityPresets.MOON, 10, 20 * 30);
}
```

`GravityPhysicsLibApi.service()` 返回跨加载器单例，两个加载器上的 API 方法一致。推荐只通过 `GravityService` 和 `api` 包中的类型编程，不要依赖 `internal` 包。

## 3. 核心数据类型

### 3.1 `GravityState`

```java
public record GravityState(String id, double factor, int priority, GravityOptions options)
```

| 成员 | 说明 |
|---|---|
| `id` | 状态的调用方名称，非空、非空白；如 `"moon"`、`"zero_g"`、自定义 id |
| `factor` | 相对地球重力的倍率；有限值，范围 `0.0`–`40.0`。`1.0` = 地球重力，`0.0` = 失重 |
| `priority` | 状态自带优先级；通过 `setEntityState` 安装时会被方法参数 `priority` 覆盖 |
| `options` | `GravityOptions`；传 `null` 会被规范化为 `GravityOptions.INHERIT` |

主要方法：

| 方法 | 说明 |
|---|---|
| `new GravityState(id, factor, priority)` | 三参构造，options 为 `INHERIT` |
| `GravityState.of(id, factor, priority)` / `of(id, factor, priority, options)` | 静态工厂 |
| `GravityState.custom(factor)` | id=`custom`、priority=`0` 的便捷工厂 |
| `GravityState.fromMetersPerSecondSquared(id, accelerationMps2, priority)` / `fromMetersPerSecondSquared(id, accelerationMps2, priority, options)` | 按 m/s² 创建状态，内部换算为 factor（`accelerationMps2 / 9.81`） |
| `withPriority(int)` / `withOptions(GravityOptions)` | 返回修改后的新实例，原实例不可变 |
| `acceleration()` | 实际向下加速度，单位 blocks/tick²，等于 `factor * GravityPhysics.EARTH_GRAVITY` |
| `metersPerSecondSquared()` | 实际向下加速度，单位 m/s²，等于 `factor * GravityPhysics.REAL_GRAVITY` |
| `vector()` | `GravityVector.downward(acceleration())` |
| `isVanilla()` | id 是否为 `vanilla` |

校验失败会抛 `IllegalArgumentException`（id 为空/空白、factor 非有限、factor 小于 0 或大于 40、加速度换算后超出 0..40）；`id` 或加速度非法时同样抛出，`id` 为 null 抛 `NullPointerException`。

### 3.2 `GravityOptions`

```java
public record GravityOptions(DragMode dragMode, JumpMode jumpMode, FallDamageMode fallDamageMode,
                             Double terminalVelocity)
```

四个字段均可为 `null`，表示继承 `config/gravityphysicslib.json` 的全局配置：

| 枚举 | 值 | 含义 |
|---|---|---|
| `DragMode` | `OFF` / `VANILLA` | 无空气阻力（默认）/ 原版空气阻力 |
| `JumpMode` | `REALISTIC` / `CONSTANT_HEIGHT` | 跳跃初速不变、跳高随重力变化（默认）/ 保持接近原版跳高 |
| `FallDamageMode` | `CALIBRATED` / `VANILLA` | 按重力等效落差校准摔落伤害（默认）/ 原版摔落公式 |
| `terminalVelocity` | `Double`（`null`、`0` 或 `0.0`–`1000.0`） | 最大下落速度（blocks/tick）；`null` 继承全局，`0` 显式禁用，正数覆盖全局 |

- `GravityOptions.INHERIT`：四个字段全为 `null`。
- `new GravityOptions(dragMode, jumpMode, fallDamageMode)`：保留的三参构造，`terminalVelocity` 为 `null`。
- `withDragMode(DragMode)`、`withJumpMode(JumpMode)`、`withFallDamageMode(FallDamageMode)`、`withTerminalVelocity(Double)`：返回修改后的新实例。
- `overridesAnything()`：任意字段非 null 时返回 `true`。
- 这些选项只在对应状态成为实体有效状态时生效；重力加速度仍由 `factor` 决定，终端速度只限制向下移动速度。

### 3.3 `GravityVector`

```java
public record GravityVector(double x, double y, double z)
```

- 单位：blocks/tick²；Y 轴向上，向下重力为负 Y。
- `GravityVector.ZERO`：`(0, 0, 0)`。
- `GravityVector.downward(acceleration)`：`acceleration <= 0` 时返回 `ZERO`，否则返回 `(0, -acceleration, 0)`。
- `magnitude()`：向量长度。
- 当前版本的 `GravityService` 只提供向下重力；`GravityVector` 预留给未来的方向性重力扩展。

### 3.4 `GravityPhysics` 常量与计算

| 成员 | 值/说明 |
|---|---|
| `REAL_GRAVITY` | `9.81`（m/s²） |
| `TICKS_PER_SECOND` | `20.0` |
| `EARTH_GRAVITY` | `9.81 / 400 = 0.024525` blocks/tick² |
| `VANILLA_LIVING_GRAVITY` | `0.08` blocks/tick²（原版生物重力属性默认值） |
| `MAX_FACTOR` | `40.0` |
| `MAX_TERMINAL_VELOCITY` | `1000.0` blocks/tick（终端速度上限） |
| `MOON_FACTOR` | `1.62 / 9.81` |
| `MARS_FACTOR` | `3.71 / 9.81` |
| `JUPITER_FACTOR` | `24.79 / 9.81` |
| `accelerationForFactor(factor)` | `factor * EARTH_GRAVITY` |
| `factorForAcceleration(acceleration)` | `acceleration / EARTH_GRAVITY` |
| `metersPerSecondSquaredForFactor(factor)` | `factor * 9.81`（m/s²） |
| `factorForMetersPerSecondSquared(mps2)` | `mps2 / 9.81` |
| `metersPerSecondSquared(blocksPerTickSquared)` | `blocksPerTickSquared * 400`（m/s²） |
| `blocksPerTickSquared(metersPerSecondSquared)` | `metersPerSecondSquared / 400`（blocks/tick²） |
| `calibratedFallDistance(fallDistance, factor)` | 将重力倍率下的落差换算为原版重力等效落差；`factor <= 0` 时返回 0 |
| `jumpVelocityForConstantHeight(gravity, takeoffVelocity)` | 保持相同跳高所需的起跳速度；`gravity <= 0` 返回 0 |

单位约定：1 方块视作 1 米，1 tick 为 0.05 秒。

### 3.5 `GravityPresets`

内置预设（`GravityPresets.XXX` 常量，可用 `GravityPresets.all()` 返回不可变 Map，`byId(String)` 查询，大小写不敏感）：

| id | factor | 说明 |
|---|---|---|
| `vanilla` | `0.08 / EARTH_GRAVITY`（约 3.262） | 原版生物重力等效 |
| `earth` | `1.0` | 现实地球重力 9.81 m/s² |
| `moon` | `1.62 / 9.81`（约 0.165） | 月球 |
| `mars` | `3.71 / 9.81`（约 0.378） | 火星 |
| `jupiter` | `24.79 / 9.81`（约 2.527） | 木星 |
| `mercury` | `3.70 / 9.81`（约 0.377） | 水星 |
| `venus` | `8.87 / 9.81`（约 0.904） | 金星 |
| `sun` | `274.0 / 9.81`（约 27.93） | 太阳表面 |
| `saturn` | `10.44 / 9.81`（约 1.064） | 土星 |
| `uranus` | `8.69 / 9.81`（约 0.886） | 天王星 |
| `neptune` | `11.15 / 9.81`（约 1.137） | 海王星 |
| `pluto` | `0.62 / 9.81`（约 0.063） | 冥王星 |
| `zero_g` | `0.0` | 失重 |

配置文件中的 `presets` 会合并进 `GravityPresets.all()`，并**覆盖同 id 的内置预设**；`byId` 优先返回配置预设。配置预设的物理选项随预设携带（包括可选的 `terminalVelocity`），可用 `GravityState.withOptions(...)` 覆盖。

### 3.6 `GravityZone`

```java
public record GravityZone(String id, double x, double y, double z, double radius, GravityState state)
```

- `id` 非空、非空白；`state` 非 null；`x`/`y`/`z` 必须有限；`radius` 必须有限且大于 `0`。
- `contains(double px, double py, double pz)`：点是否在球形区域内（距离 ≤ 半径，包含边界）；`contains(Entity)` 使用实体当前位置。
- `withState(GravityState)`：返回替换重力状态后的新实例。
- 区域的优先级就是 `state.priority()`；同一维度内相同 `id` 的 `setZone` 会替换旧区域。

## 4. `GravityService` 方法参考

```java
GravityService gravity = GravityPhysicsLibApi.service();
```

| 方法 | 返回 | 说明 |
|---|---|---|
| `isActive(Level level)` | `boolean` | 仅 `ServerLevel` 且当前存档已激活时返回 `true`；客户端/未激活返回 `false` |
| `getEffectiveState(Entity entity)` | `GravityState` | 服务端激活后返回解析并经过 `GravityComputeEvent` 的有效状态；客户端或未激活返回 `GravityPresets.VANILLA` |
| `getEffectiveGravity(Entity entity)` | `GravityVector` | 等价于 `getEffectiveState(entity).vector()` |
| `getEffectiveAcceleration(Entity entity)` | `double` | 当前有效向下加速度，单位 blocks/tick² |
| `getEffectiveAccelerationMetersPerSecondSquared(Entity entity)` | `double` | 当前有效向下加速度，单位 m/s² |
| `setEntityState(Entity entity, GravityState state, int priority)` | `void` | 永久设置实体级状态；`priority` 覆盖 `state.priority` |
| `setEntityState(Entity entity, GravityState state, int priority, int durationTicks)` | `void` | 带持续时间；`durationTicks > 0` 时按服务端 tick 计时，`<= 0` 表示永久 |
| `setEntityStateFromMetersPerSecondSquared(Entity entity, String id, double accelerationMps2, int priority)` | `void` | 按 m/s² 设置永久状态，内部换算为 factor；超出 0..40 倍地球重力会抛 `IllegalArgumentException` |
| `setEntityStateFromMetersPerSecondSquared(Entity entity, String id, double accelerationMps2, int priority, int durationTicks)` | `void` | 同上，带持续时间 |
| `clearEntityState(Entity entity, int priority)` | `void` | 清除该实体指定优先级的状态 |
| `clearEntityStates(Entity entity)` | `void` | 清除该实体的全部实体级状态 |
| `getEffectiveTerminalVelocity(Entity entity)` | `double` | 当前生效终端速度（blocks/tick）；`0` 表示禁用。服务端未激活返回 `0`，客户端读取同步值 |
| `activate(Level level)` | `boolean` | 激活当前存档的现实重力；返回本次是否发生状态变化（已激活或客户端返回 `false`）；**不可关闭** |
| `registerProvider(GravityProvider provider)` | `void` | 注册动态来源；重复注册（`equals`）会被忽略；清空有效状态缓存 |
| `unregisterProvider(GravityProvider provider)` | `void` | 注销来源；成功移除时清空缓存 |
| `getGlobalDefault(Level context)` | `Optional<GravityState>` | 读取持久化全局默认层；默认状态带固定低优先级 |
| `setGlobalDefault(Level context, GravityState state)` | `void` | 设置全局默认层并立即刷新所有实体属性/客户端同步；`state` 非 null |
| `clearGlobalDefault(Level context)` | `void` | 清除全局默认层并刷新 |
| `getDimensionDefault(Level level)` | `Optional<GravityState>` | 读取该 `Level` 维度（`minecraft:overworld` 等）的默认层 |
| `setDimensionDefault(Level level, GravityState state)` | `void` | 设置维度默认层并刷新 |
| `clearDimensionDefault(Level level)` | `void` | 清除维度默认层并刷新 |
| `getZones(Level level)` | `List<GravityZone>` | 返回当前维度区域不可变副本；客户端返回空列表 |
| `setZone(Level level, GravityZone zone)` | `void` | 在当前维度按 `zone.id()` 新增或替换区域，随后刷新实体属性与客户端同步；`zone` 为 null 抛 `NullPointerException`，客户端为空操作 |
| `removeZone(Level level, String zoneId)` | `boolean` | 删除当前维度指定 id 的区域；返回是否发生删除并刷新；客户端返回 `false` |
| `clearZones(Level level)` | `void` | 清除当前维度的全部区域并刷新；客户端为空操作 |
| `invalidateEffectiveState(Entity entity)` | `void` | 手动丢弃单个实体的有效状态缓存 |
| `invalidateAllEffectiveStates()` | `void` | 手动丢弃全部缓存；在外部输入变化或新增/移除计算监听器后调用 |

通用约定：

- 实体状态、默认层、provider 的 setter/register 在客户端调用为空操作；`activate` 客户端返回 `false`。
- `setEntityState` / `clearEntityState` / `clearEntityStates` 会先触发 `GravityChangeEvent`；事件取消时不做任何修改。
- 实体状态按 **UUID** 存储；实体离开或被卸载后，其状态仍保存在存档/内存中（取决于 `persistentEntityStates`），再次出现时按 UUID 恢复。
- 设置/清除状态后，管理器会立即对活体实体刷新属性并把非生物变化同步给附近客户端（`syncAllPlayers`）。
- `setEntityState` 的 `durationTicks` 从服务端当前 tick 计算；到期后状态在解析时被移除，缓存到期时间会提前到该状态的过期 tick。
- 当前维度存在区域时，该维度的有效状态缓存 TTL 会被限制为最多 1 tick（`GravityComputeEvent` 结果同样如此），跨区域边界最迟在 1 tick 内生效；区域新增/替换/移除/清空会立即清空全部缓存并刷新实体。没有区域的维度按 `cacheTtlTicks` 缓存。

## 5. 优先级与解析顺序

解析从低到高如下：

1. **配置回退**：`config/gravityphysicslib.json` 的 `defaultFactor`（仅在没有任何全局默认时作为解析起点；内部固定优先级 `Integer.MIN_VALUE`）。
2. **全局默认**：`setGlobalDefault` 设置的持久化默认（固定优先级 `Integer.MIN_VALUE + 1`）。
3. **维度默认**：`setDimensionDefault` 设置的当前维度默认（固定优先级 `Integer.MIN_VALUE + 2`）；存在时会覆盖全局默认。
4. **实体级状态**：按 UUID 保存的多条 `(priority -> state)`；仅当状态 key 的优先级**大于**当前最优状态的优先级时替换。`setEntityState` 会使用传入的 `priority`。
5. **重力区域**：当前维度中 `contains(entity)` 为真的 `GravityZone`；仅当区域的 `state().priority()` **大于**当前最优优先级时替换。同一实体同时处于多个区域时取优先级最高者；同优先级时先遍历到的区域保留。
6. **`GravityProvider`**：按 `priority()` 降序查询；仅当来源优先级大于当前最优优先级时采用其返回状态，并把该状态的 priority 替换为来源优先级。相同优先级时先注册的来源优先。

默认层中传入状态的 `priority` 会被忽略（统一使用固定低优先级）。因此：

- 使用普通 `priority`（例如 0、10、100）的实体状态或 provider 都能覆盖默认层；
- 区域、实体状态与 provider 之间按实际优先级比较；默认层固定为极低优先级，所以普通优先级的状态/区域/provider 都会覆盖默认层；若优先级相同，先解析的实体状态优先于区域，区域优先于 provider；
- 如果手动传入极低优先级（如 `Integer.MIN_VALUE`），它不会覆盖默认层；
- 同一实体的多条状态中，最高优先级的一条生效；相同优先级后写入的覆盖先写入的（Map 按优先级键存储）。

最后，解析结果会依次交给 `GravityComputeEvent` 的监听器（链式处理返回的非 null 状态）。

## 6. 实体状态示例

```java
GravityService gravity = GravityPhysicsLibApi.service();

// 永久月球重力，优先级 10
gravity.setEntityState(entity, GravityPresets.MOON, 10);

// 5 秒火星重力，优先级 20（优先级高于上面的 10，期间以这条为准）
gravity.setEntityState(entity, GravityPresets.MARS, 20, 100);

// 清除优先级 20 的状态；到期或清除后回退到优先级 10 的状态
gravity.clearEntityState(entity, 20);

// 清除该实体全部状态，回到默认层
gravity.clearEntityStates(entity);

// 读取与当前相同状态对象（不可变）
GravityState state = gravity.getEffectiveState(entity);
double blocksPerTickSquared = state.acceleration();
```

有动画/计时需求的模组应使用 `durationTicks` 或定期调用 setter/clear；到期状态不需要手动清理存档。

## 7. 默认层与继承

```java
// 全存档默认使用地球重力
gravity.setGlobalDefault(overworld, GravityPresets.EARTH);

// 末地单独使用月球重力
gravity.setDimensionDefault(end, GravityPresets.MOON);

// 读取与清除
Optional<GravityState> global = gravity.getGlobalDefault(overworld);
Optional<GravityState> dim = gravity.getDimensionDefault(end);
gravity.clearDimensionDefault(end);
gravity.clearGlobalDefault(overworld);
```

- 维度键为 `level.dimension().identifier().toString()`（如 `minecraft:overworld`、`minecraft:the_end`）。
- 默认层会持久化到存档的 `data/gravityphysicslib/world.dat`，随存档保存/加载；旧存档没有这些字段时按“未设置”处理。
- 默认层改变会调用 `applyAllEntities` 并同步所有在线玩家的非生物快照；缓存也会被清空。
- **实体级 `state` 不会继承给之后生成的实体（包括新掉落的物品）**。要让新实体也受影响，必须设置全局/维度默认层；例如管理员命令 `/gravityphysicslib default global preset zero_g`。

## 8. 动态来源 `GravityProvider`

```java
import dev.architectury.event.EventResult; // 仅事件需要
import github.yifei.gravityphysicslib.api.*;

GravityProvider lavaProvider = new GravityProvider() {
    @Override
    public int priority() {
        return 100;
    }

    @Override
    public Optional<GravityState> resolve(Entity entity) {
        if (!entity.isInLava()) {
            return Optional.empty();
        }
        return Optional.of(new GravityState("lava", 0.5, 0, GravityOptions.INHERIT));
    }
};

gravity.registerProvider(lavaProvider);
// 不再需要时：
gravity.unregisterProvider(lavaProvider);
```

- 只有存档已激活时才会实际查询来源（未激活时 `getEffectiveState` 在解析前直接返回 `VANILLA`）。
- `priority()` 是来源层的优先级，返回状态的 `priority` 会被替换为它；返回 `Optional.empty()` 表示不提供结果。
- 来源按 `priority()` 降序查询；相同优先级先注册者胜出。
- 来源抛出的 `RuntimeException` 会记录日志并跳过，不会中断其他来源或查询。
- 注册/注销会自动清空缓存。来源依赖外部状态（天气、时间、药水效果、队伍等）时，在外部状态变化后调用 `gravity.invalidateEffectiveState(entity)` 或 `gravity.invalidateAllEffectiveStates()`，否则最长可能延迟 `cacheTtlTicks`（默认 20 tick）才重新求值。

## 9. 事件

### 9.1 `GravityChangeEvent`（可取消）

```java
import dev.architectury.event.EventResult;
import github.yifei.gravityphysicslib.api.GravityChangeEvent;

GravityChangeEvent.EVENT.register((entity, oldState, newState, clearing) -> {
    if (clearing && oldState.id().equals("protected_state")) {
        return EventResult.interruptFalse(); // 取消这次清除/修改
    }
    return EventResult.pass();
});
```

- 在实体级状态安装或清除前触发；`newState` 在清除时为 `null`，此时 `clearing == true`。
- 返回 `EventResult.interruptFalse()` 取消本次修改，其他情况继续。
- 该事件只在实体状态 API 变更时触发，默认层、provider 和配置变更不会触发它。

### 9.2 `GravityComputeEvent`（替换最终结果）

```java
import github.yifei.gravityphysicslib.api.GravityComputeEvent;
import github.yifei.gravityphysicslib.api.GravityState;

GravityComputeEvent.EVENT.register((entity, current) -> {
    // 返回替换状态；返回 null 保持 current
    return entity.isUnderWater() ? current.withOptions(current.options().withDragMode(null)) : null;
});
```

- 在正常优先级解析完成后触发；每个监听器收到上一个监听器的结果（初值为解析结果），返回非 null 即作为新值，返回 null 保持当前值。
- 结果会写入每实体缓存，因此监听器不是每次调用 `getEffectiveState` 都执行；它最多每 `cacheTtlTicks`（默认 20 tick）重新执行一次，除非期间缓存被失效。
- 监听器依赖外部输入时，输入变化后请调用 `invalidateEffectiveState(entity)` / `invalidateAllEffectiveStates()`；新增或移除监听器后也应使全部缓存失效。
- 该事件只在服务端解析时调用。

## 10. 物理选项与失重

### 10.1 每状态物理选项

```java
GravityOptions options = GravityOptions.INHERIT
        .withDragMode(GravityOptions.DragMode.VANILLA)
        .withJumpMode(GravityOptions.JumpMode.CONSTANT_HEIGHT)
        .withFallDamageMode(GravityOptions.FallDamageMode.CALIBRATED)
        .withTerminalVelocity(0.5);

GravityState moon = GravityPresets.MOON.withOptions(options);
gravity.setEntityState(entity, moon, 20);
```

优先级为“状态的选项优先，null 回退全局配置”。选项会随实体状态、默认层与区域持久化到 `world.dat`；旧存档缺失时按继承读取。`terminalVelocity` 以 blocks/tick 为单位，`null` 表示继承全局 `terminalVelocity`，`0` 表示显式禁用，正数最大 1000。当前 API 只能设置阻力/跳跃/摔落/终端速度四项选项，没有方向性重力字段。

### 10.2 失重（0g）行为

- 当有效 `factor == 0`、实体站在地面且不处于旁观、乘客、睡眠、创造飞行、`NoGravity` 状态时，`Entity.tick` 开头会给实体一个向上的最小初速（由全局配置 `zeroGravityLift` 决定，默认 `0.05` 格/tick），使实体离开地面。
- 一旦离地，不再有向上推力；实体保持零重力，按默认无空气阻力自由漂移（不会悬停）。
- 客户端和服务端使用同一判断；客户端优先读取服务端同步载荷中每个实体的 `zeroGravity` 标志，活体在缺少同步项时回退到 `GRAVITY` 属性判断，非活体通过同步的重力值判断。
- 如果全局 `dragMode=VANILLA`，离地后速度会衰减并可能在空中悬停。
- 新生成的实体/新掉落物不会继承实体级 `state`，请用默认层实现“之后的实体也失重”。
- **零重力自由移动**：活体在零重力下且不在旁观、乘客、睡眠、鞘翅滑翔、水/熔岩、创造飞行状态时，若存在移动输入（玩家的 WASD + Space/Shift，或生物 AI 产生的 `xxa`/`zza`/跳跃/潜行输入），会把移动输入转换成沿视线方向的三维推力：W/S 沿视线前后、A/D 按 yaw 左右、Space 向上、Shift 向下。推力系数为全局配置 `zeroGravityThrust`（默认 0.05），玩家速度上限 0.8 格/tick；生物按移动类型限速：`GROUND` 0.28、`FLYING` 0.35、`AQUATIC` 0.22 格/tick，推力倍率分别为 1.0、1.2、0.85。玩家在 `LivingEntity.travel` 开头以 Mixin 拦截；服务端 `Mob` 的零重力移动统一在 `LivingEntity.aiStep` 末尾执行，并在 `travel` 入口取消原版/子类重写的 `travel`，因此 `Ghast`、`Allay`、`HappyGhast`、`Phantom`、`Camel`、`Squid` 等覆盖 `travel`/`travelFlying` 的生物同样受控。
- **生物自主漂移**：服务端存活 `Mob` 在零重力下没有移动输入/目标、非 `NoAI` 且配置 `zeroGravityMobWander=true`（默认）时，会按实体 UUID 与 `tickCount` 确定性地每 80 tick 获得一次小幅三维冲量（水平随机方向、垂直分量上限 0.35，冲量大小约为 `zeroGravityThrust` 的 0.4–0.8 倍），自主漂移按上述移动类型限速，不需要保存每实体状态。`aiStep` 末尾同时负责应用当前速度，避免原版 `travel` 被取消后动量冻结。
- **零重力生物目标追踪、寻路与主动索敌**：若 `Mob` 已有原版 AI 目标，或配置 `zeroGravityMobAggro=true`（默认）时 `Enemy` 生物按 `zeroGravityMobAggroRange`（默认 24 格）节流（每 10 tick）寻找最近的、可攻击的存活玩家并通过 `Mob.setTarget` 设置目标。目标存活、非旁观、同维度且距离不超过 32 格即可追踪；距目标中心 0.75 格内停止推进。配置 `zeroGravityMobPathfinding=true`（默认）时使用有界 6 邻域三维 A*（全局每 tick 最多 8 次寻路，单次最多 256 节点/48 格距离；同一生物-目标的计划固定复用 10 tick，仅目标切换、计划过期或无计划时重新搜索，不再因目标移动立即失效，追踪与避障方向仍每 tick 跟随实时目标），否则沿目标中心直线追踪。实际方向还会经 `ZeroGravityMobSteering.avoidanceDirection`（懒生成向上、左右、斜上、向下候选）和 `level.clip(ClipContext(Block.COLLIDER, Fluid.NONE))` 做短距离避障；服务端缓存无障碍方向 4 tick、受阻方向 2 tick。移动类型由 `FlyingPathNavigation`/`WaterBoundPathNavigation` 判断。无目标且无输入时走自主漂移。
- **零重力姿态与视觉效果（玩家全身三维姿态）**：`Mob` 姿态保持原有 `ZeroGravitySpin` 机制（见下条）。玩家开启 `zeroGravityTumbling`（默认）且处于失重、存活、非旁观/乘客/睡眠/鞘翅/水/熔岩/创造飞行时，使用 `ZeroGravityOrientation.Pose(x,y,z,w,wx,wy,wz)` 表示全身姿态：`x,y,z,w` 为世界空间单位四元数 `Q`（本地 -Z 为前向），`wx,wy,wz` 为身体局部轴角速度（°/tick，有界）。本地玩家由 `github.yifei.gravityphysicslib.client.ClientPlayerAttitude`（单例 `INSTANCE`，实现 `GravityManager.ClientLookHandler`）持有逻辑姿态 `pose` 与显示姿态 `visualPose`：`viewPose(pitch,yaw)` 生成与当前原版视角一致的中性姿态 `Ry(180°-yaw)·Rx(-pitch)`；鼠标转向在 `Entity.turn` 被 `GravityManager.handleClientPlayerTurn` 截获，经 `applyLookDelta(Q,yawΔ,pitchΔ)` 执行 `Q ← Q · Ry(-yawΔ) · Rx(-pitchΔ)`，绕身体自身轴转向，无万向节锁、无 ±90° 硬限位。`applyLookDelta` 同时根据鼠标增量生成/衰减 `wx,wy`，它们只驱动四肢惯性动画，不再被积分进身体姿态。`stepFree` 只对 `wz` 施加 A/D 滚转输入（`keyPresses.left()-right()`，角加速度 `0.5 × damping`）、限速并绕局部 Z 轴积分四元数，无输入不自动空转；`zeroGravitySpinDamping`（默认 `0.85`，clamp `[0.5, 1.0]`）与 `zeroGravitySpinMaxSpeed`（默认 `3.0°/tick`，clamp `[0.5, 10.0]`）约束 A/D 滚转；松手且 `zeroGravityPlayerSelfStabilize=true`（默认）时只把无输入阻尼上限收紧到 `AUTO_BRAKE_DAMPING=0.72` 以制动余转，**不回正姿态**；设为 `false` 则只按常规阻尼滑行衰减。`lookAngles(Q)` 给出身体前向的 yaw/pitch；客户端每次鼠标输入或 tick 后立即将 yaw/pitch 写回 `LocalPlayer.setYRot/setXRot` 并令 `yRotO/xRotO` 跟随，使移动、瞄准与射线方向同逻辑姿态一致。`ClientPlayerAttitude.currentPose(Entity)` 返回显示姿态 `visualPose`：以真实帧间隔 `elapsed∈[0,0.1]s` 和 `VISUAL_RESPONSE=48.0` 计算 `alpha=1-exp(-elapsed×48)`，对逻辑姿态做最短半球 nlerp；逻辑转向不等待该平滑，相机与模型读取显示姿态以消除抖动；飞控滑翔的模型坐标转换见下条。服务端 `updatePlayerPosture` 对已收到客户端姿态的玩家保留其 `Q`，否则写入 `viewPose(xRot,yRot)` 作为回退；兼容用的 `stepPlayerRoll` / `extrapolate` 保留给旧单轴与 Mob 路径。
- **姿态同步、模型、第一人称相机与手部**：客户端在 `NetworkManager.canServerReceive(GravityOrientationPayload.TYPE)` 成立时由 `OrientationStreamGate` 逐有效 tick 决定是否通过 `NetworkManager.sendToServer` 发送载荷 `GravityOrientationPayload(x,y,z,w,wx,wy,wz)`，TYPE 为 `gravityphysicslib:gravity_orientation`；其 stream codec 为 7 个 float，校验全部有限且四元数长度平方 `> 1e-4`（否则 `IllegalArgumentException("Invalid synced orientation")`）。首次有效姿态立即发送；之后累积旋转相对上次已发送快照大于 `0.05°`，或任一动画速率分量变化大于 `0.02°/tick` 才发送，亚阈值漂移留在本地累积。姿态稳定时每 `20 tick`（1 秒）重发最后一次快照保活；重新进入资格、切换控制器或重置时强制重新上报。服务端 `GravityNetwork.register()` 用 `NetworkManager.registerC2S(TYPE,CODEC,...)` 注册，主线程队列中的 `applyClientOrientation` 接受 `ServerPlayer` 且满足零重力姿态资格（`zeroGravityTumbling=true` 且 `isPostureEligible`）或自由机动资格（`elytraRollEnabled=true` 且 `isPlayerElytraRollEligible`）的姿态，写入 `playerPoses` / `orientationSynced`，零重力写普通来源、飞控写 `elytraSynced`；若同一控制器的已跟踪姿态与保存值相同（含保活重发）则直接返回，不重写、不标记脏状态，只有真实变化或来源切换才标记 `clientSyncDirty` 触发一次快照广播。服务端快照沿用 `GravitySyncPayload.Entry.Orientation` 下发全部在线客户端；即使世界物理未激活，也会为已跟踪的零重力姿态或飞控滑翔者生成仅含姿态的条目，不附带重力覆盖。远端渲染经 `GravityManager.clientOrientation(Entity)` 取最新同步四元数，以 `1-exp(-elapsedSeconds·24)`（elapsed 上限 0.25 秒）做最短半球 nlerp 平滑，不使用角速度外推身体姿态。`LivingEntityRendererMixin` 在 `extractRenderState` 写同步/本地显示姿态：零重力玩家保存原始显示四元数 Q；飞控滑翔玩家先调用 `ElytraFlightOrientation.toProneModelPose(Q)`，右乘固定俯卧基姿 `Rx(-90°)` 得到模型姿态 M 再存为 tumbling 四元数。随后 `setupRotations` 对所有全身姿态以 `ZeroGravityOrientation.bodyRelative(M, bodyRot) = Ry(bodyRot-180°)·M` 接在原版 `Ry(180°-bodyRot)` 基础旋转之后；零重力时 M=Q，飞控时 M=Q·Rx(-90°)，总效果为原版俯卧坐标系上的整身滚转。飞控相机仍读取未转换的 Q，不套用 M。`PlayerModelMixin` 清除头部视角并依据归一化且限幅的转角速率叠加克制的小幅呼吸相位差、双臂/双腿外展和惯性滞后，原过大摆幅已去除；`state.isFallFlying` 时直接返回，保留原版鞘翅飞行动作。`AvatarRendererMixin` 仅在飞控全身姿态生效的 alive 非自动旋转 `AvatarRenderState` 上跳过原版 `setupRotations` 在 `super` 之后追加的 `PoseStack.rotateDegrees(Axis;float)` / `rotate(Axis;float)`；基础俯卧项已由模型坐标转换包含，避免再叠加原版俯卧/倾斜旋转。关闭开关或非滑翔时不跳过。`FirstPersonHandsAndItemsRendererMixin` 在 `FirstPersonHandsAndItemsRenderer.submitHandsWithItems` 开头，若零重力相机跟随开启且本地零重力显示姿态有效，或本地鞘翅飞控显示姿态有效，则把 `FirstPersonHandsAndItemsRenderState.viewXRot/viewYRot` 复位为原版手部摆动分量 `xBob/yBob`，丢弃额外视角偏移但保留原版挥臂、拉弓、进食、使用物品/烟花等动画。`CameraMixin` 在 `Camera.extractRenderState` 末尾仅当 `CameraRenderState.isFirstPerson=true`、本地玩家且相机挂载本地玩家时，先于 `zeroGravityCameraRoll=true` 取零重力显示姿态，否则尝试取已启用的 `ClientElytraRoll` 显示姿态；命中才把 `CameraRenderState.orientation` 设为该 `Q`、`xRot/yRot` 设为 `lookAngles(Q)`、`viewRotationMatrix` 设为其共轭。F5 背后与正面第三人称（`isFirstPerson=false`）保留原版相机，模型仍按姿态渲染；`zeroGravityCameraRoll=false` 时零重力第一人称不应用身体滚转；鞘翅相机跟随由 `elytraRollEnabled` 独立控制。`zeroGravityUnlimitedLook`（默认 `true`）控制 `Entity.setXRot` / 未被姿态处理器接管的 `turn` / `absSnapRotationTo` 的 ±90° 俯仰解锁：`canUseFreeLook(player)` 使用 `GravityViewPolicy.allowUnlimitedPitch(enabled, elytraGliding, postureEligible)`，零重力姿态合格或正在滑翔且未被飞控接管时放行。全身鼠标转向先由 `handleClientPlayerTurn` 消费：零重力合格走 `ClientPlayerAttitude`，否则委托 `ClientElytraRoll`；`zeroGravityTumbling=false` 只停用零重力姿态、滚转、C2S 与零重力相机跟随，不影响鞘翅飞控。姿态仅为视觉/输入映射，不旋转碰撞箱。
- **鞘翅自由机动数学与同步（所有重力，opt-in，仅鼠标）**：独立类 `github.yifei.gravityphysicslib.internal.ElytraFlightOrientation` 提供 `steer(Pose,double horizontalLookDelta,double verticalLookDelta)` 与 `settleAnimation(Pose)`；`github.yifei.gravityphysicslib.client.ClientElytraRoll`（`INSTANCE`）负责本地驱动。常量 `MOUSE_ROLL_GAIN=1.5F`、`MOUSE_PITCH_GAIN=1.25F`，单次鼠标事件限幅 45°，动画反馈速率 `wx/wz` 限幅 ±12 并每 tick 乘 `0.55`。`steer` 归一化输入后执行 `Q · Rz(-horizontal×1.5°) · Rx(-vertical×1.25°)`，鼠标横向控制滚转、纵向绕已滚转的局部右轴俯仰，`wy` 始终为 0；不读取键盘、不提供按键偏航函数或配置项力矩。`ClientElytraRoll.tick` 只调用 `settleAnimation` 衰减动画速率并重新归一化，不积分角速度、不旋转姿态、不自动回正；没有按键偏航余速。`ClientPlayerAttitude.handlePlayerTurn` 在本地玩家不合格时委托 `ClientElytraRoll.handlePlayerTurn`，`LocalPlayerMixin.tick` 同时驱动两个控制器；`currentPose` 以同样 48/s 最短弧指数平滑供相机、第一人称手部、本机与远端第三人称模型使用。服务端 `isPlayerElytraRollEligible(player)` 要求配置开启、存活、`isFallFlying()`、非旁观/乘客/自动旋转攻击；`applyClientOrientation` 记录 `elytraSynced`，`updatePlayerPosture` 在资格仍成立且收到同步时保留其姿态，退出时移除。`GravityManager.buildClientSnapshot` 仅在非 `ServerLevel` 返回 EMPTY；维度物理未激活时仍可为已跟踪玩家输出只含 `Entry.Orientation` 的快照供显示，激活时才附带有效重力覆盖。`LivingEntityRendererMixin` 对本地飞控玩家取 `ClientElytraRoll.currentPose`，远端取服务器同步姿态，写入 `fullBodyPose` 与 `toProneModelPose` 转换后的模型四元数；第一人称相机与本地手部读取未转换的飞控显示姿态，远端角色即使该观察者未为自己开启开关也按服务器已授权同步的飞控姿态显示。原版鞘翅速度、下落、烟花加速、碰撞与运动规则不变。
- **生物姿态与视觉效果**：`Mob` 使用 `ZeroGravitySpin` 的欧拉角（pitch/yaw/roll）与角速度；默认阻尼 `0.999`、角速度上限 `4.5°/tick`，初始滚转角速度约 `±0.8..2.6°/tick`，转向时的横向分量产生滚转力矩、垂直分量产生俯仰力矩，pitch 在 `±60°` 反弹，roll/yaw 连续累积；`Mob` 会按目标/输入方向经 `ZeroGravityMobPosture` 写入 `setYRot`/`setYHeadRot`/`setYBodyRot`/`setXRot`（朝向 pitch 限制 ±80°）。生物欧拉姿态与角速度通过 `GravitySyncPayload.Entry` 的 posture/rate 字段同步；客户端 `GravityManager.clientPostureAngles` 对生物用 `ZeroGravitySpin.extrapolate` 按实际经过时间外推并做最短角差平滑，渲染时由 `LivingEntityRendererMixin` 应用欧拉/四元数姿态；玩家与 Mob 两条路径互不影响。
- 当前实现是**三维平移推力 + 有界三维 A* 寻路 + 主动索敌 + 玩家全身四元数姿态（鼠标局部轴三轴转向、A/D 滚转、余转制动不回正、显示姿态帧时间平滑）+ 第一人称相机与模型共用显示姿态（F5 背后/正面第三人称保持原版、手部去除重复视角旋转、四肢小幅漂浮与惯性动画）+ 可开关鞘翅自由机动（仅鼠标横滚/局部俯仰，无 A/D 偏航，所有重力同步至第三人称与第一人称）+ 生物角动力学姿态同步**；不控制实体碰撞箱的物理滚转/俯仰，也不改变鞘翅原版速度/下落/烟花/碰撞规则或替换原版全部生物 AI。航点与避障是有限预算的，长距离/复杂地形可能无法到达；NeoForge 运行时、真实多人远端、不同皮肤/手持物/分辨率下的观感、完整手感仍需实机验收。Fabric ModMenu 配置界面已在开发客户端完成交互检查。

### 10.3 终端速度

- 全局默认由配置 `terminalVelocity`（blocks/tick，默认 `0` = 禁用，范围 `0`–`1000`）提供；任意状态可用 `GravityOptions.terminalVelocity`（或预设/命令 `terminal=<值>`）覆盖，`0` 表示该状态显式禁用。
- 服务端在 `Entity.move` 开始处（`@ModifyVariable`）把向下位移钳制为 `-terminalVelocity` 并写回 `deltaMovement`，向上/水平运动不变；客户端通过同步载荷中的顶层默认值与 Entry 级覆盖值应用相同逻辑。
- 以下实体不钳制：旁观者、乘客、`NoGravity`、位于水或熔岩中、创造飞行玩家、鞘翅滑翔中的活体；`delta.y >= 0` 时不处理。
- 只有存档已激活时服务端终端速度才生效；客户端在收到同步前使用默认值 0。终端速度不是重力加速度，不会改变 `getEffectiveAcceleration*` 的返回值。

## 11. 配置参考

文件：`config/gravityphysicslib.json`（首次启动自动生成；执行 `/gravityphysicslib reload` 重载）。

| 键 | 默认 | 说明 |
|---|---|---|
| `autoActivateForDependents` | `true` | 服务器上存在以本模组为前置的模组且存档未激活时，自动激活 |
| `defaultFactor` | `1.0` | 无全局/维度默认时的回退倍率，clamp 到 `[0, 40]` |
| `dragMode` | `OFF` | `OFF` 无空气阻力；`VANILLA` 原版阻力 |
| `jumpMode` | `REALISTIC` | `REALISTIC` 跳速不变；`CONSTANT_HEIGHT` 保持原版跳高 |
| `fallDamageMode` | `CALIBRATED` | `CALIBRATED` 校准摔落伤害；`VANILLA` 原版公式 |
| `chunkSkipEnabled` | `true` | 启用玩家高速移动时的区块跳过；Fabric 配置界面“操控参数”页签提供同名开关，恢复默认会设为开启 |
| `highSpeedThreshold` | `1.0` | 每 tick 水平位移大于此值开始跳过，clamp 到 `[0.01, 1000]` |
| `stopSpeedThreshold` | `0.1` | 每 tick 水平位移不大于此值计为低速，clamp 到 `[0, highSpeedThreshold]` |
| `stopTicks` | `10` | 连续低速多少 tick 后恢复加载；最小值 1 |
| `persistentEntityStates` | `true` | 实体级状态是否写入存档；`false` 时仅保存在内存 |
| `cacheTtlTicks` | `20` | 有效状态缓存 TTL（tick），范围 `0`–`1200`；`0` 表示关闭缓存 |
| `zeroGravityLift` | `0.05` | 失重落地时自动离地的最小向上速度（格/tick），范围 `[0, 1]`；`0` 关闭 |
| `terminalVelocity` | `0.0` | 全局最大下落速度（blocks/tick），范围 `0`–`1000`；`0` 表示禁用 |
| `zeroGravityThrust` | `0.05` | 零重力下活体三维推力系数（blocks/tick²），范围 `[0, 1]`；`0` 关闭自由移动推力 |
| `zeroGravityMobWander` | `true` | 零重力下无移动输入的服务端 `Mob` 是否周期性自主漂移；`false` 时仅保留自由漂浮与原有 AI 输入 |
| `zeroGravityTumbling` | `true` | 零重力下是否启用活体视觉姿态。开启时玩家使用客户端驱动的全身四元数姿态（鼠标三轴转向 + A/D 滚转），Mob 使用 `ZeroGravitySpin`；设为 `false` 停用零重力玩家全身姿态、滚转、C2S 发送与零重力相机跟随，不影响独立的鞘翅自由机动 |
| `zeroGravityPlayerSelfStabilize` | `true` | 松手后零重力滚转是否额外制动：开启时零重力无 A/D 滚转输入时把余速阻尼上限收紧到 `0.72`；关闭时仅按 `zeroGravitySpinDamping` 正常衰减。两者都不会回正身体，也不影响鼠标直接转向或鞘翅鼠标飞控 |
| `zeroGravitySpinDamping` | `0.85` | 每 tick 角速度阻尼，clamp 到 `[0.5, 1.0]`；越小停得越快。仅用于零重力 A/D 滚转；不参与鞘翅鼠标飞控，鼠标动画反馈固定按 `0.55` 衰减 |
| `zeroGravitySpinMaxSpeed` | `3.0` | 零重力 A/D 滚转角速度上限（°/tick），clamp 到 `[0.5, 10.0]`；不限制鼠标直接滚转/俯仰幅度，也不参与鞘翅鼠标飞控 |
| `zeroGravityUnlimitedLook` | `true` | 旧单轴路径的 ±90° 上下视角解锁开关：开启时，零重力全身姿态未接管且姿态合格的玩家，以及正在鞘翅滑翔（`isFallFlying()`，不限重力倍率）且未被自由机动接管的玩家，可通过 `Entity.setXRot` / `turn` / `absSnapRotationTo` 连续俯仰；此时鞘翅保持原版滑翔姿态。关闭后回到原版夹取。`ClientPlayerAttitude` 的全身鼠标转向不受此开关限制，`elytraRollEnabled=true` 时滑翔转向由飞控独立处理 |
| `zeroGravityCameraRoll` | `false` | 零重力第一人称相机是否使用本地玩家的全身显示四元数（随鼠标俯仰、偏航与滚转）；默认 `false`（需主动开启，开启后可能引起眩晕）。仅 `CameraRenderState.isFirstPerson=true` 时生效，F5 背后与正面第三人称始终保留原版相机；`false` 时不覆盖零重力相机、不应用零重力身体滚转。鞘翅自由机动的相机/手部跟随由其独立开关控制 |
| `elytraRollEnabled` | `false` | 鞘翅自由机动开关，默认关闭、opt-in，适用于所有重力。开启后存活且正在鞘翅滑翔（非旁观/乘客/自动旋转攻击）的玩家只通过鼠标控制姿态：横向滚转（增益 1.5）、纵向绕机体局部右轴俯仰（增益 1.25）；无 A/D 偏航或按键滚筒、无按键余转、无自动回正，不读取零重力滚转阻尼、角速度上限或松手制动设置；不改变原版鞘翅运动/烟花/碰撞；本地和远端通过既有 C2S/S2C 姿态同步显示，相机沿用未转换的飞控姿态，第三人称经 `toProneModelPose` 在俯卧基姿上渲染全身飞控姿态，手持物去除原版重复的视角偏移；保留原版鞘翅翼与挥动/使用动画。旧配置省略此字段或升级迁移均为 `false`，恢复默认也为 `false` |
| `zeroGravityMobAggro` | `true` | 零重力下 `Enemy` 生物是否在配置范围内主动寻找可攻击玩家作为目标 |
| `zeroGravityMobAggroRange` | `24.0` | 主动索敌范围（格），clamp 到 `[4, 64]` |
| `zeroGravityMobPathfinding` | `true` | 零重力 Mob 目标追踪是否使用有界三维 A* 寻路；`false` 时改为直线追踪 + 短距离避障 |
| `presets` | `{}` | 自定义/覆盖预设表，键为 id，值为含 `factor` 及可选 `dragMode`/`jumpMode`/`fallDamageMode`/`terminalVelocity` 的对象 |

配置说明：

- 非法/缺失的枚举值回退默认；非有限或被超出范围的数值按上述 clamp 处理。
- `presets` 中 `factor` 缺失/为 null/非有限值的项会被忽略并警告；`factor` 会 clamp 到 `[0, 40]`；`terminalVelocity` 非法值（负数、非有限、超过 1000）警告并按 `null`（继承）处理；id 会 trim 并转小写；同 id 覆盖内置预设。
- 省略的选项字段和 `"inherit"` 都表示继承全局配置；无法识别的选项名警告并按继承处理。
- 配置值会在启动时加载并写回规范化后的 JSON；修改配置文件后执行 `/gravityphysicslib reload`。
- 配置文件包含内部版本号 `configVersion`（当前为 `6`）；低于 `2` 的旧配置会把 `zeroGravityCameraRoll` 迁移为 `false`，低于 `3` 的旧配置会把 `zeroGravityPlayerSelfStabilize`、`zeroGravitySpinDamping`、`zeroGravitySpinMaxSpeed` 重置为 `true`/`0.85`/`3.0`，低于 `4` 的旧配置会把 `zeroGravityUnlimitedLook` 迁移为 `true`。版本 2–5 中显式保存的 `zeroGravityCameraRoll` 原样保留；新建配置、旧配置省略该字段或恢复默认时均为 `false`，版本 5 不再强制写入 `true`。版本 `6` 新增独立开关 `elytraRollEnabled`，新建、旧版迁移、缺省或恢复默认均为 `false`；升级写回版本 6，不改变已有重力与相机设置；`chunkSkipEnabled` 默认保持 `true`，界面恢复默认也只重置草稿中的此字段为 `true`。
- Fabric 客户端安装 ModMenu 后，模组列表会提供配置界面（`GravityPhysicsLibModMenu` / `GravityConfigScreen`）。界面操作配置数据的深拷贝，保存时通过 `GravityConfig.copyData`/`applyData` 写回 `config/gravityphysicslib.json`、强制 `configVersion=6` 并刷新内存设置；单人游戏会对集成服务端调用 `GravityManager.reloadConfig` 热重载，多人服务器只修改本地客户端配置文件，仍需在服务端修改并执行 `/gravityphysicslib reload`。新版界面采用居中卡片式布局与三个页签：“姿态与视角”提供模型翻滚（全身姿态）、第一人称相机跟随全身姿态、鞘翅自由机动、松手制动余转（不回正）与解除上下视角限制（零重力与未开飞控时的鞘翅单轴俯仰），零重力相机跟随与鞘翅自由机动默认关闭；仅当零重力相机跟随开启时显示琥珀色警示卡，提示在同一行说明视角跟随与眩晕风险，并用 ASCII 连字符 `-` 直接衔接具体配置项名称“第一人称相机跟随全身姿态”（英文为“Motion sickness risk; disable if needed - Camera follows body attitude”），不添加额外的“·”或换行，关闭后隐藏。“生物”提供自主漂移、主动索敌、三维寻路与索敌范围（4–64 格）；“操控参数”顶部提供高速区块跳过开关 `chunkSkipEnabled`（默认开启，复用现有高速区块跳过实现），其下提供零重力推力（0–1）、失重离地速度（0–1）、滚转阻尼（0.5–1.0）与滚转最大角速度上限（0.5–10°/tick），这些滑块只用于零重力操控。所有开关为自绘的整行可点击胶囊开关（不使用复选框），滑块统一为主题化卡片样式并实时显示数值，支持鼠标与键盘操作；切换页签不会丢失尚未保存的修改。底部“恢复默认”先打开页内 CONFIRM 二次确认层：说明将恢复界面管理的全部 14 项，只修改未保存草稿，自定义预设与高级字段保留。此时“取消”或 Esc 只关闭确认层，不修改数据或草稿。点击“确认恢复”才调用 `GravityConfig.resetUiOptionsToDefaults(Data)`，仅重置界面管理的 14 个字段为新建 `Data` 的编译默认值，保留其他高级字段与自定义预设；方法不写盘，返回按界面顺序排列的实际变化翻译键后缀列表（`tumbling`、`camera_roll`、`elytra_roll`、`self_stabilize`、`unlimited_look`、`mob_wander`、`mob_aggro`、`mob_pathfinding`、`aggro_range`、`chunk_skip`、`thrust`、`lift`、`spin_damping`、`spin_max_speed`）。其中 `zeroGravityCameraRoll` 与 `elytraRollEnabled` 默认值均为 `false`，恢复默认即关闭两者；`chunkSkipEnabled` 默认值为 `true`，恢复默认会把曾关闭的区块跳过重新开启并列入变化清单。`GravityConfigScreen` 有变化时进入页内 SUMMARY 清单，返回设置页后草稿已更新，仍需点击“保存”才写回配置；全部为默认时不修改数据，回到设置页并显示“已是默认值 · 全部配置项”。开关与滑块的底部限时反馈（约 4.5 秒）后缀带具体配置项名称：开关为 `已开启/已关闭 · <配置项>`，滑块为 `已设为 <值> · <配置项>`，不遮挡或拦截控件。Fabric 元数据 `contact.homepage` / `contact.issues` 为 ModMenu 条目的“网站”“问题”按钮提供项目主页与问题追踪链接。预设编辑仍通过 JSON 或命令完成。

自定义预设示例：

```json
{
  "presets": {
    "moon": {
      "factor": 0.166,
      "dragMode": "off",
      "jumpMode": "constant_height",
      "fallDamageMode": "calibrated",
      "terminalVelocity": 0.4
    },
    "low_gravity": {
      "factor": 0.5,
      "dragMode": "vanilla"
    }
  }
}
```

## 12. 持久化与缓存

- 存档数据：`data/gravityphysicslib/world.dat`（`GravityWorldData`）保存激活标志、实体级状态（按实体 UUID 与优先级键）、全局默认层、各维度默认层、各维度的重力区域以及随机重力小游戏状态（`shuffle`：是否运行、是否暂停、间隔秒数、剩余 tick、当前预设 id）。默认层、实体状态、预设与区域都保存其物理选项（含终端速度）；无法识别的选项按继承处理。
- 实体级状态的持久化受 `persistentEntityStates` 控制：关闭时状态只保存在内存中，服务器停止/重启时丢失。
- 激活标志不可逆：一旦激活，`activate` 无操作并返回 `false`，不存在关闭 API 或命令。
- 有效重力按实体缓存（默认 20 tick，可通过 `cacheTtlTicks` 配置）。当前维度存在区域时该维度的缓存 TTL 上限为 1 tick，使跨区域边界最多延迟 1 tick 生效；没有区域时按 `cacheTtlTicks` 缓存。实体被卸载/离开后缓存会保留到 TTL 或实体再次查询时的实例校验失败，并在定时扫描中被清理。
- 以下操作会使相关缓存自动失效：设置/清除实体状态、设置/清除默认层、注册/注销 provider、激活、重载配置、服务器启动/停止、实体加入/离开；外部来源变化需手动调用失效 API。
- 零重力与同步热路径优化：维度内区域解析先通过 `StoredZone.contains` 做零分配距离判断，只在选出最高优先级区域后调用一次 `toState`，并复用世界数据与维度键缓存；构建客户端同步快照时每个实体只解析一次有效状态，非 `ServerLevel` 才直接返回 `GravitySyncPayload.EMPTY`，普通未激活维度仍透传已跟踪零重力/飞控玩家的姿态但不附带物理覆盖；零重力钩子在解析状态前先做配置、禁用状态与排除条件检查；服务端 `Mob` 每 tick 统一执行一次零重力控制，目标寻路由 `ZeroGravityMobPathBudget` 管理：同一生物-目标计划固定复用 10 tick，目标移动不使其提前失效，全局每 tick 最多 8 次 A*（256 节点/48 格），未获预算时沿用直接安全转向，下一次 tick 再试，短距离避障只对零重力且有目标的生物执行候选射线探测，候选方向懒生成并在服务端缓存（无障碍 4 tick、受阻 2 tick）；未激活时不执行全实体扫描与周期同步，属性修饰器保持不变时跳过更新。客户端零重力姿态只在本地零重力玩家符合条件时计算，本地显示姿态以帧时间 nlerp 平滑；零重力与鞘翅飞控均经各自的 `OrientationStreamGate` 按真实变化上报并每秒保活，不再静止时每 tick 发包，服务端忽略同源同姿态的保活重发，其他玩家的最新同步四元数只做 nlerp 平滑，不再按角速度外推；仅 Mob 仍在渲染阶段做轻量角速度/欧拉外推，不产生网络包。

## 13. 命令

游戏内命令由 GravityPhysicsLib 自动注册，权限为 Gamemaster（OP 2）。完整命令、参数和示例见 [COMMANDS.md](https://github.com/19136644525lxy/GravityphysicsLib/blob/main/COMMANDS.md)。常用入口：

```mcfunction
/gravityphysicslib enable confirm
/gravityphysicslib status
/gravityphysicslib query @s
/gravityphysicslib default global preset earth
/gravityphysicslib state @e preset zero_g
/gravityphysicslib state @e custom 3.71 mps2 options terminal=0.5 5
/gravityphysicslib zone add lunar 100 64 0 24 preset moon options terminal=0.3 10
/gravityphysicslib reload
/gravityphysicslib shuffle start 300
/gravityphysicslib shuffle status
/gravityphysicslib shuffle interval 120
/gravityphysicslib shuffle pause
/gravityphysicslib shuffle resume
/gravityphysicslib shuffle stop
```

命令与 API 共用同一服务端状态，通过命令设置的状态可以立刻在 API 中读到。随机重力小游戏以全局默认层写入/轮流切换预设（默认 300 秒，范围 1–86400 秒），暂停冻结倒计时，关闭会立即把全局默认恢复为 `GravityPresets.EARTH`；它不会覆盖维度默认、实体级状态、区域或 `GravityProvider` 的更高优先级。运行中可通过 `shuffle interval <seconds>`（别名 `time`）修改间隔，当前预设保持不变、下一次切换倒计时重置为新区间，暂停状态会保留。小游戏状态保存在 `GravityWorldData` 中并随存档恢复；显示名和颜色由语言文件、`GravityPresetDisplay` 提供，聊天广播使用 `PlayerList.broadcastSystemMessage` 发送给所有在线玩家；启动与每次切换还会通过 `ClientboundSetTitlesAnimationPacket`/`ClientboundSetTitleTextPacket` 在标题栏只显示本地化的彩色预设名。剩余最后 10 秒时，管理器通过同一组标题包在标题栏显示每秒更新的倒计时数字 10→1（仅标题栏，不发聊天；10–4 金色、3–1 红色；暂停/关闭/修改间隔时用 `ClientboundClearTitlesPacket` 清除），相关秒数由 `GravityShuffle.countdownSeconds` 计算。

## 14. 客户端限制与已知限制

- **客户端不是权威端**：客户端 `getEffectiveState` 和 `getEffectiveGravity` 返回 `VANILLA` / 零向量占位（未激活同样如此）。需要客户端显示状态的模组应在服务端查询并通过自己的同步通道发送。
- **实体级状态不继承**：`setEntityState` 只影响指定实体；未来生成的实体（新刷怪、新掉落物）需要全局/维度默认层或你自己的生成事件监听。
- **高速跳过**：跳过期间在玩家当前区块周围维护 5×5 局部加载锚点票（中心实体可 tick）并保留实体追踪，以支持鞘翅/烟花；停止、关闭开关、旁观、传送确认、换维度和退出时释放锚点。无区块期间的碰撞/落地仍走原版逻辑；旧起点的视距票会保留到恢复正常移动。该行为还未做完整游戏内验收。
- **失重自动离地**只是在落地时给一次向上初速，离地后不再维持高度；0g 的实机手感与客户端预测尚未完成验收。
- **零重力自由移动/寻路/姿态与鞘翅自由机动**目前是三维平移推力（玩家最大 0.8 格/tick）、有界 6 邻域三维 A*（每 tick 最多 8 次、256 节点、48 格、10 tick 缓存）加短距离避障、敌对生物节流主动索敌，以及活体姿态同步与视觉表现：玩家零重力由 C2S `gravityphysicslib:gravity_orientation` 上报客户端四元数，服务端校验后经现有 S2C 快照转发，第三人称模型与可关闭的第一人称相机使用帧时间平滑显示姿态（鼠标局部轴三轴转向无 ±90° 万向节限制、A/D 滚转、松手仅制动不回正），第一人称手臂/手持物去掉重复视角旋转，四肢只保留克制的小幅漂浮与滞后；Mob 仍用姿态角/角速度同步与客户端外推。`elytraRollEnabled`（默认关闭）开启后，任意重力的鞘翅滑翔由独立 `ElytraFlightOrientation`/`ClientElytraRoll` 提供仅鼠标的滚转/局部俯仰，无 A/D 偏航、按键力矩或自动回正，动画反馈单独平滑衰减，经同一 C2S/S2C 通道同步；相机、本地/远端第三人称与手持物不再重复应用原版俯仰旋转，原版鞘翅翼与肢体动画保留，不改变飞行速度、烟花、下落或碰撞。重写 `travel`/`travelFlying` 的生物通过统一 `aiStep` 控制与多目标 Mixin 取消原版 `travel` 来受控，但尚未逐一对一实机验证所有生物子类。相机、模型与动画均不旋转碰撞箱或改变瞄准；航路为有限预算，复杂地形可能失败。已通过 23 个测试类/124 项单元测试（其中 `OrientationStreamGateTest` 4 项、`ZeroGravityMobPathBudgetTest` 2 项覆盖本轮同步/AI优化），并在 Fabric 开发客户端创造存档做基础检查（零重力 A/D 滚转及姿态保持、第一人称手臂/烟花、鞘翅滑翔外观、配置界面）；NeoForge 运行时、真实多人远端平滑、不同皮肤/手持物/分辨率、极低帧率与完整手感仍需实机验收；本轮变化驱动同步与路径复用仅完成单元测试和构建验证，未做真实多人流量、生物寻路耗时或吞吐量压测。
- **终端速度**在 `Entity.move` 处钳制并写回 `deltaMovement`，不改变重力加速度与 `getEffectiveAcceleration*`；鞘翅滑翔、水中/熔岩、创造飞行、旁观、乘客与 `NoGravity` 实体不受钳制；客户端依赖同步载荷的顶层默认值与 Entry 覆盖值。该行为尚未完成完整实机验收。
- **重力区域**按当前维度持久化为球形区域（含边界），同 id 替换；同一维度存在区域时有效重力缓存最多 1 tick。区域跨维度、重启后的持久化与边界切换需在实机中确认。
- **缓存延迟**：依赖外部状态的 provider/`GravityComputeEvent` 监听器若未主动失效，最长延迟一个 `cacheTtlTicks`（默认 20 tick）。
- **方向性重力**不在 0.1 的 API 范围内；`GravityVector` 目前只有向下方向结果。
- **版本**：主构建钉选 MC 26.4；跨版本使用请自行匹配 Architectury/Fabric API/NeoForge 版本。
- **许可证**：本项目采用 `LGPL-3.0-or-later`；完整条款见根目录 `LICENSE` 与 `COPYING`。修改并分发本库本身时需按该许可证提供对应源代码；第三方依赖与 Minecraft 本体不在本项目授权范围内。
