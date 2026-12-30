# GravityPhysicsLib 指令文档

本文件是 `/gravityphysicslib` 指令树的完整参考。所有指令都在服务端执行，权限要求统一为 `Permissions.COMMANDS_GAMEMASTER`（26.4 权限系统中的 OP 2 / Gamemaster 级）。

阅读约定：

- `<参数>` 为必填，`[参数]` 为可选，`a|b` 表示二选一；尖括号和方括号本身不是输入内容。
- 实体选择器使用原版语法（例如 `@e`、`@e[type=item]`、`@s`、玩家名）。`targets` 可以匹配多个实体且必须至少匹配一个；`target` 只允许匹配恰好一个实体。
- `zone add` 的 `x y z` 是绝对坐标数值，不支持 `~` 或 `^` 相对坐标。
- 预设名、物理选项键不区分大小写；`options` 后的选项串整体作为一个参数输入（贪婪字符串）。
- 客户端只负责按各自语言显示消息与标题栏；小游戏广播和状态都由服务端统一计算。

> 现实重力开关是**单存档生效且不可逆**的：第一次执行 `enable confirm`（或别名 `activate confirm`）后，该存档会永久处于现实重力模式，不能关闭。

## 指令总览

### 启用、查询与重载

```mermaid
flowchart TD
    Root["/gravityphysicslib"]
    Root --> Enable["enable"]
    Enable --> Confirm["confirm 永久启用"]
    Root --> Activate["activate（兼容别名）"]
    Activate --> Confirm
    Root --> Status["status 查看状态"]
    Root --> Query["query 目标 可选"]
    Root --> Reload["reload 重载配置"]
```

| 指令 | 作用 |
|---|---|
| `/gravityphysicslib enable` | 只提示“启用后不可关闭”，不会启用 |
| `/gravityphysicslib enable confirm` | 启用当前存档的现实重力（不可逆） |
| `/gravityphysicslib activate` | `enable` 的兼容别名 |
| `/gravityphysicslib activate confirm` | 同 `enable confirm`（兼容别名） |
| `/gravityphysicslib status` | 查看存档是否启用、默认层、物理模式、高速跳过、终端速度和区域数量 |
| `/gravityphysicslib query` | 查看存档默认层、配置回退系数/加速度、终端速度和区域数量 |
| `/gravityphysicslib query <target>` | 查看单个实体当前的有效重力状态、终端速度与优先级 |
| `/gravityphysicslib reload` | 重新读取 `config/gravityphysicslib.json` 并刷新实体属性与客户端同步 |

### 默认层、实体状态与区域

```mermaid
flowchart TD
    Root["/gravityphysicslib"]
    Root --> Default["default"]
    Default --> Global["global"]
    Default --> Dimension["dimension"]
    Global --> DefaultPreset["preset 名称 可选 options"]
    Global --> DefaultCustom["custom 数值 可选 mps2、options"]
    Global --> DefaultClear["clear"]
    Dimension --> DefaultPreset
    Dimension --> DefaultCustom
    Dimension --> DefaultClear
    Root --> Zone["zone"]
    Zone --> ZoneList["list"]
    Zone --> ZoneRemove["remove 区域id"]
    Zone --> ZoneClear["clear"]
    Zone --> ZoneAdd["add 区域id x y z 半径"]
    ZoneAdd --> ZonePreset["preset 名称 可选 options 或 priority"]
    ZoneAdd --> ZoneCustom["custom 数值 可选 mps2、options 或 priority"]
    Root --> State["state 目标列表"]
    State --> StatePreset["preset 名称 可选 options 或 priority"]
    State --> StateCustom["custom 数值 可选 mps2、options 或 priority"]
    State --> StateClear["clear 优先级 可选"]
```

| 指令 | 作用 |
|---|---|
| `/gravityphysicslib default global\|dimension preset <name> [options <opts>]` | 用预设设置全局/维度默认层 |
| `/gravityphysicslib default global\|dimension custom <value> [mps2] [options <opts>]` | 用自定义倍率或 m/s² 设置全局/维度默认层 |
| `/gravityphysicslib default global\|dimension clear` | 清除全局/维度默认层 |
| `/gravityphysicslib state <targets> preset <name> [priority]` | 用预设设置选中实体的实体级状态 |
| `/gravityphysicslib state <targets> preset <name> options <opts>` | 用预设并覆盖物理选项；优先级可在选项串末尾以空白加整数给出 |
| `/gravityphysicslib state <targets> custom <value> [mps2] [priority]` | 用自定义倍率或 m/s² 设置实体级状态 |
| `/gravityphysicslib state <targets> custom <value> [mps2] options <opts>` | 用自定义重力并覆盖物理选项；优先级可在选项串末尾以空白加整数给出 |
| `/gravityphysicslib state <targets> clear [priority]` | 清除实体级状态（不带 `priority` 时清除该实体全部状态） |
| `/gravityphysicslib zone list` | 列出当前维度的重力区域 |
| `/gravityphysicslib zone add <id> <x> <y> <z> <radius> preset <name> [priority]` | 用预设创建/替换当前维度的球形重力区域 |
| `/gravityphysicslib zone add <id> <x> <y> <z> <radius> preset <name> options <opts>` | 用预设和覆盖选项创建/替换区域；优先级可在选项串末尾给出 |
| `/gravityphysicslib zone add <id> <x> <y> <z> <radius> custom <value> [mps2] [priority]` | 用自定义重力创建/替换当前维度的球形重力区域 |
| `/gravityphysicslib zone add <id> <x> <y> <z> <radius> custom <value> [mps2] options <opts>` | 用自定义重力和覆盖选项创建/替换区域；优先级可在选项串末尾给出 |
| `/gravityphysicslib zone remove <id>` | 移除当前维度指定 id 的区域 |
| `/gravityphysicslib zone clear` | 清除当前维度的全部区域 |

