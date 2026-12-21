![GravityPhysicsLib 模组图标](https://raw.githubusercontent.com/19136644525lxy/GravityphysicsLib/main/icon.png)

# GravityPhysicsLib

**面向 Minecraft 26.4 的现实重力系统与 API 模组**，同时支持 **Fabric** 与 **NeoForge**，以 Architectury API 作为跨平台底座。它把“现实重力”作为一套可配置、可扩展、可持久化的实体物理层提供给玩家和其他模组：玩家、生物、掉落物、投射物等实体都能按统一的重力倍率运动。

> **当前版本：`0.1.0-alpha`（测试分发）**。构建已通过，`common` 模块 43 个单元测试全部通过；游戏内实机体验和视觉/手感仍建议在测试存档中自行验收（见[当前状态与验证](https://github.com/19136644525lxy/GravityphysicsLib#%E5%BD%93%E5%89%8D%E7%8A%B6%E6%80%81%E4%B8%8E%E9%AA%8C%E8%AF%81)）。

## 功能

- **现实重力模式**：按存档启用地球重力（9.81 m/s²，约 0.024525 blocks/tick²）；该模式下玩家、生物与非生物实体统一使用物理重力。每个存档的激活状态**不可关闭**。
- **重力状态与预设**：内置 `vanilla`、`earth`、`moon`、`mars`、`jupiter`、`zero_g`，支持自定义倍率、优先级、持续时间；可在配置文件增加或覆盖预设，并用命令为单个状态覆盖物理选项。
- **实体级 / 默认层**：实体级状态只作用于选中的实体；`default global` 与 `default dimension` 提供持久化的全局/维度默认重力，决定以后生成的实体和新掉落物的行为。
- **完整物理校准**：生物的重力、空气阻力、跳跃、摔落伤害通过属性与 Mixin 校准；非生物实体通过 `Entity.getGravity()` / `getAirDrag()` 注入；默认无空气阻力。
- **失重（0g）自由漂浮**：站在地面的失重实体自动离地，之后在零重力下自由漂移（旁观、创造飞行、睡眠、乘客、`NoGravity` 除外）。
- **高速区块跳过**：玩家高速水平移动时跳过途经区块的加载；跳过期间保留玩家所在区块的 5×5 局部加载锚点与实体追踪，让鞘翅与烟花继续正常工作；停下、传送、换维度或退出时恢复/释放。
- **对模组友好**：提供 `GravityService`、`GravityProvider`、`GravityChangeEvent`、`GravityComputeEvent` 等 API，支持生命周期管理、默认层、每状态物理选项与有效重力缓存。
- **中英文本地化**：提供 `en_us` / `zh_cn` 语言文件；命令反馈、状态显示、选项解析错误，以及 Fabric Mod Menu / NeoForge 模组列表中的名称和描述均支持本地化。
- **持久化与配置**：存档数据保存在 `world.dat`，JSON 配置位于 `config/gravityphysicslib.json`，可通过 `/gravityphysicslib reload` 热重载。

## 当前状态与验证

- **已验证（构建与自动测试）**：Fabric / NeoForge 双端构建成功；43 个 `common` 单元测试通过（物理计算、配置解析与清洗、预设/选项、存档编解码、有效重力缓存、跳过状态机、同步负载等）；Fabric 与 NeoForge 26.4 服务端启动曾成功验证；Maven 本地发布已通过 `:fabric:publish` / `:neoforge:publish` 生成仓库产物；`en_us` / `zh_cn` 语言键与代码引用已核对一致。
- **需要游戏内验收（由使用者负责）**：失重离地与自由漂浮手感、新掉落物继承默认层、自定义预设/命令 `options`、高速跳过与鞘翅/烟花配合、无区块期间碰撞与落地、客户端预测与多人场景。这些行为有单元测试或服务端启动验证，但尚未做完整实机验收，请在测试存档中确认。
- **未包含**：方块重力、结构倒塌、方向性重力（向上/水平）和 26.4 以下版本的兼容；26.4.1 兼容组合曾用参数构建验证，当前发布不包含 26.4.1 产物。

## 环境要求

- Minecraft **26.4**；Java **25**。
- Fabric：Fabric Loader `>=0.20.1`、Fabric API `0.169.4+26.4`、Architectury API `>=23.2.3 <24.0.0`。
- NeoForge：NeoForge `26.4.0.32-beta` 这一 26.4 线、Architectury API `>=23.2.3 <24.0.0`。
- 客户端和服务端都需要安装本模组，并安装对应加载器的 Architectury API / Fabric API 依赖。

## 安装

### 方式一：使用发布 jar

把对应加载器的 jar 放入 `mods/`（同时安装上方列出的依赖）：

- Fabric：`GravityPhysicsLib-MC26.4-Fabric-0.1.0-alpha.jar`
- NeoForge：`GravityPhysicsLib-MC26.4-NeoForge-0.1.0-alpha.jar`

### 方式二：Maven 依赖（测试分发）

Maven 仓库发布在仓库的 `maven` 分支，可通过以下地址访问：

`https://raw.githubusercontent.com/19136644525lxy/GravityphysicsLib/maven/`

Gradle 配置示例：

```groovy
repositories {
    maven {
        url = uri("https://raw.githubusercontent.com/19136644525lxy/GravityphysicsLib/maven/")
    }
}

dependencies {
    // Fabric（Architectury Loom）；仅编译期可改用 modCompileOnly
    modImplementation "github.yifei.gravityphysicslib:gravityphysicslib-fabric:0.1.0-alpha"

    // NeoForge（ModDevGradle 风格）；仅编译期可改用 compileOnly
    implementation "github.yifei.gravityphysicslib:gravityphysicslib-neoforge:0.1.0-alpha"
}
```

Maven 仓库只包含模组本体及其 POM；你的工程仍需自行声明 Architectury API、Fabric API / NeoForge 等加载器依赖。如果你使用 `compileOnly` / `modCompileOnly`，请同时在模组元数据中声明对 `gravityphysicslib` 的依赖。

发布同时提供 `-sources.jar` 源码包；完整源代码也可在本仓库的 `main` 分支查看。

直接访问 jar 的路径示例：

- `.../maven/github/yifei/gravityphysicslib/gravityphysicslib-fabric/0.1.0-alpha/gravityphysicslib-fabric-0.1.0-alpha.jar`
- `.../maven/github/yifei/gravityphysicslib/gravityphysicslib-neoforge/0.1.0-alpha/gravityphysicslib-neoforge-0.1.0-alpha.jar`

## 使用

管理员可在游戏内执行命令（权限为 OP 2 / Gamemaster）：

```mcfunction
/gravityphysicslib enable confirm
/gravityphysicslib status
/gravityphysicslib default global preset earth
/gravityphysicslib state @e preset zero_g
```

- `enable confirm` 会永久启用当前存档的现实重力；`enable` 只显示不可关闭的提示。
- 用 `default global preset zero_g` 让整个存档（包括之后新生成的实体和新掉落物）失重；用 `state @e preset zero_g` 只影响当前选中的实体。
- 命令的参数、选项串（`options drag=...` 等）和更多示例见 **[COMMANDS.md](https://github.com/19136644525lxy/GravityphysicsLib/blob/main/COMMANDS.md)**。
- 配置文件位于 `config/gravityphysicslib.json`，包含默认重力倍率、阻力/跳跃/摔落模式、高速跳过参数、缓存 TTL、失重离地速度和自定义预设；修改后执行 `/gravityphysicslib reload`。

## 给模组开发者的 API

对外 API 位于 `github.yifei.gravityphysicslib.api` 包，入口是：

```java
GravityService gravity = GravityPhysicsLibApi.service();
```

API 文档（含依赖坐标、所有方法、优先级/默认层、Provider/事件、物理选项与失重行为、配置表、示例）见 **[API.md](https://github.com/19136644525lxy/GravityphysicsLib/blob/main/API.md)**。

## 从源码构建

需要 Java 25 和项目自带的 Gradle Wrapper：

```bash
# Windows: gradlew.bat build
./gradlew build
```

构建产物：

- `fabric/build/libs/GravityPhysicsLib-MC26.4-Fabric-0.1.0-alpha.jar`
- `neoforge/build/libs/GravityPhysicsLib-MC26.4-NeoForge-0.1.0-alpha.jar`

运行测试：

```bash
./gradlew :common:test
```

生成本地 Maven 仓库（发布用）：

```bash
./gradlew :fabric:publish :neoforge:publish
```

发布结果写入 `build/maven-repo/`（可用 `-PmavenRepoDir=<目录>` 指定其他输出目录）。本仓库的 `maven` 分支内容即由该目录生成。

## 项目命名

| 项 | 值 |
|---|---|
| 模组名 / 仓库名 | `GravityPhysicsLib` |
| 模组 ID | `gravityphysicslib` |
| Java 包 | `github.yifei.gravityphysicslib` |
| 版本 | `0.1.0-alpha` |
| API 版本 | `0.1` |

## 许可证

本项目采用 **GNU Lesser General Public License v3.0 or later（`LGPL-3.0-or-later`）**。

- 完整条款见根目录 [LICENSE](https://github.com/19136644525lxy/GravityphysicsLib/blob/main/LICENSE)（LGPL-3.0）与 [COPYING](https://github.com/19136644525lxy/GravityphysicsLib/blob/main/COPYING)（LGPL-3.0 引用的 GPL-3.0）。
- 其他模组可以依赖、调用本库；如果修改并对外分发本库本身，修改后的库代码需要按 LGPL-3.0-or-later 提供源代码。
- 第三方模组依赖仍受其各自许可证约束；Minecraft 本体代码与资源不在本项目授权范围内。
- 建议以独立依赖方式使用本库，而不是把本库类直接 shade 或嵌入自己的 jar；如需打包，请自行满足 LGPL 关于替换库和提供对应源码的要求。
