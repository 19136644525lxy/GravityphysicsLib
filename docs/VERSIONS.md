# 版本与依赖核对（GravityPhysicsLib）

核对日期：**2026-12-21**。版本随生态漂移，开工当天必须重新核对 Maven metadata。

## 1. 目标版本

| 项 | 目标 |
|---|---|
| Minecraft 主版本 | **26.4** |
| 软兼容版本 | **26.4.1**（小更新；同一份代码，两个版本都实测） |
| 平台 / 加载器 | **Fabric** + **NeoForge** |
| 跨平台底座 | **Architectury API**（23.x） |
| Java | **25**（Gradle daemon 也必须跑在 JDK 25 上） |
| Gradle | 9.9.x |
| 映射 | 26.x 已不混淆，使用官方名；`loom-no-remap`，无 yarn、无 mappings 行 |
| 架构 | `common` / `fabric` / `neoforge` 三模块 |

## 2. 钉选基线

与同工作区已验证的 26.4 项目 `MCMod-Heliolune`（`gradle.properties`）对齐；具体在开工时以 Maven metadata 最新兼容版本为准。

| 依赖 | 26.4（主） | 26.4.1（兼容验证） | 来源 |
|---|---|---|---|
| `minecraft_version` | 26.4 | 26.4.1 | 用户指定 |
| Architectury API | 23.2.3 | 23.3.4（已实测） | Heliolune 配置；Architectury Maven metadata |
| Fabric Loader | 0.20.1 | 0.20.1 | Heliolune；Architectury 要求 ≥0.20.0 |
| Fabric API | 0.169.4+26.4 | 0.170.0+26.4.1（已实测） | Fabric Maven metadata |
| NeoForge | 26.4.0.32-beta（当前钉选；最新 0.34-beta） | 26.4.1.4-beta（已实测） | NeoForge 镜像 metadata（最新值，均为 beta） |
| Gradle wrapper | 9.9.3 | 9.9.3 | Heliolune 已验证 |
| JDK | 25 | 25 | MC 26.x 要求 |
| Architectury Loom | `dev.architectury.loom-no-remap` 1.17.495 | 同 | Heliolune；官方要求 ≥1.17 |
| architectury-plugin | 3.5.168 | 同 | Heliolune；官方要求 ≥3.5 |
| Shadow | `com.gradleup.shadow` 9.4.3 | 同 | Heliolune |

### 关键事实与风险

- Architectury 官方 setup 页（2026-12-21 抓取）当前列的是 **26.4.1 / Fabric API 0.169.3+ / NeoForge 26.4.1.0-beta+ / API 23.3**；26.4 主线则用 23.1–23.2.x 系列。源码级兼容已实测（26.4 与 26.4.1 分别构建并启动服务端成功）；**同一份 26.4 构建产物在 26.4.1 运行时加载**尚未做运行级交叉验证，当前采用同一代码库双构建/双产物。
- NeoForge 26.4 线**全部是 `-beta`**（26.4.0.0-beta … 26.4.0.34-beta；26.4.1.0-beta … 26.4.1.4-beta），属于 beta 生态，需按构建钉死版本。
- Architectury API 23 相对 22.x 有破坏性变更（涉及流体、渲染阶段、命令事件、菜单、`ExtendedMenuProvider` 等）；重力功能不直接使用这些模块，但升级 26.4.1 时要同测。
- Architectury 23 新增 **`AttachmentRegistry`**（可持久化 + 可同步的数据附件，适用于 Entity/BlockEntity/Chunk/Level），可作为重力状态的存储与同步基础，签名单开工前查官方文档。
- 依赖范围（`fabric.mod.json` 的 `minecraft` 与 `neoforge.mods.toml` 的 `versionRange`）要同时包含 26.4 与 26.4.1；Fabric 侧 `~26.4`、NeoForge 侧 `[26.4,26.5)` 均已在 26.4.1 服务端启动中通过加载器校验。
- **26.4.1 实测记录（2026-12-21）**：以 `-Pminecraft_version=26.4.1 -Parchitectury_api_version=23.3.4 -Pfabric_api_version=0.170.0+26.4.1 -Pneoforge_version=26.4.1.4-beta` 在线构建成功（BUILD SUCCESSFUL，17 tasks）；Fabric 26.4.1 服务端 `Done (0.660s)!`、NeoForge 26.4.1 服务端 `Done (0.263s)!`，模组加载并初始化，无 Mixin 注入错误。26.4.1 元数据：Architectury release 23.3.4、Fabric API latest 0.170.0+26.4.1、NeoForge latest 26.4.1.4-beta（2026-12-21 核对）。

## 3. NeoForge Maven 镜像（重要）

- 官方 `maven.neoforged.net` **临时离线**（用户截图提示）。官方给出的替代：
  - 安装器：`java -jar <neoforge-26.4.x-installer>.jar --mirror https://maven.creeperhost.net`
  - 截图中示例是 `neoforge-21.6.19-beta-installer.jar`，只是示例版本；本项目若用到安装器，替换为目标版本文件名。
- **Gradle 仓库使用 Maven 根 URL：`https://maven.creeperhost.net`**，**不要拼接 `/releases`**。
  - 同工作区 Heliolune 的实测记录（docs/P0-REPORT.md、docs/RESEARCH.md）：
    - `https://maven.creeperhost.net/` → 200
    - `https://maven.creeperhost.net/net/neoforged/neoforge/maven-metadata.xml` → 200
    - `https://maven.creeperhost.net/releases/net/neoforged/neoforge/maven-metadata.xml` → 404
  - 2026-12-21 复核 metadata 返回 200，最新 `26.4.1.4-beta`（另见第 2 节）。
- 配置位置（开工时落实）：
  - `settings.gradle` 的 `pluginManagement.repositories`
  - `neoforge/build.gradle` 的 `repositories`
  - 其他可能访问 NeoForge Maven 的插件（Architectury Loom / architectury-plugin 的 `plugins` 路径），开工时看日志确认是否还需镜像。
- 其他仓库不变：Fabric 用 `https://maven.fabricmc.net/`，Architectury 用 `https://maven.architectury.dev/`，Gradle 插件门户用 `gradlePluginPortal()`。
- 镜像为临时方案：官方恢复后评估切回；镜像失效时换其他可用镜像或等待恢复。

## 4. 已核对来源

- [Architectury Setup（26.4.x）](https://docs.architectury.dev/api/getting-started/setup/)
- [Architectury 26.3 → 26.4 移植说明](https://docs.architectury.dev/api/porting/port-26.3-26.4/)
- [NeoForge 镜像 metadata](https://maven.creeperhost.net/net/neoforged/neoforge/maven-metadata.xml)
- [Fabric API metadata](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml)
- 同工作区 MCMod-Heliolune 的 `gradle.properties` / `build.gradle` / `docs/P0-REPORT.md`
- [Minecraft Wiki - Attribute（gravity 属性）](https://minecraft.wiki/w/Attribute#Gravity)