### 随机重力预设小游戏

```mermaid
flowchart TD
    Shuffle["/gravityphysicslib shuffle"]
    Shuffle --> Start["start 秒数 可选 默认 300"]
    Shuffle --> Pause["pause"]
    Shuffle --> Resume["resume"]
    Shuffle --> Stop["stop"]
    Shuffle --> ShuffleStatus["status"]
    Shuffle --> Interval["interval 秒数 1–86400"]
    Shuffle --> Time["time 秒数 interval 的别名"]
```

| 指令 | 作用 |
|---|---|
| `/gravityphysicslib shuffle start [seconds]` | 启动小游戏并立即随机启用一个预设；`seconds` 默认 300，范围 1–86400 秒；未启用重力时只提示开启 |
| `/gravityphysicslib shuffle pause` | 暂停随机切换，保留当前预设与剩余时间，不会切到下一个预设 |
| `/gravityphysicslib shuffle resume` | 从暂停处继续倒计时 |
| `/gravityphysicslib shuffle stop` | 关闭小游戏并立即把全局默认重力恢复为地球（`earth`） |
| `/gravityphysicslib shuffle status` | 查看小游戏运行/暂停状态、当前预设、间隔与剩余时间 |
| `/gravityphysicslib shuffle interval <seconds>` | 修改切换间隔（运行中/暂停中均可），保留当前预设并把下一次切换倒计时重置为新区间；暂停时保持暂停 |
| `/gravityphysicslib shuffle time <seconds>` | `shuffle interval <seconds>` 的别名，行为完全相同 |

所有 `preset <name>` 的 `name` 都支持 Tab 补全，候选来自内置预设以及 `config/gravityphysicslib.json` 中定义的 `presets`，执行 `/gravityphysicslib reload` 后补全列表会同步更新。`zone remove <id>` 会补全当前维度已有的区域 id。子命令与 `preset`、`custom`、`options`、`mps2` 等字面量由 Brigadier 补全；数值参数没有候选项，但会按类型与范围校验（`priority` 为整数，`radius`、`seconds` 还有范围限制）。

## 参数说明

| 参数 | 说明 |
|---|---|
| `targets` | 一个或多个实体选择器，如 `@e`、`@a`、`@e[type=item]`、`@s`、玩家名；必须至少匹配一个实体 |
| `target` | 单个实体选择器；必须恰好匹配一个实体 |
| `<name>` | 预设 id：内置 `vanilla`、`earth`、`moon`、`mars`、`jupiter`、`mercury`、`venus`、`sun`、`saturn`、`uranus`、`neptune`、`pluto`、`zero_g`，以及配置中定义的自定义预设；不区分大小写 |
| `<value>` | 默认是相对地球重力的倍率，范围 `0`–`40`；`1.0` = 地球重力，`0` = 失重。带 `mps2` 时表示 m/s²，可用范围 `0`–`392.4`（40 × 9.81），内部换算为 factor；超过 40 倍地球重力的值会被拒绝 |
| `mps2` | 可选字面量，放在 `<value>` 后，表示 `<value>` 以 m/s² 为单位 |
| `priority` | 状态/区域优先级，整数（可为负数），默认 `0`；数字越大越优先。默认层不接受优先级，始终处在最低层 |
| `<opts>` | 逗号分隔的 `键=值` 物理选项串，见下一节；选项项之间不能有空格。`state`/`zone` 中可在选项串末尾空一格再写优先级整数 |
| `options inherit` | 等价于不给 `options` 参数；单独写 `options inherit` 表示全部继承全局配置 |
| `seconds` | `shuffle` 的秒数参数，整数，范围 `1`–`86400`；`shuffle start` 省略时为 `300`，`shuffle interval`/`shuffle time` 必填 |
| `x` `y` `z` | 区域球心绝对坐标，普通数值，不支持 `~` 或 `^` |
| `radius` | 球形区域半径，单位方块，范围 `0.01`–`100000` |
| `zone id` | 当前维度内的区域 id，单个不含空白的词；重复 `add` 同一 id 会替换旧区域 |

