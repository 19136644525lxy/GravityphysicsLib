# GravityPhysicsLib 第二阶段规划（v2）

> 状态：功能实现、Fabric / NeoForge 双端冒烟验证、文档更新、main 推送、Maven `maven` 分支发布与 GitHub Release 资产更新均已完成。本文档位于仓库 `.docs/`，不被 `.gitignore` 忽略。
> 前置：v0.1.0-alpha 已具备现实重力激活、实体状态/默认层/provider、每状态物理选项、零重力离地漂浮、区块跳过、本地化与 Maven/GitHub 发布。

## 1. 本阶段目标（按顺序）

1. **加速度单位与设置**：命令、API、状态对象统一暴露 m/s²，同时保留原版 blocks/tick² 数值。
2. **扩充预设**：加入水星、金星、太阳、土星、天王星、海王星、冥王星。
3. **终端速度**：可配置最大下落速度，支持状态级覆盖、服务器/客户端一致钳制。
4. **重力区域/场**：持久化的“坐标 + 半径 + 重力状态 + 优先级”区域，接入现有优先级解析。
5. **零重力自由转向与生物活动**：在上述功能完成后实现玩家 6 自由度推力控制与生物零重力移动/行为。

## 2. 设计约定

### 2.1 加速度单位

- 内部仍使用 `factor`（相对地球 9.81 m/s²）与 blocks/tick²；`1 block = 1 m`、`1 tick = 0.05 s`。
- 新增换算：
  - `GravityPhysics.metersPerSecondSquaredForFactor(factor) = factor * 9.81`
  - `GravityPhysics.factorForMetersPerSecondSquared(mps2) = mps2 / 9.81`
  - `GravityPhysics.metersPerSecondSquared(blocksPerTickSquared)` 与 `GravityPhysics.blocksPerTickSquared(metersPerSecondSquared)`。
- `GravityState.metersPerSecondSquared()` 返回 factor × 9.81。
- 命令显示 `m/s²` 与 `blocks/tick²` 两个单位；设置仍保留 factor 语法，并新增单位标记 `mps2`：
  - `state <targets> custom <value> mps2 [options <...>] [priority]`
  - `default global|dimension custom <value> mps2 [options <...>]`
- `GravityService` 增加按加速度读取/设置的方法，以及带 duration 的设置重载。
- 非法值（NaN、无限、负值、超过 `40 × 9.81 m/s²`）统一按 factor 校验拒绝。

### 2.2 预设扩充

| id | 重力 (m/s²) | 说明 |
| --- | ---: | --- |
| `mercury` | 3.70 | 水星 |
| `venus` | 8.87 | 金星 |
| `sun` | 274.00 | 太阳表面 |
| `saturn` | 10.44 | 土星 |
| `uranus` | 8.69 | 天王星 |
| `neptune` | 11.15 | 海王星 |
| `pluto` | 0.62 | 冥王星 |

- 保留 `vanilla/earth/moon/mars/jupiter/zero_g`。
- `GravityPresets.all()` 继续合并配置自定义预设；命令补全自动生效。

### 2.3 终端速度

- 配置新增 `terminalVelocity`（blocks/tick，0 = 禁用，默认 0，范围 0..1000）。
- `GravityOptions` 增加 `Double terminalVelocity`（null = 继承全局配置；0 = 显式禁用）。
- 存储 `StoredState`/`StoredDefault` 增加可选 `terminalVelocity` 字段；自定义预设和命令 `options` 支持 `terminal=<数值>` / `terminal=inherit`。
- 每 tick 实际移动前（`Entity.move` HEAD，`@ModifyVariable`）将位移增量钳制到 `-terminalVelocity`，并把钳制后的速度写回 `deltaMovement`；只在存档激活时生效。
- 排除：水中/熔岩中、创造飞行/旁观者、鞘翅滑翔、乘客；客户端按同步的默认值与实体覆盖值应用相同钳制。
- 同步负载新增顶层默认终端速度与 Entry 级覆盖值；网络 codec 保持手写校验与上限。
- `status`/`query` 显示终端速度；API 提供当前生效终端速度读取。

### 2.4 重力区域/场

- 公开 API：
  ```java
  record GravityZone(String id, double x, double y, double z, double radius, GravityState state)
  ```
  `state.priority()` 即区域优先级；`GravityZone` 校验 id、有限坐标、正值半径。
- `GravityService`：
  - `List<GravityZone> getZones(Level level)`
  - `void setZone(Level level, GravityZone zone)`（按 id 新增或替换）
  - `boolean removeZone(Level level, String id)`
  - `void clearZones(Level level)`
