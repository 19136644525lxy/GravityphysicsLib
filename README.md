![GravityPhysicsLib 模组图标](https://raw.githubusercontent.com/19136644525lxy/GravityphysicsLib/main/icon.png)

# GravityPhysicsLib

**面向 Minecraft 26.4 的现实重力系统与 API 模组**，同时支持 **Fabric** 与 **NeoForge**，以 Architectury API 作为跨平台底座。它把“现实重力”作为一套可配置、可扩展、可持久化的实体物理层提供给玩家和其他模组：玩家、生物、掉落物、投射物等实体都能按统一的重力倍率运动。

> **当前版本：`0.1.0-alpha`（测试分发）**。构建已通过，`common` 模块 60 个单元测试全部通过，NeoForge 26.4 服务端 RCON 冒烟验证通过；游戏内手感与客户端表现仍建议在测试存档中自行验收（见[当前状态与验证](https://github.com/19136644525lxy/GravityphysicsLib#%E5%BD%93%E5%89%8D%E7%8A%B6%E6%80%81%E4%B8%8E%E9%AA%8C%E8%AF%81)）。

## 功能

- **现实重力模式**：按存档启用地球重力（9.81 m/s²，约 0.024525 blocks/tick²）；该模式下玩家、生物与非生物实体统一使用物理重力。每个存档的激活状态**不可关闭**。
- **重力状态与预设**：内置 `vanilla`、`earth`、`moon`、`mars`、`jupiter`、`mercury`、`venus`、`sun`、`saturn`、`uranus`、`neptune`、`pluto`、`zero_g`，支持自定义倍率、优先级、持续时间；可在配置文件增加或覆盖预设，并用命令为单个状态覆盖物理选项。
- **加速度单位**：命令、API、状态对象同时提供 `m/s²` 与 `blocks/tick²` 两种单位；`status`/`query` 显示两种数值，命令支持 `custom <value> mps2` 直接按 m/s² 设置重力，API 提供按加速度读取/设置的方法。
- **实体级 / 默认层**：实体级状态只作用于选中的实体；`default global` 与 `default dimension` 提供持久化的全局/维度默认重力，决定以后生成的实体和新掉落物的行为。
- **重力区域/场**：在指定维度按“中心坐标 + 半径 + 重力状态 + 优先级”定义持久化区域；实体进入/离开区域时立即切换有效重力，区域与实体状态、默认层及 `GravityProvider` 统一按优先级解析。
- **终端速度**：可配置最大下落速度，支持每个状态/预设单独覆盖，服务器与客户端同步并在移动时钳制，避免无限加速。
- **完整物理校准**：生物的重力、空气阻力、跳跃、摔落伤害通过属性与 Mixin 校准；非生物实体通过 `Entity.getGravity()` / `getAirDrag()` 注入；默认无空气阻力。
- **失重（0g）自由漂浮与转向**：站在地面的失重实体自动离地，之后在零重力下自由漂移；活体（玩家以及有移动输入的生物）可在零重力下按视线方向进行三维推力移动（W/S 前后、A/D 横移、Space/Shift 升降）；没有移动输入的服务端生物（非 `NoAI`）会获得周期性小幅自主漂移，不再原地静止；已有目标且距离 32 格内的生物会按目标方向进行三维追踪并采样障碍物选择绕行方向，飞行、水生与地面生物使用不同的速度/推力档位。非玩家的失重活体还会获得客户端视觉翻滚/俯仰姿态（可用 `zeroGravityTumbling` 关闭）。旁观、创造飞行、睡眠、乘客、`NoAI`、`NoGravity`、鞘翅、水/熔岩中除外。
- **高速区块跳过**：玩家高速水平移动时跳过途经区块的加载；跳过期间保留玩家所在区块的 5×5 局部加载锚点与实体追踪，让鞘翅与烟花继续正常工作；停下、传送、换维度或退出时恢复/释放。
- **对模组友好**：提供 `GravityService`、`GravityProvider`、`GravityChangeEvent`、`GravityComputeEvent`、`GravityZone` 等 API，支持生命周期管理、默认层、区域、终端速度、每状态物理选项与有效重力缓存。
- **性能热路径优化**：有效重力按实体缓存（存在重力区域时最多缓存 1 tick），服务器世界数据与维度键复用缓存；自主漂移先检查冲量调度再解析重力；目标追踪避障方向懒生成并在服务端缓存（无障碍方向 4 tick、受阻方向 2 tick）；未激活时跳过全实体属性扫描与周期同步，仅在属性修饰值变化时更新；未激活时客户端同步直接返回空快照。
- **中英文本地化**：提供 `en_us` / `zh_cn` 语言文件；命令反馈、状态显示、选项解析错误，以及 Fabric Mod Menu / NeoForge 模组列表中的名称和描述均支持本地化。
- **持久化与配置**：存档数据保存在 `world.dat`（含实体状态、默认层与重力区域），JSON 配置位于 `config/gravityphysicslib.json`，可通过 `/gravityphysicslib reload` 热重载。

## 当前状态与验证

- **已验证（构建与自动测试）**：Fabric / NeoForge 双端构建成功；60 个 `common` 单元测试通过（物理计算与加速度换算、13 个预设、配置解析与清洗、选项解析、终端速度、重力区域与 `StoredZone.contains`、存档编解码、有效重力缓存、跳过状态机、同步负载及 `zeroGravity` 标志、零重力生物自主漂移、目标追踪/避障方向与移动档位、视觉翻滚角度等）；NeoForge 26.4 开发服务端在 480 个零重力实体下完成 tick 基准与 JFR 采样（稳定 tick 时间约 7–8 ms，模组自身并非主要热点），并复测功能冒烟通过；Fabric 26.4 与 NeoForge 26.4 服务端此前也通过 RCON 冒烟验证（默认层 m/s² 设置、超限拒绝、终端速度钳制、区域优先级/覆盖/移除/清除、查询显示、reload）；Maven 本地发布已通过 `:fabric:publish` / `:neoforge:publish` 生成仓库产物；`en_us` / `zh_cn` 语言键与代码引用已核对一致。
- **需要游戏内验收（由使用者负责）**：客户端视觉翻滚姿态、零重力追踪/避障的手感、终端速度与鞘翅/烟花/载具配合、区域跨边界即时切换与重启后的持久化、失重离地与自由漂浮、新掉落物继承默认层、高速跳过与鞘翅/烟花配合、客户端预测与多人场景。这些行为有单元测试或服务端 RCON 验证，但尚未做完整实机验收，请在测试存档中确认。
- **未包含**：方块重力、结构倒塌、方向性重力（向上/水平）、玩家相机滚转、物理姿态（碰撞箱/朝向）控制、完整三维寻路 AI、重写原版生物 AI，以及 26.4 以下版本的兼容；当前发布不包含 26.4.1 产物。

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
/gravityphysicslib state @e custom 3.71 mps2 options terminal=0.5 5
/gravityphysicslib zone add lunar 100 64 0 24 preset moon options terminal=0.3 10
```

- `enable confirm` 会永久启用当前存档的现实重力；`enable` 只显示不可关闭的提示。
- 用 `default global preset zero_g` 让整个存档（包括之后新生成的实体和新掉落物）失重；用 `state @e preset zero_g` 只影响当前选中的实体。
- `custom <value> mps2` 按 m/s² 设置重力（如 `3.71 mps2` 等价于火星）；不写 `mps2` 时数值是相对地球的倍率。
- `zone add <id> <x> <y> <z> <radius> ...` 在当前维度创建（或替换）重力区域；区域优先级直接写数字（带 `options` 时写在选项串末尾），`zone list/remove/clear` 管理区域。
- 物理选项新增 `terminal=<0..1000|inherit>`，按格/tick 限制最大下落速度；未写时继承全局 `terminalVelocity`，`0` 表示禁用。
- 命令的参数、选项串（`options drag=...` 等）和更多示例见 **[COMMANDS.md](https://github.com/19136644525lxy/GravityphysicsLib/blob/main/COMMANDS.md)**。
- 配置文件位于 `config/gravityphysicslib.json`，包含默认重力倍率、阻力/跳跃/摔落模式、高速跳过参数、缓存 TTL、失重离地速度、零重力推力、零重力生物自主漂移开关、零重力视觉翻滚开关（`zeroGravityTumbling`）、终端速度和自定义预设；修改后执行 `/gravityphysicslib reload`。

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