`state` 与 `zone` 的优先级写法（`priority` 都是可选的，省略即 `0`）：

```mcfunction
# 不写 options：优先级是独立参数
/gravityphysicslib state @e preset moon 10
/gravityphysicslib state @e custom 3.71 mps2 10
/gravityphysicslib state @e custom 1.5 10

# 写 options：优先级写在 options 贪婪字符串的末尾
/gravityphysicslib state @e preset moon options drag=vanilla,jump=constant_height 10
/gravityphysicslib state @e custom 3.71 mps2 options terminal=0.5 10
/gravityphysicslib zone add lunar 100 64 0 24 preset moon options terminal=0.3 10
```

- 不写 `options` 时，优先级是独立的整数参数，如 `... preset <name> <priority>` 或 `... custom <value> [mps2] <priority>`。
- 写 `options` 时，Brigadier 会把 `options` 后面的整段文本（包括末尾看起来独立的数字）都作为同一个字符串参数接收；命令再把最后一个空白后的整数识别为优先级并取出。若末尾不是整数，则整段文本都按选项解析、优先级为 `0`，由选项解析器报告错误（如果文本本身不是合法选项）。
- `default` 层不接受 `priority`。

## 指令行为与失败提示

- **未知预设**：命令失败并列出当前全部可用预设 id（内置与自定义），不会修改任何状态。
- **非法物理选项**：命令失败并输出解析原因，不会部分应用；未知键、空项、`inherit` 与其他项混用、`terminal` 越界等都会被拒绝。
- **区域参数非法**：`zone add` 的 id、坐标或半径不合法时会失败并说明原因；`zone remove` 找不到指定 id 时也会失败提示。
- **选择器无匹配或数量不符**：`targets` 至少匹配一个实体、`target` 恰好匹配一个实体，否则由原版选择器报错，不会修改状态。
- **参数越界**：`<value>`、`radius`、`seconds`、`<opts>` 中的数值在参数解析或命令逻辑中校验，失败不会写入存档。
- **权限不足**：根节点统一要求 Gamemaster 权限，所有子命令继承该检查。

## 实体级状态、区域与默认层

- `state <targets> ...` 是**实体级**状态，只作用于命令选中的实体。它不会自动继承给以后新生成的实体（包括之后掉落的物品）。
- `zone add ...` 创建的**重力区域**保存在当前维度，影响进入球形范围的所有实体；离开后恢复为默认层/实体状态/区域/provider 解析结果。区域按 `state.priority()`（即 `priority` 参数）参与比较。
- 如果希望以后生成的实体、新掉落的物品也使用同一重力，请使用 `default global`（整个存档）或 `default dimension`（当前维度）：
  - `/gravityphysicslib default global preset zero_g`
  - `/gravityphysicslib default dimension preset moon`
- 解析有效重力时从低到高依次考虑：配置回退（仅在没有全局默认时）→ 全局默认 → 维度默认 → 实体级状态 → 当前维度内包含该实体的区域 → `GravityProvider`。每一步只有优先级**严格大于**当前结果时才会替换；provider 按其 `priority()` 降序查询。默认层的固定优先级极低，通常的 `priority=0` 或更高值都会覆盖默认层；同优先级时先解析者保留（实体状态优先于区域，区域优先于 provider）。
- `state ... clear` 不带 `priority` 时清除该实体的全部实体级状态；带 `priority` 时只清除该优先级的一条状态。
- 使用 `preset <name>` 且**不写** `options` 时，沿用预设自身的物理选项（配置中定义的预设可以带选项；内置预设默认全部继承）。写了 `options` 则用命令行选项替换该状态的选项，未提到的字段继承全局配置。

## 物理选项 `<opts>`

`<opts>` 为逗号分隔的 `键=值`，大小写不敏感：

| 键 | 允许值 | 含义 |
|---|---|---|
| `drag` | `off`、`vanilla`、`inherit` | 空气阻力：关闭（默认）/ 原版阻力 / 继承全局配置 |
| `jump` | `realistic`、`constant_height`、`inherit` | 跳跃：真实跳速（高度随重力变化）/ 保持原版跳高 / 继承 |
| `fall` | `calibrated`、`vanilla`、`inherit` | 摔落伤害：按重力等效落差校准 / 原版公式 / 继承 |
| `terminal` | `0`–`1000` 的数值、`inherit` | 最大下落速度（格/tick）：`0` 显式禁用，`inherit` 使用全局 `terminalVelocity` |

- 未出现的键继承全局 `config/gravityphysicslib.json` 中对应的 `dragMode`、`jumpMode`、`fallDamageMode`、`terminalVelocity`。
- 整体写 `options inherit` 会把四项都设为继承。
- 非法字符串、空项、未知键、`inherit` 与其他项混用、`terminal` 为负数/NaN/超过 1000 都会让命令失败并输出原因，不会部分应用。