- 解析顺序扩展为：config default → global default → dimension default → 实体状态 → 区域（按区域优先级）→ 注册的 `GravityProvider`（按 provider.priority() 降序，已存在语义不变）。
- 实体位于多个区域时取优先级最高者；同优先级按先解析者保留。
- 实体位置会变化，因此维度内存在区域时跳过有效重力缓存，保证跨边界立即生效。
- 持久化：`GravityWorldData` 增加可选 `zones`（按维度分组的 StoredZone 列表），旧存档缺省为空；变更标记 dirty 并刷新实体/客户端同步。
- 命令（当前维度）：
  - `zone list`
  - `zone add <id> <x> <y> <z> <radius> preset <name> [options <...>] [priority]`
  - `zone add <id> <x> <y> <z> <radius> custom <factor> [options <...>] [priority]`
  - `zone add <id> <x> <y> <z> <radius> custom <value> mps2 [options <...>] [priority]`
  - `zone remove <id>`
  - `zone clear`
  - 同 id 重复 add 视为替换。
- 区域 id 在当前维度内唯一，建议使用 `[a-z0-9_-]`；补全 `zone remove` 的 id。

### 2.5 零重力自由转向与生物活动（第四项之后）

- 玩家：零重力下移动输入由视线（yaw+pitch）决定，W/S 沿视线前后、A/D 横移、Space/Shift 升降；不依赖地面；保留现有碰撞与边界保护。
- 客户端/服务端使用相同推力模型（`LivingEntity.travel` HEAD 拦截）；网络同步服务端权威状态。
- 生物：零重力下使用其移动输入（`xxa`/`zza`/`jumping`）做简单三维推力，因此玩家/生物都能离地并按视线方向移动；不重写原版寻路与 AI，也不额外生成移动意图。
- 实现为三维平移推力（最大速度 0.8 格/tick、推力系数 `zeroGravityThrust` 默认 0.05），不包含身体滚转/俯仰姿态控制；验收：固定到零重力区域后，玩家与有移动输入的生物不再僵在地面。

## 3. 实施与测试顺序

1. 先写本规划文档（已完成）并确认 `.docs` 不被忽略。
2. 加速度换算与 API/命令显示 → 单元测试。
3. 预设扩充 → 补全/预设测试。
4. 终端速度：Options/Config/WorldData/Payload/Manager/EntityMixin/命令/语言 → 单元测试与 codec 测试。
5. 重力区域：GravityZone/Service/WorldData/Manager/命令/语言 → 单元测试。
6. 零重力自由转向与生物行为（已完成基本三维推力版本）。
7. 更新 README、API.md、COMMANDS.md、语言文件、测试计数；`mc_gradle build --no-daemon --offline`；双端构建与 Fabric / NeoForge RCON 冒烟；提交 main、更新 maven 分支与既有 Release 资产（不新建 Release）。

## 4. 关键风险

- 终端速度会影响鞘翅/烟花与客户端预测：必须明确排除条件并同步默认值与覆盖值。
- 区域解析与缓存：有空区域的维度绕过缓存；无区域时保持 TTL 优化。
- 存档兼容：所有新增字段必须可选并保留旧构造器/默认值。
- 零重力生物 AI 范围大：先提供稳定、可开关的行为，不承诺完整原版寻路等价。

## 5. 验证记录

- `mc_gradle build --no-daemon --offline`：BUILD SUCCESSFUL，Fabric / NeoForge 双端产物生成。
- `common` 单元测试：48 个测试通过（GravityPhysicsTest 8、GravityZoneTest 3、GravityConfigTest 4、ChunkSkipTrackerTest 9、EffectiveGravityCacheTest 5、GravityManagerOptionsTest 3、GravityOptionParserTest 3、GravityWorldDataTest 7、ZeroGravityLiftTest 3、GravitySyncPayloadTest 3），0 失败。
- NeoForge 26.4 与 Fabric 26.4 服务端 RCON 冒烟均输出 `ALL CHECKS PASSED`：status/query 显示 m/s²、终端速度与区域数量；`custom 3.71 mps2` 换算；超过 40 倍地球重力被拒绝；`terminal=0.1` 将 0.5 秒下落钳制在约 1 格（0.1 格/tick），非法 `terminal=2000` 被拒绝；区域按优先级覆盖/外部回退、`zone list/remove/clear`、reload 均通过。测试世界与临时 server.properties 已还原/删除。
- 终端速度结果通过 `@ModifyVariable` 在 `Entity.move` 头部钳制并写回 `deltaMovement`，避免终端速度移除后速度突变。
- 发布记录：main 提交 `abbfeef` 已推送；Maven `maven` 分支提交 `05699d1` 已更新（40 个文件）；既有 Release `v0.1.0-alpha` 已删除后以同名标签重建，标签指向 `abbfeef`，上传的 Fabric jar 为 118894 字节、NeoForge jar 为 118905 字节；raw Maven POM 地址返回 HTTP 200。
- 仍需用户实机验收：零重力三维移动手感与多人同步、生物零重力表现、终端速度与鞘翅/载具/流体的组合、跨维度区域持久化与边界切换、客户端预测。
