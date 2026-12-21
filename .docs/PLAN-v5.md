# GravityPhysicsLib 性能优化计划（PLAN-v5）

状态：实现、验证与发布同步完成。

用户要求（原话）：翻转确实做的很好，就是性能还是得优化一下。

## 目标

- 降低零重力钩子、有效重力解析、区域判定、目标追踪/避障、全实体扫描、属性更新与客户端同步快照的热路径开销。
- 不改变既有物理行为、命令、API、配置默认值与存档/网络兼容性。
- 记录可复现的基准结果，并如实说明服务端整体耗时的主要来源。

## 优化内容

1. 有效重力缓存：存在重力区域的维度不再完全绕过缓存，而是把有效 TTL 限制为最多 1 tick；同 tick 内重复查询直接命中缓存，跨边界最迟 1 tick 生效。无区域时仍使用 `cacheTtlTicks`。
2. 复用服务器世界数据与维度键：`GravityManager.data(server)` 缓存同一服务器的 `GravityWorldData`，`dimensionKey(level)` 用 `IdentityHashMap` 缓存维度字符串；启停时清理。
3. 零重力钩子提前退出：自主漂移先检查 80 tick 冲量调度，非冲量 tick 不解析零重力状态；失重离地先判断 `onGround` 再读取配置；服务端 `isZeroGravity` 复用单次有效状态查询。
4. 目标追踪与避障：候选方向按索引懒生成，找到第一个无碰撞方向即停止后续射线探测；服务端缓存无障碍方向 4 tick、受阻方向 2 tick，目标方向单位向量点积低于 0.95 时提前失效；客户端不缓存。移动计算改为标量运算，减少 `Vec3` 分配。
5. 全实体扫描与属性更新：存档未激活时跳过多实体扫描、属性应用和周期同步；实体 UUID 收集集合仅在确有缓存/临时状态/追踪计划时创建；属性修饰器数值与操作未变时跳过重新创建和更新，移除前先检查是否存在。
6. 客户端同步：未激活时 `buildClientSnapshot` 直接返回 `GravitySyncPayload.EMPTY`；每个实体每次快照只解析一次有效状态（之前版本已具备）。
7. 区域判定：`StoredZone.contains` 做零分配距离判断，只对最高优先级区域调用一次 `toState`（之前版本已具备）。

## 测试与验证

- `mc_gradle :common:test --no-daemon --offline`：BUILD SUCCESSFUL，13 个测试类、60 个测试，0 failures/errors/skipped。新增 lazy steering 候选与缓存测试、有效重力缓存空状态/清理测试。
- `mc_gradle build --no-daemon --offline`：BUILD SUCCESSFUL（7s）。
- NeoForge 26.4 开发服务端 RCON 冒烟（`neoforge_smoke_v2.py`）：`ALL CHECKS PASSED`，覆盖状态显示、m/s² 设置、超限拒绝、终端速度钳制、区域优先级/覆盖/移除/清除、reload 等，确认性能改动未破坏既有行为。
- 性能基准（NeoForge 26.4 开发服务端，`enable-rcon=true`、`level-name=world-perf`、new world、`default global preset zero_g`，生成 480 个实体：240 僵尸、120 恶魂、120 盔甲架；`tick query` 每 2 秒采样，共 5 次）：
  - 基线 `ba9eca9`：平均 8.3 / 7.7 / 7.5 / 7.3 / 6.9 ms（P50 8.1 / 7.5 / 7.4 / 7.3 / 6.9 ms）。
  - 优化后：平均 8.4 / 7.7 / 7.5 / 7.3 / 7.1 ms（P50 8.0 / 7.7 / 7.5 / 7.2 / 7.0 ms）。
  - 结论：在该测试负载下差异处于噪声范围内，未观察到显著整体 tick 时间下降；主要耗时来自原版生物 AI/区块查询。JFR 采样（优化后、419 个实体）共 131 个执行样本，其中模组自身调用栈仅 3 个（约 2.3%），热点为 `LongOpenHashSet.add`（原版实体方块效果检查/恶魂移动控制）、`ServerChunkCache.getChunk` 与 `BlockPos` 计算。
- 收尾：测试服务端已正常停止并终止残留 Gradle/Java 进程；`neoforge/run/server.properties` 已恢复（`enable-rcon=false`、`level-name=world`）；临时世界、脚本、日志与 JFR 文件已清理。

## 已知限制

- 本次是对模组自身热路径的微优化与分配/重复查询削减，不等同于完整服务端性能工程；未重写原版生物 AI，也未做大规模多人/区域密集场景的长时压测。
- 存在区域的维度缓存延迟上限为 1 tick（约 50 ms）而不是严格的同 tick 立即切换；区域新增/替换/移除/清空仍立即失效缓存。
- 恶魂等重写 `travel` 且不调用父类实现的生物仍只受益于 `aiStep` 空闲自主漂移，目标追踪可能不生效；完整三维寻路 AI 与物理滚转仍不在范围内。

## 发布记录

- 功能、测试与文档提交：`faba789 Optimize gravity hot paths and cache steering`（已推送 main；本计划文档状态提交随后推送）。
- Maven `maven` 分支：`44f6201 Publish GravityPhysicsLib 0.1.0-alpha Maven artifacts with performance optimizations`（40 个文件，Fabric/NeoForge jar、sources、POM 与校验和）。
- GitHub Release `v0.1.0-alpha`：标签指向 `faba789`；Fabric jar `140268` bytes、NeoForge jar `140280` bytes；说明包含性能优化项、60 个单测、480 实体基准与 RCON 冒烟结果。