示例：

```mcfunction
/gravityphysicslib state @e preset zero_g
/gravityphysicslib state @e[type=item] preset zero_g
/gravityphysicslib state @e preset moon options drag=vanilla,jump=constant_height 10
/gravityphysicslib state @a custom 0.5 5
/gravityphysicslib state @a custom 3.71 mps2 5
/gravityphysicslib state @e custom 3.71 mps2 options terminal=0.5 7
/gravityphysicslib state @e clear 10
/gravityphysicslib state @e clear
/gravityphysicslib default global preset earth
/gravityphysicslib default dimension preset moon options jump=constant_height
/gravityphysicslib default global custom 9.81 mps2
/gravityphysicslib default global clear
/gravityphysicslib zone add lunar 100 64 0 24 preset moon options terminal=0.3 10
/gravityphysicslib zone add high 200 80 0 16 custom 19.62 mps2 20
/gravityphysicslib zone list
/gravityphysicslib zone remove lunar
/gravityphysicslib zone clear
/gravityphysicslib shuffle start
/gravityphysicslib shuffle start 120
/gravityphysicslib shuffle status
/gravityphysicslib shuffle interval 60
/gravityphysicslib shuffle time 600
/gravityphysicslib shuffle pause
/gravityphysicslib shuffle resume
/gravityphysicslib shuffle stop
```

## 随机重力预设小游戏

小游戏必须先在该存档启用现实重力（`/gravityphysicslib enable confirm`）。未启用时执行任何 `shuffle` 子命令只会向执行者显示带颜色的“请开启重力”提示和可点击的 `[点击开启重力]`（执行 `/gravityphysicslib enable confirm`），不会启动小游戏、不会修改重力，也不会向其他玩家广播。

### 子指令与行为

| 子指令 | 作用 |
|---|---|
| `/gravityphysicslib shuffle start [seconds]` | 立即随机启用一个预设作为全局默认层并开始倒计时；`seconds` 默认 **300**（5 分钟），范围 1–86400 秒 |
| `/gravityphysicslib shuffle pause` | 冻结倒计时，保留当前预设与剩余时间；不会切换到下一个预设，也不会改变当前重力 |
| `/gravityphysicslib shuffle resume` | 从暂停前的剩余时间继续倒计时 |
| `/gravityphysicslib shuffle stop` | 关闭小游戏并立即把**全局默认重力**恢复为地球（`earth`） |
| `/gravityphysicslib shuffle status` | 只向执行者显示运行/暂停状态、当前预设、切换间隔与剩余秒数 |
| `/gravityphysicslib shuffle interval <seconds>` | 修改切换间隔（运行中/暂停中均可），保留当前预设并把下一次切换倒计时重置为新区间 |
| `/gravityphysicslib shuffle time <seconds>` | `interval` 的别名，行为完全相同 |

### 随机、广播与状态规则

- 候选来自全部内置预设与 `config/gravityphysicslib.json` 中定义的自定义预设；启动时立刻随机选一个，之后每隔指定秒数再随机切换。候选多于一个时不会连续两次选中同一个预设。
- 启动与每次切换会向所有在线玩家广播当前预设名与加速度；`pause`、`resume`、`stop`、`interval`/`time` 成功时也会向全服广播对应状态。`start`/`pause`/`resume`/`stop`/`interval`/`time` 成功时若由非玩家执行者（控制台/命令方块）操作，除了向在线玩家广播外还会向执行者回执一份；`status` 和所有失败/状态提示只回复执行者。
- 启动与每次切换时，还会在所有在线玩家的屏幕标题栏只显示当前预设的彩色名称（淡入 10 tick、停留 70 tick、淡出 20 tick）；标题栏不显示加速度、间隔或其他文字。
- 最后 10 秒（剩余 10 秒到 1 秒）标题栏只显示每秒更新的倒计时数字 10→1：10–4 秒为金色，3–1 秒为红色，数字加粗；倒计时只显示在标题栏，不发送聊天消息。暂停、关闭、修改间隔或未启用重力时会清除标题栏倒计时；恢复或重新开始后会从 10 秒重新开始显示。启动或切换预设后的预设名标题若间隔不足 10 秒，会被下一 tick 的倒计时数字替换。
- 预设名使用可翻译文本，每位玩家按自己的客户端语言显示中文或英文；自定义预设没有对应翻译时回退显示其英文 id，并使用默认粉色。
- 修改间隔：`interval`/`time` 的范围为 1–86400 秒。运行中修改不会立即切换预设，当前预设保持不变，下一次切换倒计时重置为新间隔；暂停中修改会保持暂停，恢复后按新间隔的完整倒计时继续。若间隔未变化、游戏未运行或未启用重力，会给出对应原因且不修改状态。
- 常见返回：已运行再执行 `start` 不会重启，也不会应用新的 `seconds` 或改变间隔，只报告当前预设和剩余时间（并区分运行中/已暂停）；已暂停再 `pause`、未暂停再 `resume`、未运行执行 `pause`/`resume`/`stop`/`status`/`interval`/`time`、以及当前没有可用预设时，都会给出对应提示且不修改状态。
- 小游戏状态（是否运行、是否暂停、间隔秒数、剩余 tick、当前预设 id）保存在 `data/gravityphysicslib/world.dat`，重启服务器后会继续。
- 小游戏通过全局默认层写入/轮流切换预设；若已有更高优先级的维度默认、实体级状态、重力区域或 `GravityProvider`，这些覆盖仍然生效（见“实体级状态、区域与默认层”）。`stop` 只清除小游戏状态并把全局默认层设为 `earth`，不会清除维度默认、实体状态、区域或 provider。
- `status` 在未运行或未启用重力时返回失败/提示消息；暂停状态会明确显示“已暂停”和剩余秒数。

