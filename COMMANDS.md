# GravityPhysicsLib 命令参考

所有命令都挂在 `/gravityphysicslib` 下，权限要求为 `Permissions.COMMANDS_GAMEMASTER`（26.4 权限系统中的 OP 2 / Gamemaster 级）。命令中的实体选择器使用原版语法（例如 `@e`、`@e[type=item]`、`@s`），`targets` 可以是多个实体，`target` 只能选择一个实体。

> 现实重力开关是**单存档生效且不可逆**的：第一次执行 `enable confirm` 后，该存档会永久处于现实重力模式，不能关闭。

## 命令总览

| 命令 | 作用 |
|---|---|
| `/gravityphysicslib enable` | 只提示“启用后不可关闭”，不会启用 |
| `/gravityphysicslib enable confirm` | 启用当前存档的现实重力（不可逆） |
| `/gravityphysicslib activate` | `enable` 的兼容别名 |
| `/gravityphysicslib activate confirm` | 同 `enable confirm`（兼容别名） |
| `/gravityphysicslib status` | 查看存档是否启用、默认层、物理模式和高速跳过开关 |
| `/gravityphysicslib query` | 查看存档默认层与配置回退系数 |
| `/gravityphysicslib query <target>` | 查看单个实体当前的有效重力状态 |
| `/gravityphysicslib reload` | 重新读取 `config/gravityphysicslib.json` 并刷新实体属性与客户端同步 |
| `/gravityphysicslib default global ...` | 设置/清除全存档默认重力 |
| `/gravityphysicslib default dimension ...` | 设置/清除当前维度默认重力 |
| `/gravityphysicslib state <targets> ...` | 设置/清除当前选中实体的实体级重力 |
| `/gravityphysicslib default global\|dimension preset <name> [options <opts>]` | 用预设设置默认层 |
| `/gravityphysicslib default global\|dimension custom <factor> [options <opts>]` | 用自定义倍率设置默认层 |
| `/gravityphysicslib default global\|dimension clear` | 清除默认层 |
| `/gravityphysicslib state <targets> preset <name> [options <opts>] [priority]` | 用预设设置实体级状态 |
| `/gravityphysicslib state <targets> custom <factor> [options <opts>] [priority]` | 用自定义倍率设置实体级状态 |
| `/gravityphysicslib state <targets> clear [priority]` | 清除实体级状态（不带 `priority` 时清除该实体全部状态） |

所有 `preset <name>` 的 `name` 都支持 Tab 补全，候选来自内置预设以及 `config/gravityphysicslib.json` 中定义的 `presets`，执行 `/gravityphysicslib reload` 后补全列表会同步更新。

## 参数说明

| 参数 | 说明 |
|---|---|
| `targets` | 一个或多个实体选择器，如 `@e`、`@a`、`@e[type=item]`、`@s`、玩家名 |
| `target` | 单个实体选择器 |
| `<name>` | 预设 id：内置 `vanilla`、`earth`、`moon`、`mars`、`jupiter`、`zero_g`，以及配置中定义的自定义预设；不区分大小写 |
| `<factor>` | 相对地球重力的倍率，范围 `0`–`40`；`1.0` = 地球重力，`0` = 失重 |
| `priority` | 实体级状态优先级，整数，默认 `0`；数字越大越优先。默认层不接受优先级，始终处在最低层 |
| `<opts>` | 逗号分隔的物理选项串，见下一节；整体作为一个参数输入，不能含空格 |
| `options inherit` | 等价于不给 `options` 参数；单独写 `options inherit` 表示全部继承全局配置 |

## 实体级状态与默认层

- `state <targets> ...` 是**实体级**状态，只作用于命令选中的实体。它不会自动继承给以后新生成的实体（包括之后掉落的物品）。
- 如果希望以后生成的实体、新掉落的物品也使用同一重力，请使用 `default global`（整个存档）或 `default dimension`（当前维度）：
  - `/gravityphysicslib default global preset zero_g`
  - `/gravityphysicslib default dimension preset moon`
