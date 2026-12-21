# M0 技术调研记录（Minecraft 26.4）

核对日期：2026-12-21。以下结论全部来自 26.4 反编译源码/字节码、Architectury 23.2.3 与加载器 jar 的 `javap`，不是凭记忆填写。行号以 26.4 源码树为准，版本升级后需重新核对。

## 1. 源码与工具位置

- Minecraft 26.4 源码 jar：`F:\新·工作区域\MCMod-Heliolune\.gradle\loom-cache\minecraftMaven\net\minecraft\minecraft-merged-b8a9c95d33\26.4\minecraft-merged-b8a9c95d33-26.4-sources.jar`
- 本项目解压的研究用源码：`F:\新·工作区域\GravityPhysicsLib\.research\mc\`（只覆盖研究所需的部分类）
- 26.4 编译 jar：`F:\新·工作区域\GravityPhysicsLib\.gradle\loom-cache\minecraftMaven\net\minecraft\minecraft-merged-8bcb520344\26.4\minecraft-merged-8bcb520344-26.4.jar`
- Merged 运行 jar（用于扫描全部实体类的方法覆写）：`F:\.gradlecache\caches\fabric-loom\26.4\minecraft-merged.jar`
- Architectury 23.2.3：`F:\.gradlecache\caches\modules-2\files-2.1\dev.architectury\architectury\23.2.3\f3936d11c55b3e0394cc9ccf1aceae83943d77db\architectury-23.2.3-dev.jar`
- Fabric Loader 0.20.1：`F:\.gradlecache\caches\modules-2\files-2.1\net.fabricmc\fabric-loader\0.20.1\7c7f9831e9f27b303d5d08decb5f4258a9f03296\fabric-loader-0.20.1.jar`
- NeoForge FML 13.0.0：`F:\.gradlecache\caches\modules-2\files-2.1\net.neoforged.fancymodloader\loader\13.0.0\172f9e53ad657b575a09c6b67fb97f86ee01347b\loader-13.0.0.jar`

## 2. 实体物理注入点

### 2.1 `Entity`

- `public final double getGravity()`（`Entity.java:1557`）返回 `isNoGravity() ? 0.0 : getDefaultGravity()`；`getDefaultGravity()` 默认 `0.0`，`getGravity()` 为 final，不能直接覆写。
- `protected void applyGravity()`（`:1561`）读取 `getGravity()` 并 `addDeltaMovement(0, -gravity, 0)`。
- `protected float getAirDrag()`（`:1568`）默认 `0.98F`。
- `protected double getEffectiveGravity()`（`:870`）默认返回 `getGravity()`。
- 注入方案：`EntityMixin` 注入 `getGravity` HEAD；活动存档中非生物返回服务端计算的有效加速度（`NoGravity` 仍返回原版 0）；`getAirDrag` HEAD 在无阻力模式返回 `1.0F`。`getGravity()` 为 final 不影响 Mixin 注入（Mixin 修改字节码，不是 Java 覆写）。

### 2.2 `LivingEntity`

- `DEFAULT_BASE_GRAVITY = 0.08`；`getDefaultGravity()` 读取 `Attributes.GRAVITY`。
- `getEffectiveGravity()`（`LivingEntity.java:2415`）在缓降效果下取 `min(getGravity(), 0.01)`。
- `travelInAir()`（`:2449`）：垂直方向 `movementY -= getEffectiveGravity()`，水平与垂直摩擦通过 `computeModifiedFriction(..., Attributes.AIR_DRAG_MODIFIER)` 计算；`AIR_DRAG_MODIFIER` 设为 `0` 时 `Math.clamp(1.0F - (1.0F - friction) * 0.0F, 0, 1)` 得到 `1.0F`（无阻力）。
- `jumpFromGround()`（`:2379`）用 `getJumpPower()` 设置起跳 Y 速度；`getJumpPower()` 读取 `JUMP_STRENGTH`。
- `calculateFallDamage(double fallDistance, float damageModifier)`（`:1862`）核心为 `Mth.floor((fallDistance + 1.0E-6 - SAFE_FALL_DISTANCE) * damageModifier * FALL_DAMAGE_MULTIPLIER)`。
- 属性（`Attributes.java`）：`GRAVITY` 默认 `0.08`、范围 `-1..1`；`AIR_DRAG_MODIFIER` 默认 `1.0`、范围 `0..2048`；`JUMP_STRENGTH` 默认 `0.42`；`SAFE_FALL_DISTANCE` 默认 `3.0`；`FALL_DAMAGE_MULTIPLIER` 默认 `1.0`。`GRAVITY`、`AIR_DRAG_MODIFIER` 等为 `setSyncable(true)`，玩家属性由原版同步到客户端。
- 注入方案：不覆写物理逻辑，改用唯一 `Identifier` 的 `AttributeModifier`（`ADD_MULTIPLIED_TOTAL`）：
  - 重力：`target / base - 1`，`target = clamp(state.acceleration(), 0, 1)`。
  - 无阻力：`AIR_DRAG_MODIFIER` 的 `ADD_MULTIPLIED_TOTAL = -1`。
  - 恒定跳高（配置 `jumpMode=CONSTANT_HEIGHT`）：`JUMP_STRENGTH` 乘 `sqrt(target / 0.08)`。
  - 使用瞬态修饰符，由管理器在状态变更、实体加入、周期扫描时重新施加；未激活时移除。
  - 已知限制：若其他模组把 `GRAVITY` 基础值改为 0，当前代码无法用倍率设置非零目标；后续如需支持应改为 `ADD_VALUE` 或直接改基础值并记录原值。

### 2.3 摔落伤害校准

- `LivingEntity.calculateFallDamage` 由 `causeFallDamage` 调用；`Player.causeFallDamage` 先处理飞行/统计再调用父类。
- 物理事实：在无阻力自由落体下，从高度 `h` 落地的撞击速度平方与重力加速度成正比（相同高度下）。
- 校准方案：把传入的落差 `h` 等效为原版重力下的落差 `h_eq = h * factor * (EARTH_GRAVITY / 0.08)`，再套原版公式；当 `factor = 0` 时为 0 伤害。`factor = 0.3065625`（VANILLA 预设）时 `h_eq = h`，与原版一致。`LivingEntityMixin` 在 `calculateFallDamage` HEAD 用 `@ModifyVariable(argsOnly=true, ordinal=0)` 修改 `fallDistance`。
- 配置 `fallDamageMode=VANILLA` 时完全跳过校准。

## 3. 非生物实体与空气阻力

- 对 26.4 所有 `net.minecraft.world.entity` 类做 `javap` 扫描，`getAirDrag()` 覆写者共 8 个：
  - `Entity`（0.98F，基础实现）
  - `ExperienceOrb`（0.98F）
  - `LivingEntity`（按 `AIR_DRAG_MODIFIER` 属性计算）
  - `LlamaSpit`、`ThrowableProjectile`、`AbstractArrow`（均返回 0.99F）
  - `AbstractBoat`（返回 1.0F，已天然无阻力）
  - `AbstractMinecart`（覆写）
- 因此阻力注入需要 `EntityMixin`、`ExperienceOrbMixin`、`AbstractMinecartMixin`，以及 `LlamaSpitMixin`、`ThrowableProjectileMixin`、`AbstractArrowMixin` 三个投射物 Mixin（当前均已实现）。生物走属性，不需要额外 Mixin。
- 非生物重力默认值各自不同（例如 `ItemEntity` 0.04），但都通过 `Entity.getGravity()` 读取；`EntityMixin` 统一覆盖，无需逐类写重力 Mixin。
- `AbstractBoat` 自身返回 1.0F，是原版设定，当前不额外介入。

## 4. 属性与网络同步

- 生物：`GRAVITY`、`AIR_DRAG_MODIFIER` 等是可同步属性，属性更新随原版属性包到达客户端，无需自定义 payload。
- 非生物：自定义重力与无阻力标志仅服务端计算，客户端 `Entity.getGravity`/`getAirDrag` 读不到服务端状态；因此用 S2C 快照同步。
- 相关 API（均经 `javap` 核对）：
  - `NetworkManager.registerS2C(CustomPacketPayload.Type<T>, StreamCodec<? super RegistryFriendlyByteBuf,T>, NetworkReceiver<T>)`
  - `NetworkManager.sendToPlayer(ServerPlayer, T)`、`sendToPlayers(Iterable<ServerPlayer>, T)`、`canPlayerReceive(ServerPlayer, Type<?>)`
  - `NetworkReceiver<T>.receive(T, PacketContext)`；`PacketContext.queue(Runnable)` 在主线程执行
  - `CustomPacketPayload` 接口要求 `Type<? extends CustomPacketPayload> type()`；`Type<T>` 为记录类，构造参数 `Identifier`
  - 26.4 有 `StreamCodec.of(encoder, decoder)`、`ByteBufCodecs.BOOL/DOUBLE/STRING_UTF8` 等；本项目负载用手写 `FriendlyByteBuf` 编解码（UUID、boolean、double、条数 varint，上限 200,000）。
- 同步策略（`GravitySyncPayload` / `GravityManager`）：只同步玩家同维度、512 格内、非生物且需要自定义重力或无阻力的实体；登录/重生/换维度/激活/重载/状态切换/实体加入触发；另有每 10 tick 差量检查与立即脏标记；玩家退出清理缓存；客户端断线/服务端停止清空表。

## 5. 存档数据与配置

- 26.4 `SavedData` 只有 `isDirty()/setDirty()`；持久化入口为 `ServerLevel.getDataStorage()`，类型 `SavedDataType<T extends SavedData>` 构造器：
  `SavedDataType(Identifier id, Supplier<T> constructor, Codec<T> codec, DataFixTypes dataFixType)`。
- `SavedDataStorage.computeIfAbsent(SavedDataType<T>)` 读取/创建；存储文件 `data/gravityphysicslib/world.dat`（gzip NBT），`get("data")` 为 codec 负载。
- 本项目 `GravityWorldData`：存档级 `active`、实体状态 `Map<UUID, Map<priority, StoredState>>`、`globalDefault`、`dimensionDefaults`；可选字段兼容旧档。**静态字段按源码顺序初始化**：`TYPE` 必须声明在 `CODEC` 之后，否则 `SavedDataType` 拿到 null codec 导致保存 NPE（已踩过并加单测）。
- 配置：`config/gravityphysicslib.json`，Gson 解析，缺失/非法字段回退或 clamp；`GravityConfig.reload()` 读取后重写规范化 JSON；`/gravityphysicslib reload` 会迁移/清理持久化与瞬时状态并重算属性。
- 依赖模组检测在平台入口完成：Fabric 遍历 `FabricLoader.getAllMods()` 的 `ModMetadata.getDependencies()`，匹配 `ModDependency.Kind.DEPENDS` 与 `gravityphysicslib`；NeoForge 遍历 `ModList.get().getMods()` 的 `IModInfo.getDependencies()`，匹配 `IModInfo.DependencyType.REQUIRED`；结果传给 common 的 `BooleanSupplier`，存档未激活且配置允许时自动激活。

## 6. 命令与权限

- 26.4 权限写法：`Commands.hasPermission(new net.minecraft.server.permissions.PermissionCheck.Require(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))`（不再用 `hasPermission(2)`）。
- 命令注册：Architectury `CommandRegistrationEvent.EVENT.register((dispatcher, buildContext, selection) -> ...)`。
- 当前命令树：`enable [confirm]`（`activate [confirm]` 兼容别名）、`status`、`query [target]`、`reload`、`state <targets> preset|custom|clear ...`、`default global|dimension ...`；中文反馈通过 `CommandSourceStack.sendSuccess(Supplier<Component>, boolean)` / `sendFailure`。

## 7. 高速移动跳过区块加载（M3.5）

### 7.1 26.4 原版加载链

- 玩家移动包由 `ServerGamePacketListenerImpl.handlePlayerPositionChange(...)` 处理：校验后 `player.absSnapTo(...)`，随后调用 `player.level().getChunkSource().move(player)`（`:1202` 附近），最后更新 deltaMovement/fallDistance。
- `ServerChunkCache.move(ServerPlayer)` 调用 `ChunkMap.move(ServerPlayer)`；`ChunkMap.move` 负责：更新玩家在区块中的实体追踪、按 SectionPos 变更调用 `DistanceManager.removePlayer/addPlayer`、更新 `playerMap`、调用 `updateChunkTracking` 更新 `ChunkTrackingView` 并下发/丢弃区块。
- 区块 ticket：`DistanceManager` 中 `PLAYER_TICKET_LEVEL = ChunkLevel.byStatus(FullChunkStatus.ENTITY_TICKING)`；玩家加入时添加 `TicketType.PLAYER_SIMULATION` 与 `PLAYER_TICKET_LEVEL` ticket；`PlayerTicketTracker` 按视距管理 `TicketType.PLAYER_LOADING`。`TicketType` 26.4 常量包含 `PLAYER_SPAWN`、`SPAWN_SEARCH`、`DRAGON`、`PLAYER_LOADING`、`PLAYER_SIMULATION`、`FORCED`、`PORTAL`、`ENDER_PEARL`、`UNKNOWN`。
- `ChunkMap.tick()` 每 tick 对所有玩家调用 `updateChunkTracking(player)`，会根据玩家当前位置更新客户端 `ChunkTrackingView` 的中心（即便 `ChunkMap.move` 被取消）。跳过期间旧位置的玩家 ticket 未移动，所以玩家新位置附近没有由自己产生的加载/模拟 ticket，途经区块不会被加载；已由其他来源加载的区块仍可能被下发。停下后恢复 `ChunkMap.move` 才会把 ticket 移到玩家位置。
- 传送流程：`ServerPlayer.teleport` → `connection.teleport(PositionMoveRotation, Set<Relative>)` → 发送 `ClientboundPlayerPositionPacket`；客户端回 `ServerboundAcceptTeleportationPacket`，`handleAcceptTeleportPacket` 在 `absSnapTo` 后调用 `handlePlayerPositionChange`，从而触发 `ChunkMap.move`。因此只能在客户端确认传送后重置基线，不能在 `ChunkMap.move` 入口凭距离判断传送（否则第一次会误判）。

### 7.2 本项目的跳过方案与已知边界

- `ChunkSkipTracker`（纯 Java）：按水平位移测速；默认 `highSpeedThreshold=1.0` 格/tick、`stopSpeedThreshold=0.1` 格/tick、`stopTicks=10`；记录上次位置、维度、skipping、连续低速计数。维度变化或首次采样重置基线；禁用时取消 skipping。`shouldStartSkipping` 供移动前预判（达到阈值即进入 skipping，但不推进基线，`update` 在 tick 末尾记录真实位移）。
- `ChunkMapMixin` 在 `ChunkMap.move(ServerPlayer)` 内、**实体追踪循环之后**、调用 `ServerPlayer.getLastSectionPos()` 之前注入：`GravityManager.shouldSkipChunkMove` 为真则取消剩余部分（只跳过 SectionPos/玩家票移动，保留实体追踪循环）。移动前预判（`shouldSkipChunkMove`）与每个 tick 的 `tickTransit` 都会确保有一个“当前区块锚点”。
- 锚点票：使用非持久、无 timeout、`FLAG_LOADING | FLAG_SIMULATION` 的运行时自定义 `TicketType`（不注册、不写入 chunk ticket 存档；其初始化通过嵌套 holder 延迟到首次服务端使用，避免单元测试触发 `TicketType` 的 Bootstrap 静态注册），对玩家当前 chunk 调用 `addTicketWithRadius(ticket, pos, 2)`。`TicketStorage` 中 radius=2 对应 level `33-2=31`（`ENTITY_TICKING`），即当前 chunk 为中心、周围 5×5 区块为局部加载气泡（中心实体 ticking，内圈 block ticking/外圈 full）。玩家跨区块时释放旧锚点并添加新锚点；停止（`tickTransit` 返回 reload）、传送确认（`onTeleportAccepted`）、换维度、退出、关闭跳过/旁观、服务器停止时释放。这样 `FireworkRocketEntity` 在玩家所在 entity-ticking 区块内 tick、给鞘翅加速，且客户端区块追踪视图（`ChunkMap.tick` 每 tick 更新）能收到烟花实体和当前局部区块。
- 停下达到 `stopTicks` 后由 `GravityManager.tickTransit` 显式调用 `level.getChunkSource().move(player)` 恢复正常加载并释放锚点；关闭跳过/旁观、换维度时也会释放锚点并补加载/清理。
- `ServerGamePacketListenerImplMixin` 在 `handleAcceptTeleportPacket` 调用 `handlePlayerPositionChange` 之前重置 tracker（`onTeleportAccepted`），防止传送被当作高速移动。
- 当前限制（未完成，需后续继续处理）：
  1. 实体追踪循环已保留；实体只有在所在区块处于 entity-ticking 时才会 tick，因此烟花依赖“当前区块锚点”，而不是途经区块被加载。跳过后旧锚点释放；若 5×5 气泡内的实体离开中心区块，可能不被 entity tick，属于预期边界。
  2. 跳过期间旧位置（开始跳过处）的正常视距 ticket 不更新也不卸载，“不加载途经区块”指不推进玩家视距票、不加载途经区块，但旧起点视距仍保持加载，直到停下后 `move` 一次性更新；当前锚点额外保留玩家当前区块的 5×5 局部加载。`ChunkMap.tick` 仍会更新客户端追踪视图中心；已加载局部区块可能下发，这是必要的烟花/玩家表现。
  3. 无区块期间无法做真实地形碰撞/落地判定；未实现自定义碰撞、落地或越界保护。
  4. 尚未进行真实玩家高速移动（鞘翅/长距离飞行）的实机验收；阈值 1.0 格/tick 在无阻力长下落或鞘翅加速时可能触发跳过。
  5. 跳过中关闭 `chunkSkipEnabled` 或切换旁观模式时，状态机会返回一次补加载信号并立即调用 `chunkSource.move` 并释放锚点；玩家退出/换维度/服务器停止也会清理锚点与 transit 状态。旧起点票、局部锚点与无区块碰撞的边界仍需实机验收。
  6. 客户端预测/服务端校正在该场景下的行为未做专项验证。

## 8. 平台与版本

- 26.x 不混淆，`dev.architectury.loom-no-remap`；独立构建配置从同工作区 Heliolune 的 26.4 已验证项目移植（含 LWJGL local-m2 重定向）。
- 版本矩阵与 26.4.1 实测结果见 [VERSIONS.md](VERSIONS.md)：26.4（Architectury 23.2.3、Fabric API 0.169.4+26.4、NeoForge 26.4.0.32-beta）与 26.4.1（Architectury 23.3.4、Fabric API 0.170.0+26.4.1、NeoForge 26.4.1.4-beta）分别构建并启动服务端成功；同一构建产物在另一 MC 版本运行尚未验证。
- `neoforge.mods.toml` 必须有顶层 `license`（FML 13.0.0 `ModFileInfo` 校验，缺失会导致 `InvalidModFileException: Missing license (main)`）；当前占位 `All Rights Reserved`，待用户选定许可证。

## 9. 结论

26.4 的实体物理可以通过 `getGravity`/`getAirDrag` 的 Mixin 与可同步属性稳定注入，无需改动最终类或逐类枚举非生物；存档、网络、命令与事件 API 均有可用的 Architectury 23 入口。高速区块跳过现在采用“正常玩家票留在起点 + 当前区块 5×5 锚点气泡 + 保留实体追踪”的方案，已通过单测与双端服务端启动；但“无区块期间的碰撞/落地、鞘翅/烟花的实机表现、旧起点 ticket 保持的副作用、实机验收”仍是未完成的高风险部分，不能按已完成功能发布。
