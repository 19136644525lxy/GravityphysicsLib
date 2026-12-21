# GravityPhysicsLib 第三阶段规划（v3）：零重力生物自主活动

> 状态：已完成。本文档位于仓库 `.docs/`，不被 `.gitignore` 忽略。
> 前置：v2 已实现零重力基础三维推力（读取生物自身 AI 输入）、终端速度、重力区域与加速度单位。

## 1. 目标

- 零重力中的生物（`Mob`）不再只依赖地面 AI 输入：没有移动输入时，能够周期性获得小幅三维漂移冲量，主动在空间中活动。
- 保留生物原有 AI 的优先级：AI 产生移动输入（追击、逃跑、漫游等）时沿用现有推力；仅在无输入时触发自主漂移。
- 行为仅在服务端施加，避免客户端预测与随机漂移不一致。
- 可通过配置关闭，且不影响玩家零重力飞行手感。

## 2. 设计

### 2.1 自主漂移

- 新增纯逻辑工具类 `ZeroGravityMobWander`：
  - 每 80 tick（4 秒）为一个冲量周期，按实体 UUID 分散触发 tick，避免全部生物同时抖动。
  - 使用 UUID + tickCount 的确定性伪随机，生成水平随机方向与有限垂直分量（±0.35 归一化前）。
  - 冲量大小与 `zeroGravityThrust` 成比例（约 0.4~0.8 倍），单次幅度很小。
  - 自主漂移最大速度 0.3 格/tick；AI 驱动移动的生物最高 0.35 格/tick，玩家保持 0.8 格/tick。
- 在 `LivingEntity.aiStep` 末尾（Mixins 注入）调用 `GravityManager.applyZeroGravityMobDrift`：服务端、存活 `Mob`、非 `NoAI`、无移动输入且允许漫游时施加自主漂移；当前速度达到自主上限时跳过。放在 `aiStep` 末尾而不是 `travel`，是为了覆盖重写了 `travel` 的生物（如恶魂）。
- 生物在零重力中不受玩家输入约束；玩家输入只影响玩家自身。

### 2.2 配置

- `zeroGravityMobWander`：布尔值，默认 `true`；关闭后生物仅保留原有 AI 推力与自由漂浮。
- 复用 `zeroGravityThrust`（默认 0.05，范围 0~1）控制玩家/生物推力与自主冲量强度；为 0 时全部零重力推力关闭。

### 2.3 边界

- 不改变生物原版 AI 目标选择、寻路算法与攻击逻辑；不实现完整零重力 3D 寻路。
- 旁观、乘客、睡眠、鞘翅、流体、创造飞行、NoGravity 等排除条件保持不变；自主漂移额外排除 `NoAI` 与 `NoGravity`。
- 服务端权威：随机冲量只在服务端执行，位置通过现有实体同步发送客户端。

## 3. 实施步骤

1. 新增 `ZeroGravityMobWander` 纯逻辑类与单元测试（周期、确定性、方向归一化、垂直范围）。
2. `GravityConfig.Settings` / `Data` 增加 `zeroGravityMobWander`，保持旧构造器兼容；更新配置测试。
3. `GravityManager` 接入自主漂移与生物速度上限；补充 `Mob` 导入；在 `LivingEntity.aiStep` 末尾接入漂移调用。
4. 更新 README、API（配置表与零重力说明）、`COMMANDS.md`（如有影响）、本规划文档。
5. `mc_gradle build --no-daemon --offline`，确认全部单测通过；必要时双端 RCON 冒烟。
6. 提交并推送 main；更新 Maven `maven` 分支与既有 Release 资产。

## 4. 关键风险

- 自主冲量与玩家/AI 推力叠加过强：使用周期冲量、速度上限与“有输入时优先 AI”控制。
- 生物在未加载/移除后状态残留：采用无状态的 UUID+tickCount 确定性计算，不保存每实体状态。
- 客户端/服务端分歧：自主冲量只在服务端施加。
- 生物原版 AI 依赖地面：只补充无输入时的漂移活动，不承诺完整 3D 寻路等价。

## 5. 验证记录

- `mc_gradle build --no-daemon --offline`：BUILD SUCCESSFUL（17 tasks，约 10 秒）；`common` 共 52 个单元测试通过（新增 `ZeroGravityMobWanderTest` 4 项，`GravityConfigTest` 覆盖 `zeroGravityMobWander` 默认值与非法/关闭配置）。
- NeoForge 26.4 开发服务端 RCON 冒烟：`default global preset zero_g` 下普通生物（僵尸）无移动输入时 6 秒位移 1.76 格，恶魂（重写了 `travel`）6 秒位移 11.81 格，均通过自主漂移检查；`query` 显示 `zero_g`，服务端正常 `stop`。
- 文档：README、API.md、COMMANDS.md 已补充 `zeroGravityMobWander`、自主漂移行为、`NoAI` 排除与生物速度上限；计划文档状态更新为已完成。
- 发布：已提交 main（`ff7de51`）并推送；Maven `maven` 分支（`cc26ab7`）与 GitHub Release `v0.1.0-alpha` 资产已同步。
