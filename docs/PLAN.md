# GravityPhysicsLib 总体规划（草案 v0.2）

> 状态：**开发中（0.1.0-alpha）**（2026-12-21）。首个可构建版本已生成；实机验证尚未完成，见下方“当前进度”。
> 配套文档：[版本与镜像核对](VERSIONS.md)、[名称与同类模组查重](DUPLICATE-CHECK.md)。

## 1. 项目定义

| 项 | 值 |
|---|---|
| 模组名 / 仓库名 | **GravityPhysicsLib**（用户选定；查重见 [DUPLICATE-CHECK.md](DUPLICATE-CHECK.md)） |
| 模组 ID | `gravityphysicslib` |
| 包名（maven group） | `github.yifei.gravityphysicslib` |
| 主版本 | Minecraft **26.4**；**26.4.1 软兼容**（同一份代码，两个版本都实测） |
| 加载器 | **Fabric + NeoForge** |
| 跨平台底座 | **Architectury API** 23.x（官方模板生成器生成三模块结构） |
| Java / Gradle | Java 25 / Gradle 9.9.x |
| 定位 | 实体与玩家的现实重力系统 + 对外 API（其他模组可读取、施加、注册重力来源） |

**本期目标**：现实重力模式开启后，玩家与实体受现实地球重力（9.81 m/s²），并支持失重、低重力、高重力、自定义倍率等各种重力状态；状态可即时切换、可持久化、可双端同步。

**本期不做**：方块重力与结构倒塌、通用物理引擎、方向性重力（向上/横向）、26.4 以下版本兼容。

> 设计选型的原则：先做"竖直方向、大小可调"的重力场；方向性重力需要重写移动/碰撞/相机，作为第二阶段候选。方块重力单独评估，不进入本期。

### 1.1 已确认的核心行为（用户决定，2026-12-21）

1. **默认原版**；在存档内用命令启动“现实重力模式”，**单存档生效，启动后不可关闭**。
2. 以 GravityPhysicsLib 为前置的模组在该存档**默认直接现实重力**（依赖关系通过模组元数据识别）。
3. **跳跃与摔落伤害随重力校准**。
4. **默认无空气阻力**（不再默认保留原版 0.98 阻力）。
5. 实体范围包括玩家、生物与**非生物实体**（掉落物、投射物、TNT 等）。
6. **高速移动跳过途经区块加载**：玩家高速移动时不加载所经过区块，停下后才加载附近区块（详见 2.5）。
7. 名称 `GravityPhysicsLib`、id `gravityphysicslib`、包 `github.yifei.gravityphysicslib`（用户选定；查重见 [DUPLICATE-CHECK.md](DUPLICATE-CHECK.md)）。

### 1.2 当前进度（2026-12-21）

