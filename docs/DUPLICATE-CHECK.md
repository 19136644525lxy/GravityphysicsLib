# GravityPhysicsLib 名称与同类模组查重报告

核对日期：**2026-12-21**。结论仅代表本次核对时的可见结果，发布前需复核。

## 1. 结论摘要

- **定名 `GravityPhysicsLib`**。本次检查范围内未发现同名：
  - Modrinth：搜索 `GravityPhysicsLib` / `Gravity Physics Lib` 均 0 命中；`/v2/project/gravityphysicslib`、`gravity-physics-lib` 均 404。
  - CurseForge：CFFidget 查询 `gravityphysicslib`、`gravity-physics-lib`、`gravityphysicslib-api` 均 404。
  - GitHub：搜索 `GravityPhysicsLib in:name` 为 0 个仓库；用户/组织 `GravityPhysicsLib` 也为 404。
  - 网页精确检索 `"GravityPhysicsLib"` 未发现同名项目，只出现无关的物理引擎/文档。
- **近名但不构成同名**：CurseForge（基岩版）有附加包 [`Gravity Physics`](https://www.curseforge.com/minecraft-bedrock/addons/gravity-physics)，是基岩版的结构重力附加包，不是 Java 模组；Modrinth 还有若干搜 `gravity physics` 才会出现的模组。它们与 `GravityPhysicsLib` 不是同一名称，但发布时建议带上副标题说明。
- 为避免与现有模组混淆，**没有选 `RealisticGravityLib`、`RealGravityLib`、`RealGravityAPI`**；备选干净名称是 `NewtonianGravityLib`。
- **定位提醒**：这不是“全球首个现实重力 API”。现有 Gravity Changer、Gravity API、Endless Gravity、Physics Mod 等已覆盖部分能力；本项目公开宣称时应只写差异化规则（见第 4 节），不要写“首个/唯一”。

项目命名：目录/仓库名 `GravityPhysicsLib`，模组 ID `gravityphysicslib`，包 `github.yifei.gravityphysicslib`。

> 历史：曾用名 `Gravitas`、`GravityCore`、`GravityLib` 均因存在同名或近名 Minecraft 项目而放弃。其中 `GravityLib` 在 Modrinth 未占用，但 GitHub 有同名 Fabric 1.17 重力模组 `Magicalbananapi/GravityLib` 和 BTA 重力库 `Garkatronics-MC/BTA-GravityLib`。

## 2. 候选名称批量查重

对每个名字分别查了：Modrinth 搜索（CamelCase + 空格分词）、Modrinth 拼接与连字符 slug、CFFidget 同名/连字符/`-api` slug、GitHub `in:name` 仓库搜索。前 4 个还查了 GitHub 用户/组织名。结果如下（日期均为 2026-12-21）：

| 候选 | Modrinth 搜索 | Modrinth slug | CFFidget | GitHub `in:name` | 备注 |
|---|---|---|---|---|---|
| `GravityPhysicsLib` | 0 命中 | 404 | 404 | 0 仓库 | **选定**；GitHub 用户也 404 |
| `NewtonianGravityLib` | 0 命中 | 404 | 404 | 0 仓库 | 备选；Modrinth 搜 `newtonian gravity` 也 0 命中 |
| `GravityMechanicsLib` | 0 命中 | 404 | 404 | 0 仓库 | 可用 |
| `EarthGravityLib` | 0 命中 | 404 | 404 | 0 仓库 | 可用；名字偏窄（仅地球） |
| `GravitySystemLib` | 0 命中 | 404 | 404 | 0 仓库 | 可用；较泛 |
| `GravityFieldLib` | 0 命中 | 404 | 404 | 0 仓库 | 可用 |
| `GravityEngineLib` | 0 命中 | 404 | 404 | 0 仓库 | 可用；“engine”容易被理解为完整引擎 |
| `TerrestrialGravityLib` | 0 命中 | 404 | 404 | 0 仓库 | 可用；偏长 |
| `GravitySimulationLib` | 0 命中 | 404 | 404 | 0 仓库 | 可用 |
| `RealisticGravityLib` | 0 命中 | 404 | 404 | 0 仓库 | 与 Modrinth 现有 `Realistic Gravity` 过近，不选 |
| `RealGravityLib` | 0 命中 | 404 | 404 | 0 仓库 | 与 CurseForge 现有 `Real Gravity` 过近，不选 |
| `RealGravityAPI` | 0 命中 | 404 | 404 | 0 仓库 | 与 Gravity API 命名易混，不选 |

说明：表中的搜索/slug 查询针对小写名称（CamelCase 搜索 0 命中；“空格分词”仅作补充检索）；接口结果会变化，不代表名称已被永久保留。

## 3. 同名 / 近名实体

| 名称 | 平台 / 来源 | 实际内容 | 与 `GravityPhysicsLib` 的关系 | 核对方式 |
|---|---|---|---|---|
| `GravityPhysicsLib`（Java） | Modrinth / CurseForge CFFidget / GitHub | 未发现同名项目；候选 slug 均 404；GitHub 仓库与用户均为 0/404 | 本次选中名称 | Modrinth API v2、CFFidget、GitHub REST |
| `Gravity Physics` | [CurseForge 基岩版附加包](https://www.curseforge.com/minecraft-bedrock/addons/gravity-physics) | 基岩版结构重力：方块需要支撑，否则掉落；不是 Java 模组 | 名称近似的词组，不构成同名 | 搜索结果（官方页面） |
| `Realistic Gravity` | [Modrinth `realistic-gravity`](https://modrinth.com/mod/realistic-gravity) | Forge，MC 1.16.5 / 1.18.2 / 1.19.2 / 1.19.4；388 下载；ARR；2026-03-11 发布并更新；简介“Adds certain effects of gravity, like cobblestones falling!” | 启发排除 `RealisticGravityLib` | Modrinth API v2 |
| `Real Gravity` | [CurseForge `real-gravity`](https://www.curseforge.com/minecraft/mc-mods/real-gravity) | CurseForge 搜索摘要：Fabric 1.20.6，替换为现实地球重力及机制，571 下载，2025-09-19 更新；CFFidget 对 `real-gravity` / `realgravity` 返回 404 | 启发排除 `RealGravityLib` | 网页搜索摘要；CFFidget 查询 |
| `Gravity Changer Unofficial Port` | [Modrinth `gravity-changer-unofficial-port`](https://modrinth.com/mod/gravity-changer-unofficial-port) | Fabric；1.21.1、26.2–26.4.1；MIT；67,085 下载；2026-12-09 仍更新；方向 + 强度重力、命令、Gravity Anchor/Core Block | **26.4 直接竞品** | Modrinth API v2 |
| `Gravity API` | [Modrinth `gravity-api`](https://modrinth.com/mod/gravity-api) | Fabric/Quilt 1.18.2–1.20.1；MIT；59,828 下载；Gravity Changer 的 fork | 同为重力 API 定位；不要再使用 GravityAPI 系列名字 | Modrinth API v2 |
| `Endless Gravity` | [Modrinth `endless-gravity`](https://modrinth.com/mod/endless-gravity) | Fabric + NeoForge 1.21.1；Apache-2.0；3,900 下载；按维度/群系的大气曲线，实体级偏移、摔落伤害模式、药水、HUD、公开 addon API | **功能最接近的竞品**；本项目需以默认原版、单存档不可逆启动、高速移动跳区等规则区分 | Modrinth API v2 |
| `Physics Mod` | CurseForge / Modrinth（haubna） | 多加载器；1.16.5–26.4.1；仅客户端；布娃娃、方块碎裂/体素化、物品物理 | 视觉/物理特效，不是服务端重力 API | 之前的公开检索 |
| `Anthology` | Modrinth（craisinlord） | 1.21.1；NeoForge + Fabric；重力翻转、`GravityHooks`、反重力区域 | 方向型重力库 | 之前的公开检索 |
| `GravityLib`（曾用名） | [GitHub `Magicalbananapi/GravityLib`](https://github.com/Magicalbananapi/GravityLib)、[`Garkatronics-MC/BTA-GravityLib`](https://github.com/Garkatronics-MC/BTA-GravityLib) | 前者为 Fabric 1.17 六向重力模组（2021 年，WIP，无 release）；后者为 BTA 7.2 重力库 | 导致放弃 `GravityLib` | GitHub API + README |

## 4. 定位与差异化（依据现有规划）

1. Minecraft **26.4 主目标 + 26.4.1 软兼容**，Fabric/NeoForge 共用一套 `common` 代码（Architectury）。
2. **默认原版**；在存档内通过命令启动“现实重力模式”，**单存档生效且开启后不可关闭**；以 GravityPhysicsLib 为前置的模组在该存档默认真实重力。
3. 现实标准重力 `9.81 m/s² = 0.024525 blocks/tick²`，**默认无空气阻力**，跳跃与摔落伤害随重力校准。
4. 覆盖玩家、生物与**非生物实体**，不含方块重力。
5. **高速移动时跳过途经区块加载，停下后加载附近区块**（用户要求，方案待 M0 验证）。

## 5. 核对方法与局限

- Modrinth：官方 API v2 搜索与 `/v2/project/<slug>` 直查（2026-12-21）。搜索 0 命中不代表词组在页面正文中不存在。
- CurseForge：官网搜索页此前触发 Cloudflare；本次主要用 CFFidget API 验证 slug，另用网页搜索核对 `Real Gravity`。CFFidget 可能未收录项目，**不能排除**未被索引的同名项目。
- GitHub：REST API 搜索 `GravityPhysicsLib in:name`，并检查用户/组织名。GitHub 搜索 API 对仓库名匹配不保证完整全文命中。
- 版本、下载量、更新时间来自接口或搜索摘要，会随时间变化；发布前请重新查重并留档。
- 未评估商标或法律层面的名称可用性；未对中文社区平台做穷尽检索。
