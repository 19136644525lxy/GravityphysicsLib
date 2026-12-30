![GravityPhysicsLib 模组图标](https://github.com/19136644525lxy/GravityphysicsLib/raw/main/common/src/main/resources/assets/gravityphysicslib/icon.png)

# GravityPhysicsLib

**面向 Minecraft 的现实重力系统与 API 模组**，以 Architectury API 作为跨平台底座，目前提供 **Fabric** 与 **NeoForge** 支持，后续会持续适配更多 Minecraft 版本。它把“现实重力”作为一套可配置、可扩展、可持久化的实体物理层提供给玩家和其他模组：玩家、生物、掉落物、投射物等实体都能按统一的重力倍率运动。

> **当前版本：`0.1.0-alpha`（测试分发）**。

## 功能

### 功能结构

```mermaid
flowchart TD
    GPL["GravityPhysicsLib"]
    GPL --> Physics["现实重力核心"]
    Physics --> Active["存档启用与重力校准"]
    Physics --> Terminal["终端速度与空气阻力"]
    GPL --> Presets["重力状态与预设"]
    Presets --> Builtins["13 个内置预设"]
    Presets --> Custom["自定义预设与物理选项"]
    GPL --> Layers["多层级控制"]
    Layers --> Defaults["全局 / 维度默认层"]
    Layers --> Entity["实体级状态"]
    Layers --> Zones["重力区域"]
    Layers --> Providers["GravityProvider"]
    GPL --> ZeroG["失重（0g）"]
    ZeroG --> Movement["三维推力移动"]
    ZeroG --> Pose["四元数全身姿态（鼠标三轴 + A/D 滚转）"]
    Pose --> FloatAnim["四肢漂浮与惯性动画"]
    ZeroG --> Mob["生物索敌与三维寻路"]
    ZeroG --> Look["解除上下视角限制（零重力旧单轴）"]
    GPL --> Elytra["鞘翅自由机动（可开关）"]
    Elytra --> ElytraAxes["鼠标横滚 / 纵俯仰（仅鼠标）"]
    GPL --> Shuffle["随机重力预设小游戏"]
    Shuffle --> ShuffleRun["开始 / 暂停 / 恢复 / 关闭"]
    Shuffle --> ShuffleInterval["interval / time 修改间隔"]
    Shuffle --> ShuffleMessages["中英文彩色广播与标题栏"]
    GPL --> Dev["开发者 API 与 ModMenu 配置"]
```

- **现实重力模式**：按存档启用地球重力（9.81 m/s²，约 0.024525 blocks/tick²）；该模式下玩家、生物与非生物实体统一使用物理重力。每个存档的激活状态**不可关闭**。
- **重力状态与预设**：内置 `vanilla`、`earth`、`moon`、`mars`、`jupiter`、`mercury`、`venus`、`sun`、`saturn`、`uranus`、`neptune`、`pluto`、`zero_g`，支持自定义倍率、优先级、持续时间；可在配置文件增加或覆盖预设，并用命令为单个状态覆盖物理选项。
- **加速度单位**：命令、API、状态对象同时提供 `m/s²` 与 `blocks/tick²` 两种单位；`status`/`query` 显示两种数值，命令支持 `custom <value> mps2` 直接按 m/s² 设置重力，API 提供按加速度读取/设置的方法。
- **实体级 / 默认层**：实体级状态只作用于选中的实体；`default global` 与 `default dimension` 提供持久化的全局/维度默认重力，决定以后生成的实体和新掉落物的行为。
- **重力区域/场**：在指定维度按“中心坐标 + 半径 + 重力状态 + 优先级”定义持久化区域；实体进入/离开区域时立即切换有效重力，区域与实体状态、默认层及 `GravityProvider` 统一按优先级解析。
- **终端速度**：可配置最大下落速度，支持每个状态/预设单独覆盖，服务器与客户端同步并在移动时钳制，避免无限加速。
- **完整物理校准**：生物的重力、空气阻力、跳跃、摔落伤害通过属性与 Mixin 校准；非生物实体通过 `Entity.getGravity()` / `getAirDrag()` 注入；默认无空气阻力。
- **失重（0g）自由漂浮、翻滚与生物活动**：站在地面的失重实体自动离地，之后在零重力下自由漂移；玩家可在零重力下按视线方向进行三维推力移动（W/S 前后、A/D 横移、Space/Shift 升降）。对敌对生物可在配置范围内主动获取目标（`zeroGravityMobAggro` / `zeroGravityMobAggroRange`）。服务端生物统一在 `aiStep` 中执行零重力移动，重写了 `travel`/`travelFlying` 的原版生物（如恶魂、悦灵、幻翼）也能正常受控：已有目标或敌对生物主动索敌后，会在障碍物间取路（有界 6 邻域三维 A*，`zeroGravityMobPathfinding`）并沿路径进行三维追踪，无目标时会周期自主漂移；飞行、水生与地面生物使用不同速度/推力档位。旁观、创造飞行、睡眠、乘客、`NoAI`、`NoGravity`、鞘翅、水/熔岩中除外。
- **失重全身三维姿态与自然漂浮动画（玩家）**：开启 `zeroGravityTumbling`（默认开启）后，零重力玩家用一个四元数表示全身姿态，不再只有局部滚转。鼠标移动绕身体自身轴直接驱动全身转动（无万向节锁，也没有 ±90° 俯仰硬限位）；A/D 横移绕身体局部 Z 轴产生滚转，持续按住可连续 360° 旋转，无输入时不会自动空转。`zeroGravitySpinDamping` 默认 `0.85`（0.5–1.0，越小停得越快），`zeroGravitySpinMaxSpeed` 默认 `3.0°/tick`（0.5–10）限制 A/D 滚转角速度。松手后 `zeroGravityPlayerSelfStabilize`（默认开启）只会收紧余转制动（阻尼上限 0.72），不会把身体回正或复位；关闭后仅按正常阻尼滑行衰减。逻辑姿态在鼠标输入时即时更新并写回实体 `yRot/xRot`，相机与模型的显示姿态再按真实帧间隔以 48/s 的指数响应沿最短弧平滑（单帧间隔上限 0.1 秒），避免鼠标事件突发造成画面抖动。第三人称模型与第一人称相机共用同一显示姿态；模型按身体相对旋转，头部由全身姿态承担，四肢以真实转向速率（°/tick，以 3°/tick 归一化并限幅）驱动克制的小幅漂浮、不对称呼吸相位与惯性滞后，原先过大的外展和摆动已收紧；这套四肢动画在鞘翅滑翔时停用，保留原版鞘翅翼姿。其他玩家看到的是服务器下发的姿态，以最短弧平滑过渡。实体前向始终与姿态一致，因此移动、瞄准和射线方向与视觉一致；碰撞箱不会随姿态旋转。
- **第一人称相机与上下视角解锁**：`zeroGravityCameraRoll`（默认关闭，需主动开启）只在零重力全身姿态生效时，于第一人称让相机使用同一个本地全身显示姿态，俯仰、偏航与滚转都随鼠标即时变化，无需等待服务器往返；F5 背后的第三人称与 F5 两次的正面第三人称保留原版相机朝向和环绕位置，不会被 `Q` 覆盖，角色模型仍按全身姿态渲染。相机跟随默认关闭以避免眩晕；旧配置中显式保存的值保留，恢复默认并保存后为关闭。关闭时第一人称视角不应用零重力身体滚转，保留身体前向的常规转向。相机使用本模组的三维姿态时，`FirstPersonHandsAndItemsRendererMixin` 在第一人称手臂/手持物提交前去掉叠加在相机上的额外视角俯仰/偏航（恢复为原版手部摆动分量），只保留原版挥动、使用物品等动作，避免手臂反向旋转或横穿画面。`zeroGravityUnlimitedLook`（默认开启）控制旧单轴路径的 ±90° 俯仰解锁：开启时，符合零重力姿态资格的玩家，以及所有重力倍率下正在鞘翅滑翔的玩家，都可在未被四元数处理器接管时绕过原版夹取；未开启鞘翅自由机动时，鞘翅沿这条路径只解锁俯仰、仍保持原版滑翔姿态。全身鼠标转向本身不受该俯仰开关限制；`zeroGravityTumbling=false` 只关闭零重力全身姿态、A/D 滚转与零重力相机跟随，不影响独立的鞘翅自由机动。
- **鞘翅自由机动（可开关）**：`elytraRollEnabled` 默认关闭，适用于所有重力倍率，与 `zeroGravityTumbling`、`zeroGravityCameraRoll` 独立。开启后，存活且正在鞘翅滑翔、非旁观/乘客/非自动旋转攻击的玩家只通过鼠标控制姿态：横向移动绕身体纵轴直接滚转（向右使右翼下压，增益 1.5），纵向移动绕已经滚转后的身体局部右轴直接俯仰（增益 1.25，向下使机头下俯），因此可连续滚转并越过原版 ±90° 俯仰限制。没有 A/D 偏航或按键滚筒，也没有按键余转和自动回正；A/D 仍是普通移动键，其效果沿用原版滑翔行为。鼠标转向即时更新逻辑姿态和前进方向，仅用于四肢表现的动画速率每 tick 平滑衰减，不再次积分转向。相机与模型显示姿态按 48/s 指数响应做短弧平滑。本模组只改变飞控外观与第一人称视角，不改变原版鞘翅速度、下落、烟花加速或碰撞规则；第三人称以原版俯卧滑翔坐标系为基准，将飞控滚转、俯仰与前进方向转换为模型姿态，在俯卧基姿上围绕机体纵轴滚转，同时保留原版手臂与鞘翅翼动画；第一人称手臂及手持物（包括烟花）不再叠加原版额外视角偏移，仍保留挥动和使用动画。客户端复用 `gravityphysicslib:gravity_orientation` 上报姿态，服务端按鞘翅资格单独授权并经既有快照转发；其他玩家即使未为自己开启该功能也能看到滑翔者的同步姿态。停止滑翔、旁观、被骑乘或关闭开关后恢复原版。
- **高速区块跳过**：玩家高速水平移动时跳过途经区块的加载；跳过期间保留玩家所在区块的 5×5 局部加载锚点与实体追踪，让鞘翅与烟花继续正常工作；停下、传送、换维度或退出时恢复/释放。`chunkSkipEnabled` 默认开启，可在 Fabric 配置界面“操控参数”页签或 JSON 中切换。`chunkSkipEnabled` 默认开启，可在 Fabric 配置界面“操控参数”页签或 JSON 中切换。`chunkSkipEnabled` 默认开启，可在 Fabric 配置界面“操控参数”页签或 JSON 中切换。`chunkSkipEnabled` 默认开启，可在 Fabric 配置界面“操控参数”页签或 JSON 中切换。`chunkSkipEnabled` 默认开启，可在 Fabric 配置界面“操控参数”页签或 JSON 中切换。
- **对模组友好**：提供 `GravityService`、`GravityProvider`、`GravityChangeEvent`、`GravityComputeEvent`、`GravityZone` 等 API，支持生命周期管理、默认层、区域、终端速度、每状态物理选项与有效重力缓存。
- **性能热路径优化**：有效重力按实体缓存（存在重力区域时最多缓存 1 tick），服务器世界数据与维度键复用缓存；自主漂移先检查冲量调度再解析重力；目标追踪避障方向懒生成并在服务端缓存（无障碍方向 4 tick、受阻方向 2 tick）；未激活时跳过全实体属性扫描与周期同步，仅在属性修饰值变化时更新；未激活时客户端同步直接返回空快照。姿态上行采用变化驱动：首次立即发送，之后仅旋转或动画速率变化超过阈值时发送，稳定时每秒保活；服务端忽略同源同姿态的保活重发，不触发新一轮广播。零重力追击的同一生物-目标路径固定复用 10 tick，不再因目标每 tick 移动而立即重算；全局每 tick 寻路搜索上限仍为 8，实时追踪与避障方向继续每 tick 更新。以上是本轮代码优化，真实流量与寻路耗时仍待实机验收。
- **ModMenu 配置界面（Fabric）**：安装 ModMenu 后可从模组列表直接打开配置界面。设置页分为三个页签：“姿态与视角”包含模型翻滚（全身姿态）、第一人称相机跟随全身姿态、鞘翅自由机动、松手制动余转与解除上下视角限制（零重力 / 未开启自由机动时的鞘翅单轴俯仰）；“生物”包含自主漂移、主动索敌、三维寻路与索敌范围；“操控参数”顶部包含高速区块跳过开关（`chunkSkipEnabled`，默认开启），其下是零重力推力、离地速度、滚转阻尼与滚转最大角速度上限。开关均为整行可点击的胶囊滑动开关，滑块采用统一的主题化样式。零重力相机跟随与鞘翅自由机动默认都关闭；开启零重力相机跟随后显示琥珀色眩晕警示卡：提示在同一行说明视角跟随效果与眩晕风险，并用连字符 `-` 直接衔接具体配置项名称“第一人称相机跟随全身姿态”（英文为“Motion sickness risk; disable if needed - Camera follows body attitude”），不添加额外的圆点或换行，关闭后隐藏。保存后写回配置，单人游戏会对集成服务端执行热重载，使修改立即生效。底部“恢复默认”会先弹出二次确认卡，说明将恢复界面管理的全部 14 项设置；选择“取消”或按 Esc 只退出确认、不会改动草稿，选择“确认恢复”后才恢复这些项并用页内清单列出实际变化的配置项。其中第一人称相机跟随全身姿态与鞘翅自由机动默认关闭，恢复默认后为“关”；高速区块跳过默认开启，若草稿中曾关闭，恢复默认会重新开启它。重置只修改尚未保存的草稿（保留自定义预设与 JSON 高级字段），点击“保存”后才会写盘生效，点击“取消”仍可放弃。切换开关或拖动滑块时，底部会短暂显示带具体配置项名称的结果提示（如“已关闭 · 高速区块跳过”“已设为 0.05 · 零重力推力”）；全部已是默认值时提示“已是默认值 · 全部配置项”。模组条目的“网站”与“问题”按钮分别打开项目主页和 Issues 页面（来自 fabric.mod.json 的 contact.homepage 与 contact.issues）。
- **随机重力预设小游戏**：启用当前存档的现实重力后，可用 `/gravityphysicslib shuffle start [seconds]` 随机启动任意重力预设（内置与自定义预设均可），默认每 300 秒切换一次，时间范围为 1–86400 秒。运行中可用 `shuffle interval <seconds>`（别名 `time`）随时修改切换间隔，倒计时重置为新区间（暂停时保持暂停）。切换时向全服广播当前预设，并在屏幕标题栏只显示当前预设的彩色名称（标题栏不带其他文字）；客户端按自己的语言显示中文/英文预设名，并为每个预设显示对应颜色。剩余最后 10 秒时，标题栏只显示每秒更新的倒计时数字 10→1（金色到 10–4 秒、红色 3–1 秒，不发送聊天消息），暂停、关闭、修改间隔或未启用重力时会清除标题栏倒计时。可随时 `pause`、`resume`、`stop` 或 `status`：暂停会冻结倒计时且不切换下一个预设；关闭会立即把全局默认重力恢复为地球。小游戏状态随存档保存，重启服务器后会继续；未启用重力的存档执行命令时只显示“请开启重力”提示，并提供可点击的 `/gravityphysicslib enable confirm` 按钮。
- **中英文本地化**：提供 `en_us` / `zh_cn` 语言文件；命令反馈、状态显示、选项解析错误、配置界面文本，以及 Fabric Mod Menu / NeoForge 模组列表中的名称和描述均支持本地化。
- **持久化与配置**：存档数据保存在 `world.dat`（含实体状态、默认层、重力区域与随机重力小游戏状态），JSON 配置位于 `config/gravityphysicslib.json`，可通过 `/gravityphysicslib reload` 热重载。

## 环境要求

> 以下为当前 `0.1.0-alpha` 版本的适配环境；后续新增的 Minecraft 版本会在此补充。

- Minecraft **26.4**；Java **25**。
- Fabric：Fabric Loader `>=0.20.1`、Fabric API `0.169.4+26.4`、Architectury API `>=23.2.3 <24.0.0`；配置界面为可选功能，需要另行安装 ModMenu（22.x）。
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
/gravityphysicslib shuffle start 300
/gravityphysicslib shuffle interval 120
/gravityphysicslib shuffle pause
/gravityphysicslib shuffle resume
/gravityphysicslib shuffle stop
```

- `enable confirm` 会永久启用当前存档的现实重力；`enable` 只显示不可关闭的提示。
- 用 `default global preset zero_g` 让整个存档（包括之后新生成的实体和新掉落物）失重；用 `state @e preset zero_g` 只影响当前选中的实体。
- `custom <value> mps2` 按 m/s² 设置重力（如 `3.71 mps2` 等价于火星）；不写 `mps2` 时数值是相对地球的倍率。
- `zone add <id> <x> <y> <z> <radius> ...` 在当前维度创建（或替换）重力区域；区域优先级直接写数字（带 `options` 时写在选项串末尾），`zone list/remove/clear` 管理区域。
- 随机重力小游戏：`/gravityphysicslib shuffle start [seconds]` 在已启用重力的存档中随机启用一个预设并开始倒计时（默认 300 秒）；`interval <seconds>`（或 `time <seconds>`）修改切换间隔并重置倒计时；`pause` 冻结当前预设与倒计时，`resume` 继续，`stop` 停止并立即把全局默认恢复为 `earth`，`status` 查看状态。剩余最后 10 秒时标题栏只显示每秒更新的倒计时数字 10→1（不发送聊天）。小游戏使用全局默认层，已有的维度默认、实体状态、区域或 `GravityProvider` 若优先级更高仍会覆盖它。
- 物理选项新增 `terminal=<0..1000|inherit>`，按格/tick 限制最大下落速度；未写时继承全局 `terminalVelocity`，`0` 表示禁用。
- 命令的参数、选项串（`options drag=...` 等）和更多示例见 **[COMMANDS.md](https://github.com/19136644525lxy/GravityphysicsLib/blob/main/COMMANDS.md)**。
- 配置文件位于 `config/gravityphysicslib.json`，包含默认重力倍率、阻力/跳跃/摔落模式、高速区块跳过开关（`chunkSkipEnabled`，默认开启，也可在 Fabric 配置界面“操控参数”中切换）与阈值参数、缓存 TTL、失重离地速度、零重力推力、零重力生物自主漂移开关、零重力全身视觉姿态开关（`zeroGravityTumbling`，默认开启）、零重力第一人称相机跟随全身姿态开关（`zeroGravityCameraRoll`，默认关闭，需主动开启以免眩晕）、鞘翅自由机动开关（`elytraRollEnabled`，默认关闭，开启后仅用鼠标横向滚转、纵向俯仰，无按键偏航，第三人称与第一人称同步，适用于任意重力）、解除上下视角限制开关（`zeroGravityUnlimitedLook`，默认开启，控制零重力旧单轴路径与未开启自由机动时的鞘翅俯仰）、敌对生物主动索敌开关与范围（`zeroGravityMobAggro`、`zeroGravityMobAggroRange`）、生物三维寻路开关（`zeroGravityMobPathfinding`）、零重力松手制动余转开关（`zeroGravityPlayerSelfStabilize`，默认开启，只制动零重力滚转余转、不回正，不参与鞘翅鼠标飞控）、零重力滚转阻尼与角速度上限（`zeroGravitySpinDamping` 默认 0.85、`zeroGravitySpinMaxSpeed` 默认 3.0°/tick，均只用于零重力操控）、终端速度和自定义预设；当前 `configVersion` 为 6。修改后执行 `/gravityphysicslib reload`。Fabric 客户端安装 ModMenu 后也可从模组列表打开图形配置界面；该界面修改客户端本地的 `config/gravityphysicslib.json`，单人游戏保存时会热重载集成服务端，多人服务器需在服务端修改配置并执行 reload。

## 给模组开发者的 API

对外 API 位于 `github.yifei.gravityphysicslib.api` 包，入口是：

```java
GravityService gravity = GravityPhysicsLibApi.service();
```

API 文档（含依赖坐标、所有方法、优先级/默认层、Provider/事件、物理选项与失重行为、配置表、示例）见 **[API.md](https://github.com/19136644525lxy/GravityphysicsLib/blob/main/API.md)**。

## 从源码构建

当前 26.4 适配版本需要 Java 25 和项目自带的 Gradle Wrapper：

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