- **已完成（可构建）**：三模块 Gradle 工程；Fabric/NeoForge 入口与元数据；公共 API 与 provider/事件；JSON 配置；存档级激活与实体状态 SavedData；管理命令；LivingEntity 的重力/空气阻力/恒定跳高属性；非生物实体重力注入；空气阻力注入（含 AbstractArrow、ThrowableProjectile、LlamaSpit、ExperienceOrb、AbstractMinecart）；摔落距离校准；非生物客户端 S2C 快照同步（登录/重生/换维度/状态变更/周期差量）；新实体加入（EntityEvent.ADD）与玩家登录时立即应用属性；ChunkMap 高速移动跳过入口及可单测的 ChunkSkipTracker 状态机。**Round 2（2026-12-21）**：命令改为 `enable confirm` 二次确认（`activate confirm` 兼容别名），新增 `query [target]` 与 `default global|dimension ...` 命令；`GravityWorldData` 新增持久化 `globalDefault` 与 `dimensionDefaults`（可选字段、兼容旧存档），解析顺序为实体状态/provider > 维度默认 > 全局默认 > 配置默认；`GravityService` 新增全局/维度默认读写方法；ChunkSkipTracker 改为只测水平位移、新增 `shouldStartSkipping` 供 `shouldSkipChunkMove` 在移动前触发，并新增 `ServerGamePacketListenerImplMixin` 在传送确认时重置基线。provider 层优先级修正为使用 `GravityProvider.priority()`（返回状态的 priority 被替换），多个来源按该值降序查询、同优先级先注册者胜出；新增 `docs/RESEARCH.md`、`docs/API.md`。**Round 3（2026-12-21）**：新增公开 `GravityOptions`，`GravityState` 增加第四个组件 `options`（保留三参构造，默认 `INHERIT`；`withPriority` 保留 options，新增 `withOptions`）；阻力/跳跃/摔落模式按状态覆盖，null 字段回退全局配置；实体状态、全局/维度默认的 SavedData 编解码持久化 options；修复 SavedData 实体状态以整数优先级作 NBT map key 导致非空实体状态无法保存的缺陷（改为字符串 key）。**Round 4（2026-12-21）**：修复跳过中关闭 `chunkSkipEnabled` 或切换旁观模式时不补加载目标区域的问题（`ChunkSkipTracker.update` 在 `enabled=false` 且此前正在跳过时返回一次 reload 信号）；玩家退出时同步清理 transit 状态；配置默认回退状态在服务器启动/配置重载时缓存，避免每次解析都分配；provider 数量为 0 或 1 时不复制/排序列表（保持多 provider 时的优先级与同优先级先注册语义）；修正 RESEARCH 中关于 `ChunkMap.tick` 更新追踪视图的错误描述。**Round 5（2026-12-21）**：新增每实体有效重力缓存 `EffectiveGravityCache`（持有实体实例与维度校验、TTL 可配置 `cacheTtlTicks` 默认 20、0 关闭；缓存过期时间取“状态剩余持续时间”和“当前 tick + TTL”的较小值）；状态变更/默认层变更/provider 注册注销/配置重载/激活/实体加入或离开/玩家退出时失效，20 tick 扫描清理已卸载实体的缓存项；`GravityService` 新增 `invalidateEffectiveState(Entity)` 与 `invalidateAllEffectiveStates()`，供依赖外部状态的 provider / 监听器主动失效。**Round 6（2026-12-21）**：高速跳过改为“保留 `ChunkMap.move` 实体追踪循环、在 `getLastSectionPos()` 调用前取消玩家票移动”的注入方式；跳过期间用非持久自定义运行时 `TicketType` 在玩家当前区块添加 radius=2 锚点票（level 31，中心 entity-ticking；5×5 局部加载气泡），跨区块移动锚点，并在停下/关闭跳过/旁观/传送确认/换维度/退出/服务器停止时释放；`TicketType` 通过嵌套 holder 延迟初始化，避免单测触发 Minecraft Bootstrap；新增 `onDimensionChanged`、`onServerStopping`；双端服务端启动通过。
- **Round 7（2026-12-21，用户 m03417 的失重/掉落物/预设反馈）**：新增 `EntityMixin` 对 `Entity.tick` 的 HEAD 注入与 `GravityManager.applyZeroGravityLift`：有效重力为 0 且实体在地面、非旁观/乘客/睡眠/创造飞行且无 `NoGravity` 时，给 `deltaMovement.y` 至少设为配置 `zeroGravityLift`（默认 0.05 格/tick），使 Living/非 Living 及掉落物离开地面后按零重力自由漂浮；客户端通过 LivingEntity 的 `GRAVITY` 属性 modifier 或非生物同步快照判断零重力；新增纯逻辑类 `ZeroGravityLift` 与单测。`GravityConfig` 新增 `zeroGravityLift` 与 `presets` 自定义预设置（可覆盖内置预设或新增；含 factor/可选 dragMode/jumpMode/fallDamageMode 解析、清洗与日志警告），`GravityPresets.all()/byId()` 合并自定义预设；新增 `GravityOptionParser` 与命令 `options` 参数：`state <targets> preset|custom ... options <opts> [priority]`、`default global|dimension preset|custom ... options <opts>`；`/gravityphysicslib state` 的成功提示注明实体级状态不作用于之后新生成的实体，提示改用 default 默认层（全局/维度默认层及新实体即时属性应用已存在）。文档 `README.md`、`docs/API.md` 同步更新。
- **构建验证**：`mc_gradle` 执行 `build` 成功（最近一次为 Round 7 失重/预设改动后，2026-12-21），产出 Fabric 与 NeoForge 两个 0.1.0-alpha jar（名称见 README）；43 个 common 单测通过（物理/预设/options 7、配置加载/清洗/自定义预设 4、区块跳过状态机 9、有效重力缓存 5、管理器选项 3、命令选项解析 3、存档数据/默认层/选项编解码 6、失重判断 3、同步负载 3）。此前另以 26.4.1 依赖组合（Architectury 23.3.4、Fabric API 0.170.0+26.4.1、NeoForge 26.4.1.4-beta）在线构建成功，生成 `MC26.4.1` 命名的独立产物（26.4.1 暂缓，Round 7 未重跑）。
- **运行验证（2026-12-21，发生在 Round 2 命令/默认层/跳过改动之前）**：Fabric 26.4（Fabric Loader 0.20.1 / Fabric API 0.169.4+26.4）与 NeoForge 26.4（26.4.0.32-beta）服务端均成功启动并无报错保存 `gravityphysicslib/world.dat`；修复了 `GravityWorldData.TYPE` 静态初始化顺序导致的保存 NPE。Fabric 端经 RCON 烟测（旧命令树）：`status`、`activate`、`state ... preset/custom/clear`、`reload`、`save-all` 均返回成功；重力启用后盔甲架从 y=200 持续加速下落（间隙位移 3.35→23.75→35.05 格），并成功执行了 `moon`/`custom 0.0` 状态切换（未做精确加速度标定，0g 时实体原有速度未被清零）。冒烟脚本与日志在 `tools/rcon_smoke.py`、`tools/rcon_smoke.log`。新增 3 个投射物阻力 Mixin 与 EntityEvent.ADD 后，双端服务端再次启动通过、无 Mixin 注入报错。Fabric 与 NeoForge 在 Minecraft 26.4.1 下（Fabric API 0.170.0+26.4.1、Architectury 23.3.4、NeoForge 26.4.1.4-beta）服务端均启动成功（`Done (0.660s)` / `Done (0.263s)`），模组正常初始化。
- **客户端启动验证（2026-12-21，Round 2 改动之前）**：Fabric 26.4 `runClient` 通过 Loom 启动，成功进入单人世界；客户端日志显示 `Registering S2C receiver with id gravityphysicslib:gravity_sync`、`common initialized`；游戏内执行 `/gravityphysicslib status` 返回“未启用/默认重力系数=1.0/阻力=OFF/跳跃=REALISTIC/摔落伤害=CALIBRATED/高速区块跳过=是”；除离线开发账号的认证/Realms 警告外无模组错误。
- **尚未验证 / 未完成**：Round 7 的失重离地/自由漂浮、新掉落物经全局/维度默认层继承、自定义预设与命令 `options` 参数的实机验证（验证由用户负责）；新命令（`enable confirm`、`query`、`default`）、维度/全局默认层的实际运行与存档重载、传送确认 Mixin 的实机注入；客户端实机中的重力手感/预测与客户端 S2C 同步实际观察；同一份构建产物在 26.4 与 26.4.1 之间的跨版本运行（目前是两个版本各自构建并分别启动服务端验证）；高速移动跳过区块与鞘翅/烟花配合的实际行为与边界（已做状态机单测与双端启动，未验证真实玩家高速移动、锚点票切换与无区块期间碰撞/落地）；有效重力缓存的运行期性能与 TTL 行为（仅单测）；其他非生物实体逐类适配；更完整的性能/多人验收。API 用法示例见 `docs/API.md`，M0 注入点与研究记录见 `docs/RESEARCH.md`。
- **已知限制**：NeoForge 元数据暂用 `All Rights Reserved` 作为 license 占位，待用户确定；高速跳过的 `ChunkMap.move` 在实体追踪循环后取消剩余部分（保留实体追踪），并用玩家当前区块的 5×5 非持久锚点票保持中心 entity-ticking，以支持鞘翅/烟花；旧起点 ticket 在停下前保持（途经区块不 ticket 加载），`ChunkMap.tick` 每 tick 更新客户端区块追踪视图；无区块期间的碰撞/落地仍依赖原版逻辑（可能穿过未加载地形），需继续设计与验证；`highSpeedThreshold=1.0` blocks/tick 的合法高速移动（如鞘翅）也会触发跳过，需配合配置与实机验收；新传送重置依赖 `handleAcceptTeleportPacket` 注入，尚未实机验证；失重自动离地仅在实体落地时于 `Entity.tick` 开头加向上初速 `zeroGravityLift`，实机手感/客户端预测未验收；实体级 `state` 状态不继承给之后新生成的实体，需通过 `default global|dimension` 默认层覆盖未来实体（含新掉落物）；有效重力缓存默认每实体最多 20 tick 后重新解析，依赖外部状态的 provider/`GravityComputeEvent` 监听器需要调用失效 API 或等待 TTL 才能看到变化；RCON 烟测的 `stop` 后 Gradle dev 进程偶有挂起但存档已保存；NeoForge 26.4.1 开发启动时出现旧 mod 列表的版本差异警告（architectury 23.2.3 → 23.3.4、neoforge 26.4.0.32-beta → 26.4.1.4-beta），不影响启动，需后续清理开发运行目录确认。
- **注意**：当前实现是 alpha，不代表 M0–M6 全部验收通过；用户已接管实机验证（m02367），后续由助手继续补代码与单测。