- 有效重力的优先级从高到低：实体级状态与 `GravityProvider`（按传入优先级比较）> 维度默认 > 全局默认 > 配置 `defaultFactor`。默认层的固定优先级极低，通常的 `priority=0` 或更高值都会覆盖默认层。
- `state ... clear` 不带 `priority` 时清除该实体的全部实体级状态；带 `priority` 时只清除该优先级的一条状态。
- 使用 `preset <name>` 且**不写** `options` 时，沿用预设自身的物理选项（配置中定义的预设可以带选项；内置预设默认全部继承）。写了 `options` 则用命令行选项替换该状态的选项，未提到的字段继承全局配置。
- `state` 的 `priority` 如果和 `options` 同时使用，必须写成 `options <opts> <priority>`；直接写数字的简写只有 `preset <name> <priority>` 或 `custom <factor> <priority>`（不带 `options` 时）。

## 物理选项 `<opts>`

`<opts>` 为逗号分隔的 `键=值`，大小写不敏感：

| 键 | 允许值 | 含义 |
|---|---|---|
| `drag` | `off`、`vanilla`、`inherit` | 空气阻力：关闭（默认）/ 原版阻力 / 继承全局配置 |
| `jump` | `realistic`、`constant_height`、`inherit` | 跳跃：真实跳速（高度随重力变化）/ 保持原版跳高 / 继承 |
| `fall` | `calibrated`、`vanilla`、`inherit` | 摔落伤害：按重力等效落差校准 / 原版公式 / 继承 |

- 未出现的键继承全局 `config/gravityphysicslib.json` 中对应的 `dragMode`、`jumpMode`、`fallDamageMode`。
- 整体写 `options inherit` 会把三项都设为继承。
- 非法字符串、空项、未知键、`inherit` 与其他项混用都会让命令失败并输出原因，不会部分应用。

示例：

```mcfunction
/gravityphysicslib state @e preset zero_g
/gravityphysicslib state @e[type=item] preset zero_g
/gravityphysicslib state @e preset moon options drag=vanilla,jump=constant_height 10
/gravityphysicslib state @a custom 0.5 5
/gravityphysicslib state @e clear 10
/gravityphysicslib state @e clear
/gravityphysicslib default global preset earth
/gravityphysicslib default dimension preset moon options jump=constant_height
/gravityphysicslib default global clear
```

## 查询与重载

- `/gravityphysicslib status`：显示是否已激活实际重力、全局默认、当前维度默认、空气阻力、跳跃、摔落伤害、高速区块跳过开关。激活状态为“未启用”时返回码为 0。
- `/gravityphysicslib query`：显示激活状态、全局/当前维度默认和配置回退倍率。
- `/gravityphysicslib query @s`：显示目标实体的有效状态 id、倍率、实际加速度（格/tick²）、优先级以及存档是否已启用。
- `/gravityphysicslib reload`：重新读取配置文件（包括 `presets`、`zeroGravityLift`、`cacheTtlTicks` 等）；不会重新读取存档数据。修改配置后需要执行。

## 生效条件与注意事项

- 所有重力状态只有在当前存档已启用现实重力后才会生效；未启用时实体保持原版重力，`query`/`status` 会显示“未启用”。
- 失重（`factor=0`）下，站在地面的实体（非旁观、非乘客、非睡眠、非创造飞行、无 `NoGravity`）会按 `zeroGravityLift`（默认 0.05 格/tick）获得向上初速离地，之后在零重力与默认无阻力下自由漂移；它不会悬停在原地。可把配置 `zeroGravityLift` 设为 `0` 关闭自动离地。
- 实体级 `state` 的选项、默认层和持续时间会随存档写入 `data/gravityphysicslib/world.dat`；实体状态是否持久化受配置 `persistentEntityStates` 控制。
- 修改实体状态会触发 API 的 `GravityChangeEvent`；被事件取消时命令仍会报告应用数量，但实际状态不变。
- 命令只对当前已加载的实体生效。要让之后生成的实体也生效，请使用 `default` 层。