预设中英文显示名与颜色映射（颜色为 RGB 十六进制）：

| 预设 id | 中文名 | English | 颜色 |
|---|---|---|---|
| `vanilla` | 原版 | Vanilla | `#AAAAAA` |
| `earth` | 地球 | Earth | `#55FF55` |
| `moon` | 月球 | Moon | `#E6E6FA` |
| `mars` | 火星 | Mars | `#FF7043` |
| `jupiter` | 木星 | Jupiter | `#FFB000` |
| `mercury` | 水星 | Mercury | `#9FA8B8` |
| `venus` | 金星 | Venus | `#FFC0CB` |
| `sun` | 太阳 | Sun | `#FFFF55` |
| `saturn` | 土星 | Saturn | `#D8C48A` |
| `uranus` | 天王星 | Uranus | `#66E0E0` |
| `neptune` | 海王星 | Neptune | `#5B8CFF` |
| `pluto` | 冥王星 | Pluto | `#B39DDB` |
| `zero_g` | 零重力 | Zero-G | `#55FFFF` |

语言文件位于 `common/src/main/resources/assets/gravityphysicslib/lang/en_us.json` 与 `zh_cn.json`；显示名键为 `gravityphysicslib.preset.<id>`，小游戏提示键以 `gravityphysicslib.command.shuffle.` 开头。

## 查询与重载

- `/gravityphysicslib status`：显示是否已激活实际重力、默认层、当前维度的物理模式、高速区块跳过、终端速度（格/tick）和区域数量。激活状态为“未启用”时返回码为 0。
- `/gravityphysicslib query`：显示激活状态、全局/当前维度默认、配置回退倍率的加速（blocks/tick² 与 m/s²）、终端速度（格/tick）和当前维度区域数量。
- `/gravityphysicslib query @s`：显示目标实体的有效状态 id、倍率、实际加速度（blocks/tick² 与 m/s²）、终端速度、优先级以及存档是否已启用。
- `/gravityphysicslib reload`：重新读取配置文件（包括 `presets`、`zeroGravityLift`、`terminalVelocity`、`zeroGravityThrust`、`zeroGravityMobWander`、`zeroGravityTumbling`（默认开启）、`zeroGravityCameraRoll`（默认关闭，开启后第一人称相机跟随零重力全身姿态）、`elytraRollEnabled`（默认关闭，开启后所有重力下鞘翅仅用鼠标横向滚转、纵向俯仰，无 A/D 偏航）、`zeroGravityUnlimitedLook`（默认开启，解锁零重力旧单轴路径与未开启鞘翅自由机动时的鞘翅俯仰；自由机动开启时由新飞控接管）、`zeroGravityMobAggro`、`zeroGravityMobAggroRange`、`zeroGravityMobPathfinding`、`zeroGravityPlayerSelfStabilize`（默认开启，只制动零重力滚转余转，不参与鞘翅鼠标飞控）、`zeroGravitySpinDamping`、`zeroGravitySpinMaxSpeed`（只用于零重力 A/D 滚转）、`chunkSkipEnabled`（默认开启，玩家高速移动时跳过区块，配置界面可切换）、`cacheTtlTicks` 等）；不会重新读取存档数据。修改配置后需要执行。
- **Fabric ModMenu 配置界面**：客户端安装 ModMenu 后，可在模组列表打开本模组的配置界面。设置页采用三页签卡片式布局与主题化控件：“姿态与视角”可切换模型翻滚（全身姿态）、第一人称相机跟随全身姿态、鞘翅自由机动、松手制动余转（不回正）和解除上下视角限制（零重力 / 原版单轴鞘翅俯仰），其中零重力相机跟随与鞘翅自由机动默认关闭；开启零重力相机跟随后显示琥珀色眩晕警示卡：提示正文与配置项名称“第一人称相机跟随全身姿态”在同一行，用 ASCII 连字符 `-` 直接衔接，不添加额外的“·”或换行（英文为“Motion sickness risk; disable if needed - Camera follows body attitude”）；“生物”可切换自主漂移、主动索敌、三维寻路并调整索敌范围（4–64 格）；“操控参数”顶部新增“高速区块跳过”开关（`chunkSkipEnabled`，默认开启），下方可调整零重力推力（0–1）、离地速度（0–1）、滚转阻尼（0.5–1.0）和滚转最大角速度上限（0.5–10°/tick）。开关为整行可点击的胶囊滑动开关（不使用复选框），滑块统一为主题化卡片并实时显示数值，页签切换会保留未保存的修改。界面修改的是客户端本地 `config/gravityphysicslib.json`；保存时写回配置并保持 `configVersion=6`，单人游戏会对集成服务端热重载。多人服务器不会远程修改服务端配置，需在服务端修改后执行 `/gravityphysicslib reload`。底部提供“恢复默认 / 保存 / 取消”：点击“恢复默认”先显示页内二次确认卡，说明将恢复界面管理的全部 14 项（姿态与视角 5 项、生物 4 项、操控参数 5 项），并提示只改未保存草稿、高级字段与自定义预设不受影响。此时“取消”或 Esc 只关闭确认层，草稿保持原样；点击“确认恢复”后才恢复为编译默认值（其中零重力相机跟随与鞘翅自由机动默认关闭，高速区块跳过默认开启），有变化时用页内清单列明实际变化的配置项，全部已是默认则显示“已是默认值 · 全部配置项”。清单页“返回设置”后可检查草稿，只有点击“保存”才写盘生效，“取消”会放弃本次包括重置在内的全部修改。重置不会改动自定义预设或其他 JSON 高级字段。切换开关、拖动滑块时底部会短暂显示结果提示，并以“· 配置项名称”结尾指明具体项，例如“已关闭 · 高速区块跳过”“已设为 0.05 · 零重力推力”；所有项已是默认时显示“已是默认值 · 全部配置项”。预设仍通过 JSON 或命令编辑。模组条目的“网站”与“问题”按钮分别打开项目主页（https://github.com/19136644525lxy/GravityphysicsLib）和问题追踪页（https://github.com/19136644525lxy/GravityphysicsLib/issues），链接来自 fabric.mod.json 的 contact.homepage / contact.issues。