## 2. 物理模型（设计草案）

### 2.1 单位与常量

- 约定：`1 block = 1 m`，`1 tick = 0.05 s`。
- 现实标准重力：`g = 9.81 m/s² = 9.81 × 0.05² blocks/tick² = 0.024525 blocks/tick²`。
- 原版生物重力属性 `gravity` 默认 `0.08 blocks/tick²`（≈32 m/s²；范围 -1~1，见 [Minecraft Wiki](https://minecraft.wiki/w/Attribute#Gravity)）。
- 换算系数：`0.024525 / 0.08 = 0.3065625`。
  - 若用属性 modifier（`ADD_MULTIPLIED_TOTAL`）：量 = `0.3065625 - 1 = -0.6934375`，需以实体属性基础值为准动态计算。
  - 注意：属性范围上限 1 blocks/tick²，超出范围的"超高重力"需走非属性路径；常规预设都在范围内。

### 2.2 重力状态（GravityState）草案

统一用 `factor` 表示相对地球重力的倍数（1.0 = 地球），可选方向向量（本期固定为 -Y，向量留扩展位）：

| 预设 | factor | m/s² | blocks/tick² |
|---|---|---|---|
| `VANILLA`（原版） | 0.08 / 0.024525 ≈ 3.2619 | ≈32（生物默认） | 0.08 |
| `EARTH` | 1.0 | 9.81 | 0.024525 |
| `MOON` | ≈0.1651 | 1.62 | ≈0.00405 |
| `MARS` | ≈0.3782 | 3.71 | ≈0.00927 |
| `JUPITER` | ≈2.5270 | 24.79 | ≈0.06198 |
| `ZERO_G`（失重） | 0 | 0 | 0 |
| `CUSTOM` | 任意 ≥0（或带符号，符号=反向，后期） | — | — |

状态语义：
- 一个状态 = 重力强度（factor）+ 物理选项（`GravityOptions`：阻力模式、跳跃模式、摔落伤害模式）。**每状态选项已实现**：字段为 null 时继承全局配置，非 null 时覆盖该状态的物理模式；命令可用 `options drag=...`（`jump=...`、`fall=...`）为单个预设/自定义状态设置选项（不写 `options` 时预设使用其配置选项、内置预设为 `INHERIT`）；配置文件的 `presets` 可为预设配置默认选项，也可通过 API、provider 或 `GravityComputeEvent` 设置 `state.withOptions(...)`。
- 优先级分层（高→低）：**实体个人状态 > 区域/来源 provider > 维度默认 > 全局默认 > 原版**。
- 支持持续时间（ticks）与永久状态；服务端计时清除。
- 状态存储：当前使用原版 `SavedData`（存档级 active、实体状态、全局/维度默认，`data/gravityphysicslib/world.dat`）；客户端非生物状态走 S2C payload；持久化开关可配置。

### 2.3 现实重力带来的连锁问题（逐个给方案）

| 问题 | 现状 | 方案（草案） | 阶段 |
|---|---|---|---|
| 重力大小 | 生物走 `gravity` 属性；非生物各自实现（掉落物约 0.04、箭约 0.05 等） | 生物优先属性 modifier（可同步）；非生物逐类拦截或统一注入点 | M3/M5 |
| 空气阻力 | 每 tick 乘 0.98，产生终端速度 | **默认无空气阻力（用户已定）**；可配置保留原版 0.98 阻力或真空模式；无阻力下终端速度无穷大，需限速/区块跳过配套 | M3 |
| 跳跃 | 玩家初速 0.42 blocks/tick，与原版重力配套 | **跳跃随重力变化（用户已定）**：默认保持起跳初速、由 g 决定高度（h≈v²/(2g)）；另留“保持原版跳高高度的手感模式”可配置。M0 核对 26.4 跳跃入口与客户端预测后再定数值 | M3 |
| 摔落伤害 | 按 `fallDistance`（3 格起） | **随重力校准（用户已定）**：按撞击速度等效落差 `h_eq = v_impact² / (2 × 0.08)` 再套原公式；失重自然为 0 | M3 |
| 失重（0g） | 与 `setNoGravity(true)` 语义有差异 | 研究两者差异，优先用重力=0 的物理方式；必要时组合 no-gravity 标志 | M3 |
| 客户端预测 | 玩家移动客户端预测 + 服务端校验 | 服务端权威；状态变化发包同步；属性 modifier 用原版属性同步 | M3 |
| 流体/梯子/鞘翅/骑乘 | 原版特殊移动逻辑 | 重力只作用于自由下落路径，特殊状态保持原版 | M3 |
| 高速移动区块加载 | 原版以玩家为中心加载/保持区块 | **用户要求**：高速移动时跳过途经区块加载，停下后再加载附近区块。M0 研究 26.4 的 chunk ticket/加载路径、移动预测与服务端校验；需自定义“高速”阈值、停下判定、无区块期间碰撞/落地处理、客户端表现，并与默认无阻力联动 | M3.5 |
| 其他模组冲突 | 可能有其他重力模组/反作弊 | 属性 modifier 用唯一 UUID；可配置禁用其他实体类型；文档提示 | M6 |

### 2.4 开工前必须验证的原版行为（不凭记忆写 API）

1. 26.4 中 `gravity` 属性对哪些实体生效、如何读取、客户端是否自动同步（`ClientboundUpdateAttributesPacket` 相关）。
2. 非生物实体（`ItemEntity`、`Projectile`/箭、经验球、下落实体、TNT 等）各自的重力/阻力常量与统一拦截点（是否存在 `Entity.getGravity()` 这类方法）。
3. `setNoGravity(true)` 与 `gravity = 0` 的差别（对玩家、生物、非生物分别看）。
4. 玩家移动服务端校验逻辑（对重力变化是否敏感）、跳跃入口、摔落伤害入口。
5. 空气阻力与重力的计算顺序、终端速度公式。
6. 26.4 源码与 26.4.1 同名成员是否一致（软兼容验证点）。
7. Architectury API 23 的 `AttachmentRegistry` 与网络 API 精确签名（从官方文档/参考核对，不写死）。

### 2.5 高速移动区块跳过（用户特别要求，已部分实现，待实机验收）

- 需求：玩家高速移动时**不加载途经区块**；玩家**停下后**才加载附近区块。
- 已确认理解：这是延迟/跳过途经区块加载，不是预加载；移动期间没有区块数据，无法直接读取地形碰撞，需自定义高速移动、落地检测与停下判定。
- M0 研究点：26.4 区块加载/卸载入口与 ticket 机制；玩家移动与区块加载的绑定点；客户端移动预测、服务端校验、反作弊；如何检测“停下”（速度阈值/持续时间）；移动期间允许的碰撞处理与越界保护；与服务端实体重力、无阻力自由落体的关系。
- 验收方向：高速穿越地图时日志/区块计数显示途经区块未加载；停下后附近区块恢复加载；无掉入未加载区域或穿墙；多人环境下其他玩家正常。
- **当前实现（Round 6）**：`ChunkSkipTracker` 只按水平位移（x/z）测速；`ChunkMapMixin` 在 `ChunkMap.move(ServerPlayer)` 的实体追踪循环之后、`getLastSectionPos()` 调用之前取消剩余票移动，`shouldSkipChunkMove` 会在取消前判断是否达到高速阈值，使正常移动的第一个高速 tick 也被跳过；`ServerGamePacketListenerImplMixin` 在 `handleAcceptTeleportPacket` 调用 `handlePlayerPositionChange` 前重置 tracker，避免传送被误判。跳过期间 `GravityManager` 用非持久自定义 `TicketType` 在玩家当前区块维护 radius=2（level 31，中心 ENTITY_TICKING + 5×5 局部加载）锚点票，跨区块时替换；停止达到 `stopTicks` 后由 `tickTransit` 调用 `chunkSource.move` 恢复加载并释放锚点；关闭跳过/旁观/传送确认/换维度/退出/服务器停止也会释放。
- **尚未解决**：正常视距玩家票仍停留在开始跳过处，旧起点区块在停下前保持加载；无区块期间的碰撞/落地/越界保护未实现自定义逻辑；锚点 5×5 局部加载与旧起点视距加载同时存在，“不加载途经区块”因此是“不推进玩家视距票、不加载途经区块”，不是全程只加载 5×5；鞘翅与烟花配合、多人和实机验收尚未完成。这些必须在后续里程碑继续处理。

## 3. 对外 API 草案

包布局：`github.yifei.gravityphysicslib.api`（稳定）与 `github.yifei.gravityphysicslib`（内部实现）。

> 名称与签名均为草案，开工前用参考文档核对后才落代码。

- `GravityState`：id、factor、priority、options（record，四参；保留三参构造并默认 `GravityOptions.INHERIT`）；`withPriority` 保留 options，`withOptions` 替换物理选项；内置预设常量（`GravityPresets.EARTH` 等）。
- `GravityVector`：方向 + 强度（本期只用竖直向下；留给方向性重力）。
- `GravityService`（平台无关接口）：
  - `GravityState getEffectiveState(Entity)`
  - `GravityVector getEffectiveGravity(Entity)`
  - `void setEntityState(Entity, GravityState, int priority)` / `setEntityState(Entity, GravityState, int priority, int durationTicks)`
  - `void clearEntityState(Entity, int priority)`
  - `void registerProvider(GravityProvider)` / `unregisterProvider(...)`
  - 维度默认：`getDimensionDefault(Level)` / `setDimensionDefault(Level, GravityState)` / `clearDimensionDefault(Level)`
  - 全局默认：`getGlobalDefault(Level context)` / `setGlobalDefault(Level context, GravityState)` / `clearGlobalDefault(Level context)`
- `GravityProvider`：`priority()` 是层优先级，`resolve(Entity)` 返回 `Optional<GravityState>`；返回状态自带的 priority 会被 provider priority 替换。多个 provider 按 priority 降序查询，同优先级先注册者胜出。
- 事件（Architectury `Event<T>` 风格）：
  - `GravityChangeEvent`（实体状态即将变化，可取消/修改）
  - `GravityComputeEvent`（解析有效重力时触发，可修改；结果会随有效重力缓存保存，最多缓存 `cacheTtlTicks`，外部输入变化时需主动失效）
- 已实现命令（权限 `Permissions.COMMANDS_GAMEMASTER`）：`/gravityphysicslib enable`（提示不可关闭；`enable confirm` 才激活，`activate confirm` 为兼容别名）；`status`；`query [target]`；`reload`；`state <targets> preset <name> [options <opts>] [priority] | custom <factor> [options <opts>] [priority] | clear [priority]`；`default global|dimension preset <name> [options <opts>] | custom <factor> [options <opts>] | clear`（维度命令作用于命令所在维度）。`<opts>` 为逗号分隔 `drag=off|vanilla|inherit`、`jump=realistic|constant_height|inherit`、`fall=calibrated|vanilla|inherit`，整体 `options inherit` 表示全部继承。
- 激活与默认（用户已定）：未激活的存档保持原版；执行 `enable` 后该存档写入不可逆锁定状态并默认应用真实重力（EARTH、无阻力、跳跃/摔落随重力校准）；以 GravityPhysicsLib 为前置的模组存在时，该存档默认真实重力（通过 mod 元数据检测依赖）。
- 配置草案：默认状态 `VANILLA`；跳跃模式、摔落伤害模式、阻力模式（默认 OFF）、持久化开关、可作用实体类型、高速移动区块跳过开关与阈值；已实现 `zeroGravityLift`（失重落地向上初速，默认 0.05，0 关闭）与 `presets`（自定义/覆盖预设）。实体级状态不继承给未来实体；未来实体通过 `default global|dimension` 默认层生效。
- API 稳定性：`api` 包做 SemVer；通过 `GravityPhysicsLibApi` 入口暴露服务，不依赖 loader 专有类型；其他模组可 `compileOnly` 依赖并做软依赖检测。

## 4. 代码结构（当前实现）

```
GravityPhysicsLib/
├── common/      # API、配置、状态解析、命令、持久化/tick 逻辑、Mixin
├── fabric/      # Fabric 入口与 fabric.mod.json
├── neoforge/    # @Mod 入口与 neoforge.mods.toml
├── build.gradle / settings.gradle / gradle.properties / gradlew
├── docs/        # PLAN.md、VERSIONS.md、DUPLICATE-CHECK.md、RESEARCH.md（开工后）
└── README.md
```

- 跨平台壳：Architectury API（注册、事件、网络、数据附件、命令）。
- 物理注入点（当前全部放在 `common` 的一小组共享 Mixin）：`Entity` 重力与阻力、`LivingEntity` 摔落伤害、`ExperienceOrb`/`AbstractMinecart`/`AbstractArrow`/`ThrowableProjectile`/`LlamaSpit` 阻力、`ChunkMap` 移动入口、`ServerGamePacketListenerImpl` 传送确认；其余以原版属性 modifier 实现。区块跳过状态机独立为纯 Java `ChunkSkipTracker`，附单元测试。
- 高速移动区块跳过：独立的移动/区块加载协调模块；具体入口按 M0 结论落地，客户端与服务端表现分开验证。
- 客户端：属性 modifier 依赖原版同步；自定义状态用 payload 同步。登录/重生/换维度/实体加载均需同步路径。
- 性能：每实体有效重力缓存（Round 5 已实现），在 TTL（默认 20 tick）到期或状态/默认层/provider/配置/实体变化时失效；tick 计时器按需遍历；热路径不分配对象（以 26.4 实际入口为准）。

## 5. 里程碑

| 阶段 | 内容 | 产出 |
|---|---|---|
| **M0 调研** | 验证 26.4 注入点/属性/非生物实体/同步/`AttachmentRegistry`；**26.4 区块加载/移动预测机制（2.5）**；核对 26.4 与 26.4.1 差异；镜像与依赖解析成功 | `docs/RESEARCH.md`，钉选版本表 |
| **M1 骨架** | 用 Architectury 官方模板生成器（generate.architectury.dev）或按官方 Setup 落地 `common`/`fabric`/`neoforge`；接 NeoForge 镜像；双端 `build` 通过、`runClient`/`runServer` 可启动 | 可构建空模组 |
| **M2 核心与 API** | 常量/预设、`GravityState`、状态解析（优先级 + provider）、**存档级不可逆激活与依赖模组默认规则**、配置、命令、同步通道；纯计算单测（换算、倍率、跳跃） | 可查询/切换状态，尚无物理效果 |
| **M3 实体与玩家现实重力** | 生物 + 玩家：应用 Earth 1g；跳跃/摔落随重力校准；**默认无阻力**（可配置）；失重（0g）；双端同步与预测 | 玩家和生物可现实重力下落、切失重 |
| **M3.5 高速移动区块跳过** | 按 2.5 方案实现不加载途经区块、停下后加载附近区块；客户端/服务端/多人验证 | 高速移动不加载沿途区块 |
| **M4 多状态系统完善** | 预设与自定义倍率、持续时间、优先级叠加、持久化、维度/全局默认、provider API | API 可供其他模组接入 |
| **M5 非生物实体** | 掉落物、弹射物、经验球、下落实体等逐类适配（按 M0 结论） | 全实体覆盖 |
| **M6 验证与发布** | 26.4 与 26.4.1 × Fabric 与 NeoForge × 客户端与服务端；性能与冲突测试；**高速区块跳过与不可逆激活验收**；API 文档与 README | 可发布产物与验证报告 |

## 6. 验收标准（草案）

- `common`/`fabric`/`neoforge` 构建成功；**26.4 与 26.4.1** 均可加载运行（若做不到，记录差异并给出双构建退路）。
- 默认未激活存档保持原版；`enable` 后单存档生效且不可关闭；带依赖模组的存档默认真实重力。
- `EARTH` 状态下默认无阻力时，实体自由落体加速度符合 0.024525 blocks/tick²（无阻力下速度无上限，需另设保护并记录测试边界）；`ZERO_G` 状态下无重力加速度、无摔落伤害。
- 跳跃高度、摔落伤害随重力按约定变化。
- 高速移动时途经区块未加载，停下后附近区块恢复加载。
- 状态切换即时生效；多人游戏中状态同步、无橡皮筋；重登/重启后持久状态正确恢复（若启用持久化）。
- 跳跃与摔落伤害模式按配置生效。
- 非生物实体按范围要求受重力状态影响。
- 纯计算单测通过；API 使用示例（另一个测试模组/集成测试）可成功读取与设置状态。
- 热路径无明显性能回退（大量实体基准测试）。

## 7. 风险与未决问题

- **26.4.1 兼容**：官方 Architectury 文档显示 23.3 针对 26.4.1，26.4 用 23.2.x；同一 jar 能否两版通用需实测；Mixin 与访问原版类成员在两版间可能不同。
- **NeoForge 仅 beta**：26.4 线全为 `-beta`，且每日更新；固定版本，不追最新。
- **NeoForge Maven 离线**：依赖 `maven.creeperhost.net` 镜像，镜像可能失效。
- **玩家移动预测**：重力改动与客户端预测、反作弊、服务端校验的交互需 M0 读源码确认；橡皮筋是最主要体验风险。
- **原版机制不确定点**：非生物实体的重力是否有统一入口；`setNoGravity` 与属性 0 的差异。
- **与其它模组冲突**：重力模组、物理模组、移动类模组；属性 modifier 与 Vanilla 同步的互动。
- **名称查重**：`GravityPhysicsLib` 在本次 Modrinth / CurseForge（CFFidget）/ GitHub / 网页精确检索中未发现同名项目；同领域已有 Gravity Changer Unofficial Port、Gravity API、Endless Gravity 等竞品，基岩版有近名附加包 `Gravity Physics`，发布前复核并带副标题说明（见 [DUPLICATE-CHECK.md](DUPLICATE-CHECK.md)）。
- **高速移动区块跳过**：涉及区块 ticket、移动预测、服务端校验、反作弊与客户端渲染/碰撞；实现难度和兼容风险高，需在 M0 验证后给出可行方案与退路；可能与“无阻力自由落体”叠加导致极高速度，需要保护与测试。
- **存档级不可逆激活**：状态若丢失会破坏“不可关闭”约束；需持久化与备份/异常恢复策略；服务端配置修改不应绕过存档锁。
- **"现实重力"的默认行为**：已确认默认原版、命令启动单存档不可关闭、依赖模组默认真实重力；风险在于玩家误操作与服务器管理，需要二次确认与文档提示。
- **性能**：实体数量大时每个 tick 的注入开销；需缓存与可配置性。
- **方块重力**：明确不在本期；若后续要加，按此前分析属于新子系统（触发、实体化、存档、链式下落性能），需单独立项。

## 8. 决策记录与待确认项

### 8.1 已确认（2026-12-21，用户）

1. 默认保持原版；命令启动“现实重力模式”，单存档生效且开启后不可关闭；以 GravityPhysicsLib 为前置的模组在该存档默认直接现实重力。
2. 跳跃、摔落伤害随重力校准。
3. 默认无空气阻力。
4. 实体范围包括非生物实体。
5. 名称 `GravityPhysicsLib`（ID `gravityphysicslib`、包 `github.yifei.gravityphysicslib`）；查重结果见 [DUPLICATE-CHECK.md](DUPLICATE-CHECK.md)。
6. 高速移动时跳过途经区块加载，停下后加载附近区块（详见 2.5，方案待 M0 验证）。

### 8.2 仍待确认（不阻塞 M0/M1，但需在对应里程碑前定）

1. **预设清单**：`VANILLA/EARTH/MOON/MARS/JUPITER/ZERO_G/CUSTOM` 是否足够；是否要更多天体或“现实方向”预设。
2. **状态来源**：除命令/配置外，是否需要区域（半径）、维度默认、药水/物品；还是留给其他模组通过 API 实现。
3. **持久化**：个人重力状态是否跨重登/重启保留（建议保留、可配置）。
4. **配置界面**：ModMenu/配置屏幕，还是命令 + 配置文件即可。
5. **方向性重力**：继续排除在本期之外，还是列入远期。
6. **高速移动细节**：“高速”的触发条件、停下判定、落地/碰撞处理、是否仅跳过部分区块、客户端预测一致性。
