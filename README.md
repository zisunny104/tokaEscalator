# tokaEscalator

手扶梯插件：自行建造樓梯與平段，指定兩端後，站上去即往終點移動。

[English](#english)

## 建造

- 一條直線，不轉彎，上方留兩格淨空。
- 斜段用正放樓梯，朝上坡方向，每往前一格升一階。
- 首尾或中間可以有平段，用完整方塊、半磚或倒放樓梯（朝向不限；可只有一格；下端的半磚和第一階樓梯放在同一高度），上面可鋪地毯；整條全平就是步道，長邊為前進方向。
- 寬 1 到 5 格，整條同方向。並排的上行與下行分開建立。
- 扶手、裝飾與兩端平台不限，插件只看腳下的方塊。點到的平段也算在手扶梯內。

## 建立

1. `/escalator create [名稱]`（不給名稱時自動產生，之後用 `list` 查看）
2. 右鍵起點第一格。
3. 右鍵終點最後一格；寬手扶梯點斜對角。中間的樓梯與平段會自動辨認。

點的順序就是方向：先下後上是上行，先上後下是下行。

## 搭乘

- 只在兩端點選的範圍內移動，範圍外不移動。
- 蹲下可停住。
- 玩家、生物與掉落物都會運送；飛行中與旁觀者除外。
- 方塊有缺就暫停，補好後自動恢復。

## 提示文字

踏上手扶梯時，對該玩家顯示一次廣播提示（「請緊握扶手，站穩踏階」）。離開所有手扶梯超過 1 秒再踏上才算新的一次，同一人另有間隔（預設 30 秒）。上行、下行、平面的文字、顯示位置（提示、浮動提示、副標題、聊天）、間隔與開關都在 `config.yml` 的 `announce`。

## 方向燈

在入口端與出口端各放指示方塊，反向時自動對調：入口顯示綠色羊毛、出口顯示紅色羊毛（`config.yml` 的 `light` 可換方塊）。

1. `/escalator light <名稱> add <bottom|top>`：`bottom` 是下端、`top` 是上端。
2. 右鍵要當方向燈的方塊（不可是手扶梯的踏階），它立刻換成指示色。一次一個，每條最多 8 個。
3. `/escalator light <名稱> remove` 後右鍵該方塊移除；`clear` 全部移除。方塊本身保留。

## 指令

權限 `tokaescalator.admin`（預設 op），別名 `/esc`。搭乘不需權限。

| 指令 | 說明 |
| --- | --- |
| `/escalator create [名稱]`、`cancel` | 建立、放棄 |
| `/escalator reverse <名稱>` | 反向 |
| `/escalator speed <名稱> <0.5–6\|default>` | 每秒格數 |
| `/escalator delete [名稱]` | 刪除，不動方塊；不給名稱時刪腳下那條；`remove` 亦可 |
| `/escalator light <名稱> add <bottom\|top>`、`remove`、`clear` | 方向燈 |
| `/escalator list` | 列出與狀態 |
| `/escalator status` | 手扶梯數、各狀態數、方向燈數與不符的方塊座標 |
| `/escalator reload` | 重新讀取設定、語言與手扶梯 |
| `/escalator help [頁]` | 指令說明，每頁六項 |

## 設定

`config.yml`：語言、預設速度（每秒 3 格）、提示文字與方向燈方塊。新增、修改、刪除與方向燈都立即生效；改 `config.yml` 後用 `/escalator reload`。手扶梯存在 `escalators.yml`，手動修改這個檔案會在數秒內自動讀取。

## 限制

- 尚無轉彎與紅石開關。
- 只在已載入且世界有玩家時運作。

補齊只列 `delete`，`remove` 仍可手動輸入；燈光的 `remove` 與 `clear` 用途不同。

## 依賴

### 必要

| 項目 | 用途 |
| --- | --- |
| Nukkit | 伺服器核心 |

### 選用

無。

jar 內已包含，不需另外安裝：tokaI18n（GPL-3.0）、SnakeYAML（Apache-2.0）。

Java 版本見 `pom.xml`。建置：`build.ps1`。

## 授權

以 [GNU General Public License v3.0](LICENSE) 授權。

Copyright © zisunny104 與貢獻者。

---

# English

Escalators and moving walkways on player-built blocks for Nukkit: build stairs and flat parts, mark both ends, and anyone standing on it is carried towards the end.

Set `language: en-US` in `config.yml` for English in-game text.

## Build

- One straight line with two blocks of headroom, 1 to 5 blocks wide.
- Slopes use upright stairs facing uphill; flat parts use full blocks, slabs or upside-down stairs.

Run `/escalator create [name]`, right-click the first block, then the last one (the diagonal corner for wide escalators). The click order sets the direction. Sneak to stop while riding.

## Commands

Permission `tokaescalator.admin` (OP by default), alias `/esc`. Riding needs no permission.

| Command | Purpose |
|---|---|
| `create [name]`, `cancel` | Create or abort |
| `reverse <name>`, `speed <name> <0.5–6\|default>` | Direction and speed |
| `delete [name]` | Delete; blocks stay |
| `light <name> add <bottom\|top>`, `remove`, `clear` | Direction lights |
| `list`, `status`, `reload`, `help [page]` | Inspect, reload, help |

## Dependencies

**Required**

| Item | Used for |
|---|---|
| Nukkit | Server core |

**Optional**

None.

Bundled libraries are listed in the Chinese section above. Java version: see `pom.xml`. Build: `build.ps1`.

## License

[GNU General Public License v3.0](LICENSE). Copyright © zisunny104 and contributors.


## 指令入口

`/escalator` 顯示插件簡介與可用入口，`/escalator help` 查看完整指令說明。
所有指令都需要 `tokaescalator.admin`；`create` 與 `light` 的 `add`、`remove` 要在遊戲內點選方塊，其餘可在後台使用。
