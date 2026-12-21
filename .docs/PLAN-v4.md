# GravityPhysicsLib 第四阶段规划（v4）：零重力行为完善、视觉翻滚与性能

> 状态：已完成并发布。本文档位于仓库 `.docs/`，不被 `.gitignore` 忽略。
> 前置：v2 已实现零重力基础三维推力、终端速度、重力区域与加速度单位；v3 已实现无输入生物的服务端自主漂移（`aiStep` 末尾注入）与配置 `zeroGravityMobWander`。

## 1. 目标

- 让零重力下的 `Mob` 不再只靠周期性随机漂移：当原版 AI 已持有目标且目标在 32 格内时，以目标方向做三维追踪，并对前方方块做候选方向避障。
- 不同移动类型的生物使用不同速度/推力档位（地面、飞行、水生）。
- 失重下非玩家活体在客户端显示翻滚/俯仰视觉姿态，并可用配置 `zeroGravityTumbling` 关闭；不改变玩家相机、碰撞箱或服务端权威移动。
- 对零重力、区域解析、客户端同步等热路径做性能审计与低风险优化。
- 同步测试、文档、规划、双端构建与发布，并用服务端 RCON 冒烟确认新增 Mixin/同步协议不会破坏专用服务器运行。

## 2. 设计

### 2.1 目标追踪与避障

- 纯逻辑类 `ZeroGravityMobSteering`：
  - `Mobility { GROUND, FLYING, AQUATIC }`，通过 `FlyingPathNavigation` / `WaterBoundPathNavigation` 分类（水生优先）。
  - 最大速度：地面 `0.28`、飞行 `0.35`、水生 `0.22` 格/tick；推力倍率：`1.0 / 1.2 / 0.85`。
  - `avoidanceDirections(dx, dy, dz)` 返回最多 8 个归一化候选方向（首选原方向，其后向上、左右、斜上、向下）。
  - `PURSUIT_RANGE = 32.0`、`PURSUIT_STOP_DISTANCE = 0.75`。
- `GravityManager.applyZeroGravityFlight`（`LivingEntity.travel` HEAD）：
  - 先做轻量排除（乘客、旁观、睡眠、鞘翅、水/熔岩、创造飞行）和 `zeroGravityThrust` 配置检查。
  - 若 `Mob` 非 `NoAI` 且已有合法目标（存活、非旁观、同维度、≤32 格），计算目标中心方向；用 `level.clip(new ClipContext(from, to, Block.COLLIDER, Fluid.NONE, mob))` 对候选方向探测（探测距离 `max(1.25, bbHeight*0.5 + 0.5)`），选择首个 `MISS` 方向，按档位限速/限加速度移动，目标中心 0.75 格内停止推进。
  - 无目标时沿用已有输入推力公式：视线 × `input.z` + yaw 左向 × `input.x` + jump/shift 垂直；玩家上限 0.8，生物按档位限速。
- `applyZeroGravityMobDrift`（`LivingEntity.aiStep` TAIL）：保留无输入空闲冲量，按移动档位限速，并通过同一候选方向避障；先排除非 `Mob`、关闭配置、`NoAI` 等再进行状态解析。
- 不主动新增仇恨/目标；不接管 `NoAI`、旁观、乘客等实体；不实现完整三维寻路。

### 2.2 失重视觉翻滚

- 客户端纯逻辑 `ZeroGravityTumble.angles(uuid, ageInTicks)`：按 UUID 种子确定性生成绕 Z 的持续 roll（0.8–2.6°/tick）、±48° 内的 pitch 摆动和 ±18° 内的 yaw 摆动；`wrapDegrees` 归一化到 `[-180, 180)`。
- 客户端渲染状态通过接口 `TumbleRenderState` 扩展 `LivingEntityRenderState`：`tumbling`、`tumblePitch`、`tumbleRoll`、`tumbleYaw`。
- `LivingEntityRendererMixin.extractRenderState` TAIL：仅当 `zeroGravityTumbling=true`、非玩家、存活、未死亡、非睡眠、非鞘翅、非乘客、非旁观、非自动旋转攻击、无睡眠姿态且 `GravityManager.isZeroGravity(entity)` 时激活并计算角度。
- `LivingEntityRendererMixin.setupRotations` TAIL：围绕碰撞箱中心 `boundingBoxHeight/2` 平移，依次绕 `Axis.XP`、`Axis.ZP`、`Axis.YP` 旋转 pitch/roll/yaw，再平移回来。只改变视觉渲染姿态。
- 客户端 Mixin 仅注册在 `common/src/main/resources/gravityphysicslib.mixins.json` 的 `client` 列表（`LivingEntityRendererMixin`、`LivingEntityRenderStateMixin`），服务端不加载客户端类。

### 2.3 零重力状态同步