## 生效条件与注意事项

- 所有重力状态、区域和终端速度只有在当前存档已启用现实重力后才会生效；未启用时实体保持原版重力，`query`/`status` 会显示“未启用”。
- **终端速度**：在实体实际移动前（`Entity.move`）把向下位移钳制到当前有效终端速度并写回速度；向上和水平运动不受影响。水中/熔岩、创造飞行、旁观、乘客、鞘翅滑翔、`NoGravity` 实体不钳制。终端速度为 `0` 或全局 `terminalVelocity=0` 且状态未覆盖时禁用。
- **失重（`factor=0`）自动离地**：站在地面的实体（非旁观、非乘客、非睡眠、非创造飞行、无 `NoGravity`）会按 `zeroGravityLift`（默认 0.05 格/tick）获得向上初速离地，之后在零重力与默认无阻力下自由漂移；它不会悬停在原地。可把配置 `zeroGravityLift` 设为 `0` 关闭自动离地。
- **失重自由移动**：活体在零重力下且不在旁观/乘客/睡眠/鞘翅/水/熔岩/创造飞行状态时，若提供移动输入（玩家或 AI 的 `xxa`/`zza`/跳跃/潜行），按视线方向施加三维推力：W/S 沿视线前后、A/D 按 yaw 横移、Space 上升、Shift 下降；玩家最大速度 0.8 格/tick，生物按移动类型限速：地面 0.28、飞行 0.35、水生 0.22 格/tick（推力倍率分别为 1.0、1.2、0.85），推力系数为配置 `zeroGravityThrust`（默认 0.05）。玩家仍由 `travel` 处理输入并保留无输入时的原版漂移；服务端 `Mob` 的零重力移动统一在 `aiStep` 末尾处理，原版 `travel` 被取消，因此重写 `travel`/`travelFlying` 的生物（恶魂、悦灵、Happy Ghast、幻翼、骆驼、鱿鱼）同样受控。无目标、无输入时，`zeroGravityMobWander=true`（默认）、非 `NoAI` 的生物每 80 tick 获得一次由 UUID 与 tick 确定的随机方向小冲量（`NoAI`、`NoGravity`、旁观、乘客、睡眠、鞘翅、水/熔岩中除外）。
- **零重力生物寻路、追踪与主动索敌**：若 `Mob` 已有原版 AI 目标，或配置 `zeroGravityMobAggro=true`（默认）时敌对生物（`Enemy`）在 `zeroGravityMobAggroRange`（默认 24 格，范围 4–64）内主动找到可攻击玩家并设置目标，目标存活、非旁观、同维度且距离不超过 32 格即可追踪。开启 `zeroGravityMobPathfinding=true`（默认）时，以目标中心所在格为终点执行有界 6 邻域三维 A*（全局每 tick 最多 8 次寻路，单次最多 256 节点/48 格距离；同一生物-目标的计划固定复用 10 tick，目标移动不会让它逐 tick 失效，仅目标切换、无计划或到期才重新搜索，实时追踪与避障方向仍每 tick 更新）；否则沿目标中心方向直追。实际前进方向仍会经过 `ClipContext.Block.COLLIDER` 的短距离避障探测；距目标中心不超过 0.75 格时停止推进。移动类型由 `FlyingPathNavigation`/`WaterBoundPathNavigation` 判断。
- **零重力姿态与视觉效果**：服务端为每个零重力活体维护姿态角和角速度。生物使用 `ZeroGravitySpin`（低阻尼 `0.999`、最大角速度 `4.5°/tick`、俯仰在 ±60° 反弹，初始自转、输入和转向产生力矩），并把移动/目标方向的 yaw/pitch（±80°）写入实体朝向。玩家开启 `zeroGravityTumbling`（默认）且处于失重、存活、非旁观/乘客/睡眠/鞘翅/水/熔岩/创造飞行时，由客户端 `ClientPlayerAttitude` 持有全身姿态四元数 `Q`：首次从当前视角 `viewPose` 初始化，之后鼠标转向在 `Entity.turn` 入口被接管为绕身体局部轴的三维修正 `Q ← Q · Ry(-yawΔ) · Rx(-pitchΔ)`（沿用原版 0.15 倍率），没有万向节锁或 ±90° 俯仰硬限位；A/D 横移绕局部 Z 轴产生滚转角加速度（`0.5 × 阻尼`），持续按住可连续 360° 旋转，无输入不会自动空转。`zeroGravitySpinDamping`（默认 `0.85`，0.5–1.0）与 `zeroGravitySpinMaxSpeed`（默认 `3.0°/tick`，0.5–10）限制滚转角速度。松手后 `zeroGravityPlayerSelfStabilize=true`（默认）仅把余转阻尼收紧到上限 `0.72`，更快停下但**不会回正姿态**；设为 `false` 则只按常规阻尼滑行衰减。`Q` 的前向方向立即写回实体 `yRot/xRot`，保证移动、瞄准和射线与视觉一致；相机、第三人称模型及第一人称手臂/物品使用按帧间隔和 48/s 指数响应最短弧平滑的显示姿态，单帧 elapsed 上限 0.1 秒，逻辑转向不等待平滑。客户端通过 `OrientationStreamGate` 发送 C2S `gravityphysicslib:gravity_orientation`（四元数与动画速率，共 7 个 float；服务端校验有限值与范数 > 1e-4、玩家资格和开关）：首次立即上报，之后仅相对上次已发送快照旋转变化超过 `0.05°` 或任一速率分量变化超过 `0.02°/tick` 时发送，亚阈值漂移在本地累积；姿态稳定时每 `20 tick` 重发最后快照保活，重新进入资格或重置后强制上报。零重力与鞘翅飞控使用相同节流规则；服务端保存到 `playerPoses` 并通过 S2C 快照的 `Entry.Orientation` 转发，同源同姿态的保活重发直接忽略且不触发广播，只有真实变化或来源切换才更新并标记同步；其他玩家的姿态按最短弧 nlerp 平滑到最新快照，不用鼠标速率外推身体朝向，角速度只用于四肢动画。第三人称渲染优先取本地显示姿态，其他玩家取同步姿态，以 `Ry(bodyRot - 180°) · Q` 乘到原版身体旋转之后；`PlayerModel` 只叠加克制的漂浮和滞后：速率按 3°/tick 归一化并限幅，双臂/双腿小幅呼吸相位漂移、滚转/偏航/俯仰惯性，头部轻微反相稳定；鞘翅滑翔时跳过这套四肢动画，保持原版翼姿。第一人称相机在 `Camera.extractRenderState` 末尾且 `CameraRenderState.isFirstPerson=true` 时，先于 `zeroGravityCameraRoll=true` 时取零重力全身显示姿态，否则尝试取已开启的鞘翅飞控显示姿态；两者皆无则不改相机。命中时以同一 `Q` 作为 `orientation`，以 `lookAngles(Q)` 更新 `xRot/yRot`，并用其共轭重建 `viewRotationMatrix`；F5 背后的第三人称与 F5 两次的正面第三人称保留原版相机朝向和镜像位置，角色模型仍按对应姿态渲染。`zeroGravityCameraRoll=false` 时零重力第一人称不覆盖原版结果、不随身体滚转；鞘翅显示姿态不受该零重力开关控制。相机使用本模组三维姿态时，`FirstPersonHandsAndItemsRendererMixin` 在 `submitHandsWithItems` 开头把 `FirstPersonHandsAndItemsRenderState.viewXRot/viewYRot` 设为原版手部摆动分量 `xBob/yBob`，去掉重复的视角俯仰/偏航旋转；反向挥臂、手持物品使用及烟花姿态仍由原版渲染。`zeroGravityUnlimitedLook`（默认开启）控制单轴路径的 `Entity.setXRot` / 未被四元数处理器接管的 `turn` / `absSnapRotationTo`：零重力全身姿态未接管时按原资格放行，所有重力倍率下鞘翅滑翔在未被自由机动处理器接管时也放行连续俯仰并保持原版滑翔姿态。关闭 `zeroGravityTumbling` 会清除本地零重力姿态并停用零重力滚转、C2S 发送与零重力相机跟随，但不影响独立鞘翅机动。不含对应姿态同步的旧客户端仍由服务端以 `viewPose(yRot,xRot)` 回退；姿态只是视觉表现，不旋转碰撞箱。
- **鞘翅自由机动**：`elytraRollEnabled` 默认 `false`，开启后对任意有效重力的存活滑翔玩家生效（旁观、乘客、自动旋转攻击除外），与 `zeroGravityTumbling` 和 `zeroGravityCameraRoll` 独立。客户端 `ClientElytraRoll` 持有飞控四元数：`ElytraFlightOrientation.steer(Q,横向,纵向)` 以 `Q · Rz(-横向Δ×1.5) · Rx(-纵向Δ×1.25)` 直接改变滚转/俯仰，鼠标向右使右翼下压、鼠标向下使机头俯冲，没有原版 ±90° 俯仰限制；忽略非有限输入并始终归一化。飞控只由鼠标驱动：没有 A/D 偏航或按键滚筒，不读取零重力松手制动/滚转阻尼/角速度上限，`wy` 始终为 0；每 tick 的 `settleAnimation` 只衰减用于四肢惯性的动画速率，不积分或旋转姿态，所以松手不会引入按键余转，也不会自动回正鼠标已滚出的姿态。姿态逻辑即时更新实体 yaw/pitch，显示姿态按 48/s 指数平滑；`PlayerModel` 在 `state.isFallFlying` 时直接返回以保留原版滑翔肢体、鞘翅翼与手臂动画；模型渲染时 `ElytraFlightOrientation.toProneModelPose` 把飞控四元数转换为俯卧模型坐标系并保留已经滚转的机头与翼面方向，再围绕半高应用整身姿态；`AvatarRendererMixin` 在飞控已接管全身姿态时跳过原版滑翔追加的俯卧/倾斜旋转，避免重复旋转。第一人称相机仍取未转换的飞控显示姿态，手臂/手持烟花只移除额外视角偏移。服务端 `applyClientOrientation` 在 `GravityConfig.elytraRollEnabled` 且 `isPlayerElytraRollEligible` 时接受同一 C2S `gravityphysicslib:gravity_orientation`，以 `elytraSynced` 标记；`updatePlayerPosture` 保留其客户端姿态，退出滑翔/换维度/停服/重载时清理。`buildClientSnapshot` 即使世界未激活也可为已跟踪玩家生成仅含 `Entry.Orientation` 的同步条目供远端渲染，但没有重力状态覆盖；远端玩家不需为自己开启该开关即可看见同步的滚转与俯仰。原版鞘翅运动、烟花加速、碰撞箱与碰撞规则不变。
- **边界**：三维寻路是有限预算的 6 邻域 A*，不是无限范围的原版寻路 AI；翻滚与姿态不改变碰撞箱/实体碰撞物理，玩家模型、第一人称相机与手持物、四肢漂浮/惯性及鞘翅飞控均为视觉/操控映射表现，不改变鞘翅飞行速度、下落、烟花或碰撞规则；鞘翅自由机动仅对存活滑翔者生效，默认关闭，关闭后恢复原版滑翔与既有单轴俯仰解锁；主动索敌目前仅对 `Enemy` 生效。Fabric 开发客户端已对零重力滚转/相机跟随/手部及创造世界中的鞘翅滚转做基础实机检查；NeoForge 运行时、真实多人远端平滑、各类自定义皮肤/手持物/分辨率下的观感、不同鼠标灵敏度与长时间手感仍需完整验收。
- 实体级 `state` 的选项、默认层、持续时间、重力区域与随机重力小游戏状态会随存档写入 `data/gravityphysicslib/world.dat`；实体状态是否持久化受配置 `persistentEntityStates` 控制。区域按维度保存，旧存档缺少区域字段时按空处理；小游戏状态在重启后继续运行。
- 当前维度存在区域时，该维度的有效重力状态最多缓存 1 tick，跨区域边界最迟在 1 tick 内切换；区域新增/移除/清空仍会立即清空缓存并刷新实体。没有区域时使用 `cacheTtlTicks`（默认 20 tick）。
- 修改实体状态会触发 API 的 `GravityChangeEvent`；被事件取消时命令仍会报告应用数量，但实际状态不变。
- 命令只对当前已加载的实体生效。要让之后生成的实体也生效，请使用 `default` 层或覆盖生成位置的 `zone`。
