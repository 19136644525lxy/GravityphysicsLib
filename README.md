# GravityPhysicsLib

面向 **Minecraft 26.4**（软兼容 26.4.1）的**现实重力系统 API 模组**，同时支持 **Fabric** 与 **NeoForge** 加载器，以 **Architectury API** 作为跨平台底座。

> **当前阶段：0.1.0-alpha 开发预览（2026-12-21）**。
> Fabric 与 NeoForge 两端的 `build` 已通过；已落地对外 API、JSON 配置、单存档激活数据、命令树（含 `enable confirm` 二次确认、`query`、全局/维度默认命令）、持久化全局/维度默认层、玩家/生物的重力与阻力属性、非生物实体重力注入、客户端 S2C 重力同步（含箭、投掷物、羊驼唾沫、经验球、矿车等阻力覆盖）、每状态物理选项（`GravityState.options()` 可按状态覆盖阻力/跳跃/摔落，null 继承全局配置）、每实体有效重力缓存（默认 TTL 20 tick，状态/默认/provider/配置/激活/实体加入或离开时失效，提供手动失效 API），以及高速移动区块跳过逻辑（水平速度判定、移动前检测、传送确认后重置基线；跳过时保留实体追踪循环，并在玩家当前区块维护 5×5 局部加载锚点票（中心 ENTITY_TICKING）让附近的玩家、烟花与鞘翅继续工作；停下/关闭跳过/切换旁观/换维度/退出时释放锚点并恢复加载）。
> 已完成的运行验证（均为本轮命令/默认层与跳过改动之前）：Fabric 26.4 与 NeoForge 26.4 服务端启动、存档保存/重载；Fabric 端通过 RCON 验证了旧命令树的 `status`、`activate`、`preset`、`custom`、`clear`、`reload`、`save-all` 命令，并观测到盔甲架在重力启用后持续加速下落（未做精确加速度标定）；新实体加入时立即应用重力属性；Fabric 与 NeoForge 在 26.4.1（Architectury 23.3.4、Fabric API 0.170.0+26.4.1、NeoForge 26.4.1.4-beta）下服务端启动通过；Fabric 26.4 `runClient` 已启动并进入单人世界，客户端成功注册 `gravityphysicslib:gravity_sync` S2C receiver，游戏内执行 `/gravityphysicslib status` 返回状态（未启用/默认参数），无模组报错（仅离线开发账号的认证警告）。2026-12-21 加入局部锚点票后，36 个 common 单测与双端 `build` 通过，Fabric 26.4 与 NeoForge 26.4 服务端再次启动成功，无 Mixin 注入错误。
> **尚未完成**：新命令（`enable confirm`、`query`、`default`）、全局/维度默认层与传送 Mixin 的实机验证（验证由用户负责）；高速移动跳过区块与鞘翅/烟花配合的实机验收、无区块期间碰撞/落地处理；发布检查。当前版本可以先用于构建和接入 API 试编译。

## 命名

| 项 | 值 |
|---|---|
| 模组名 / 仓库名 | `GravityPhysicsLib`（用户选定；名称查重见 [查重报告](docs/DUPLICATE-CHECK.md)） |
| 模组 ID | `gravityphysicslib` |
| Java 包名 | `github.yifei.gravityphysicslib` |
| 文档 | [总体规划](docs/PLAN.md) · [API 使用说明](docs/API.md) · [M0 技术调研](docs/RESEARCH.md) · [版本与镜像核对](docs/VERSIONS.md) · [名称与同类模组查重](docs/DUPLICATE-CHECK.md) |

## 目标范围（第一期）

- **实体与玩家的现实重力**：现实重力模式开启后使用地球重力 9.81 m/s²（≈0.024525 blocks/tick²），覆盖玩家、生物与非生物实体。
- **多种重力状态**：地球 1g、月球、火星、高重力、**失重（0g）**、自定义倍率等；支持按实体/维度/全局施加，支持持续时间与优先级。
- **对外 API**：为其他模组提供读取/施加重力状态、注册重力来源（provider）的稳定接口。
- **双平台**：Fabric + NeoForge 同一 `common` 代码库。

## 已确认的核心行为（用户，2026-12-21）

- **默认保持原版重力**；在存档内通过命令启动“现实重力模式”，**单存档生效且启动后不可关闭**。
- 以 GravityPhysicsLib 为前置的模组存在时，该存档**默认直接现实重力**。
- 现实地球重力 `9.81 m/s²`；**跳跃与摔落伤害随重力变化校准**；**默认无空气阻力**。
- 覆盖玩家、生物与**非生物实体**；不含方块重力。
- 玩家**高速移动时跳过途经区块的加载**，停下后再加载附近区块（按水平位移测速；逻辑与单测已实现，实机行为与边界仍待验收。跳过期间只移动当前区块的 5×5 局部加载锚点，不推进正常视距玩家票；`ChunkMap.move` 的实体追踪循环保留，烟花与玩家所在区块保持 entity-ticking。已知限制：无区块期间的碰撞/落地仍走原版逻辑，可能穿过未加载地形；旧起点的视距票在停下前保持，因此不是全程只有 5×5 区块加载）。

## 命令

- `/gravityphysicslib enable`：提示不可关闭；`/gravityphysicslib enable confirm` 永久启用当前存档（`activate confirm` 为兼容别名）。
- `/gravityphysicslib status`、`/gravityphysicslib query [target]`、`/gravityphysicslib reload`。
- `/gravityphysicslib state <targets> preset <name> [priority]`、`custom <factor> [priority]`、`clear [priority]`。
- `/gravityphysicslib default global|dimension preset <name>`、`custom <factor>`、`clear`（维度默认作用于命令所在维度）。

## 构建与产物

```bash
./gradlew build
```

构建成功后，两个加载器的产物分别在：

- `fabric/build/libs/GravityPhysicsLib-MC26.4-Fabric-0.1.0-alpha.jar`
- `neoforge/build/libs/GravityPhysicsLib-MC26.4-NeoForge-0.1.0-alpha.jar`

需要 Java 25，项目已固定使用 Minecraft 26.4 对应依赖；版本信息见 [docs/VERSIONS.md](docs/VERSIONS.md)。

26.4.1 兼容验证使用 `-P` 覆盖版本参数构建（`-Pminecraft_version=26.4.1 -Parchitectury_api_version=23.3.4 -Pfabric_api_version=0.170.0+26.4.1 -Pneoforge_version=26.4.1.4-beta`），产物名为 `GravityPhysicsLib-MC26.4.1-<Platform>-0.1.0-alpha.jar`；默认构建仍为 26.4 主版本。

## 非目标（本期不做）

- 方块重力、结构倒塌、通用方块物理引擎。
- 方向性重力（向上/横向）——仅作为远期候选，不在第一期承诺。
- 面向 26.4 以下版本的兼容。

详见 [docs/PLAN.md](docs/PLAN.md)。