- `GravitySyncPayload.Entry` 增加 `zeroGravity` 布尔字段（位于终端速度字段之后），保留 5 参/4 参兼容构造；协议布局更新为：顶层默认终端速度、数量、每个 Entry 的 UUID、customGravity、自定义重力值（仅 custom 时）、noAirDrag、terminalVelocity 可选值、`zeroGravity`。
- `GravityManager.buildClientSnapshot` 为 512 格内每个实体只解析一次有效状态；Living 零重力实体也进入快照（即使没有自定义重力/终端覆盖），并携带 `zeroGravity`。`ClientGravity` 保存该标志；客户端 `isZeroGravity` 优先读取同步项，缺少同步项时活体回退到 `GRAVITY` 属性 modifier。

### 2.4 性能优化

- `GravityWorldData.StoredZone` 新增零分配 `contains(x, y, z)`；`resolveState` 先按优先级和包含关系选出获胜区域，只对获胜区域调用一次 `toState`，不再每次区域判断都构造 `GravityZone`。
- 客户端同步每个实体只调用一次 `getEffectiveState`，避免重复解析状态。
- 零重力钩子（自动离地、自由移动/追踪、空闲漂移、终端速度）先检查便宜标志/配置/排除条件，再解析零重力状态；空闲漂移只对 `Mob` 且满足配置/存活/排除条件后解析状态。
- 避障候选射线只对零重力且有目标或触发空闲冲量的生物执行。

### 2.5 配置与兼容

- `GravityConfig.Settings` 末尾新增第 16 组件 `zeroGravityTumbling`（默认 `true`）；新增 15 参兼容构造，保留 14 参与 12 参旧构造；`Data` 默认写入 `zeroGravityTumbling=true`，`fromData` 透传。
- 所有旧存档字段保持 optional 兼容；`GravitySyncPayload` 的 wire 布局已变化，本模组客户端与服务端必须同版本（客户端和服务端均需安装本模组）。

## 3. 实施清单

1. 新增 `ZeroGravityTumble`、`ZeroGravityMobSteering` 与单元测试。
2. 更新 `GravityConfig`、`GravitySyncPayload`、`GravityWorldData`、`GravityManager`、Mixin 配置与客户端渲染 mixin。
3. 更新 `GravityConfigTest`、`GravitySyncPayloadTest`、`GravityWorldDataTest`，新增 `ZeroGravityTumbleTest`、`ZeroGravityMobSteeringTest`。
4. 更新 README、API.md、COMMANDS.md 与本规划文档。
5. 运行 `mc_gradle build --no-daemon --offline`、单测与 NeoForge 服务端 RCON 冒烟；客户端渲染姿态由使用者实机验收。
6. 提交并推送 main，更新 Maven `maven` 分支与既有 Release `v0.1.0-alpha` 资产。

## 4. 关键风险与限制

- 目标追踪位于 `travel` HEAD，重写 `travel` 且不调用父类实现的生物（如恶魂）可能不会进入追踪分支；其 `aiStep` 末尾空闲漂移仍然生效。此限制需在文档与交付说明中明确。
- 服务端避障每 tick 最多 8 次短射线，仅零重力且活跃追踪/冲量时触发；未做 JFR/服务器 tick 压测，实机性能需在生物密集场景确认。
- 客户端翻滚 mixin 通过 `"client"` 列表发布，编译与单测无法覆盖客户端混合注入；需要客户端启动与实机验收。
- 玩家相机滚转、物理姿态/碰撞箱旋转与完整三维寻路不在本阶段范围内。

## 5. 验证记录

- `mc_gradle build --no-daemon --offline`：BUILD SUCCESSFUL（17 tasks，7 秒）；`common` 共 13 个测试类、58 个单测、0 failures/errors（含新增 `ZeroGravityTumbleTest` 3 项、`ZeroGravityMobSteeringTest` 3 项、`GravityWorldDataTest` 的 `StoredZone.contains` 断言）。
- NeoForge 26.4 开发服务端 RCON 冒烟：`reload` 读取含 `zeroGravityTumbling` 的配置成功；`status` 仍显示终端速度与区域字段；`default global preset zero_g` 下僵尸 6 秒位移 0.54 格、恶魂 4.87 格，`query` 返回 `zero_g`，全部检查通过；服务端日志无 Mixin/异常错误，正常 `stop` 并恢复测试前 `server.properties`、清理测试存档与临时脚本。
- NeoForge 26.4 开发客户端启动验证：客户端成功进入世界，`LivingEntityRendererMixin`/`LivingEntityRenderStateMixin` 未出现注入错误或崩溃；视觉翻滚的实际观感与多人同步仍需使用者实机验收。
- 发布记录：main 提交 `a556a62`（`Add zero-gravity tumbling and mob steering`）；Maven `maven` 分支提交 `cd10a7c`（Fabric/NeoForge jar、sources、POM 与校验和，共 40 个文件，raw jar/POM URL 均返回 HTTP 200）；GitHub Release `v0.1.0-alpha` 的 tag 指向 `a556a625f7b6a0189c781681bedd7ecb7643ccd6`，资产为 Fabric jar 135509 bytes 与 NeoForge jar 135522 bytes。
