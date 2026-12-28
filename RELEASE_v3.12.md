# Release v3.12 — 息屏待机优化 · Y900 PenBridge

面向 **联想拯救者 Y900 13（TB522FU）** 移植 **HyperOS 4.0.6.0（Android 17）** + **Lenovo Tab Pen Pro 2** 的手写笔适配套件。

本 Release 打包自 v3.8 之后连续四轮迭代（**v3.9 → v3.12**）的成品：模块 `v3.12`（versionCode 20）+ 配套 App `global_haptic`（versionCode 212）。

## 本次亮点（v3.12）

**息屏 / 合盖待机优化**——把驻留后台的多个守护进程从「无论亮灭都全速轮询」改成「按屏幕状态分级降频」，息屏时几乎不再唤醒 CPU，合盖放置不掉电。

- 新增 `screen_state.sh`：直接读背光节点（`panel0-backlight` / `lcd-backlight` 等）判断亮灭，**不 fork、不调 dumpsys**，多个脚本共用；读不到时保守回退为「亮屏」，功能不会因探测失败而失效。
- **GoodNotes 笔尖监控**：息屏立即停掉 UiAutomation reader 与每秒一次的 `dumpsys window`，循环降到 5 秒一轮；亮屏自动重启监控。
- **掌托防误触**：息屏时恢复默认触摸模式并跳过 `dumpsys`，5 秒一轮。
- **笔吸附监听**（恢复 HID 的入口）：亮屏 0.1 秒轮询保持不变以保拿起响应速度，息屏/合盖降到 1 秒。
- **守护进程降频**：刷新率守护、按键守护亮屏 3 秒、息屏 15 秒。
- **息屏放笔不弹电量卡片**：屏幕熄灭时回磁吸不再触发弹窗，避免夜间亮屏打扰；亮屏后恢复原速与原行为。

## 从 v3.8 到 v3.12 的完整变更

| 版本 | 改动 | 效果 |
|---|---|---|
| v3.9 | 移除数字器休眠时的 30 秒周期性 HID 重连空转；只在真实状态跃迁（磁吸拿起 `cps_wls_tx/online` 1→0、离桌拿起 `fw_pen_state` asleep→awake）时恢复；与 App 协同「先释放 GATT → 再重连 HID → 再重建 GATT」 | 消除提笔书写窗口内 1.5–1.9 秒震动通道中断，笔迹与震动同步 |
| v3.10 | 去掉恢复后 1.2 秒延迟停震动；前台应用缓存与纹理解析内联进 `service.sh`（零 fork、零 dumpsys）；App 新增「全局手写笔震动纹理」 | 落笔到发出震动命令 54ms → 28ms；第一笔震动不被截断；可用 GoodNotes 六种笔尖波形全局覆盖 |
| v3.11 | 重排纹理解析优先级：翻头橡皮固定橡皮纹理 → 联想笔记/联想文档/GoodNotes 始终优先走各自分笔映射 → 其余应用才用全局纹理 | 修复「选了全局钢笔后所有 App 都变成同一种震动」；GoodNotes 六种笔尖恢复区分 |
| v3.12 | 全部守护脚本接入亮灭探测，息屏降频；息屏放笔不弹电量卡片 | 息屏待机基本无轮询开销，合盖放置更省电 |

## 配套 App（global_haptic，versionCode 212）

- 新增「触感 → 全局手写笔震动纹理」单选：跟随应用（默认）/ 钢笔 / 圆珠笔 / 画笔 / 荧光笔 / 铅笔 / 橡皮擦，写入 `pen.xml` 的 `global_haptic_texture`，模块下一笔生效。
- 波形直接沿用 GoodNotes 映射：钢笔 `36 5 1`、圆珠笔 `32 5 1`、画笔 `33 5 1`、荧光笔 `34 5 1`、铅笔 `33 3 1`、橡皮擦 `35 3 0`；倒置橡皮不受全局覆盖。
- 其余功能（手势、磁吸弹窗、磁吸拿起自动恢复、BLE 触感/电量）与 2.0 一致。

## 升级须知

1. **本 APK 使用新签名**：直接覆盖安装会失败，需先卸载旧版 `com.x1y9.probe` 再安装本版（`pen.xml` 配置在 `/data/data/com.x1y9.probe` 中会一并清除，重装后在 App 内重新设置即可）。
2. 若同时使用 **LSPosed 插件 StylusHook**：它只负责在「设置 → 手写笔设置」注入「手写笔增强」入口，**不是手写笔功能的必需条件**（App 自带桌面图标可直接打开）。换签名后入口可能失效，**重启一次设备**让 Zygisk 重新注入并更新 `apk_path` 即可恢复。
3. 模块刷入后同样建议重启一次，确保 `screen_state.sh` 等新脚本被 systemless 挂载生效。

## 安装

1. 安装 `LenovoPenBridge_global_haptic_v2.2.apk`（旧版先卸载）。
2. 在 SukiSU Nova / KernelSU 管理器中刷入 `y900_pen_bridge_v3.12_SukiSU_Nova.zip`。
3. **重启**后生效；打开 App 按需配置手势、触感强度、全局震动纹理与自动恢复开关。

详细功能说明见仓库 [README](README.md) 与模块内 `README.txt`。

## 文件与校验值（SHA-256）

| 文件 | 大小 | SHA-256 |
|---|---|---|
| `y900_pen_bridge_v3.12_SukiSU_Nova.zip` | 31,645 B | `E3DEDE89954D4EAE73E1AEAC8F7CA8E873655899D38A71E686C0A616C2287A3B` |
| `LenovoPenBridge_global_haptic_v2.2.apk` | 49,783 B | `79E7E7F48640441D5864D61556AB44B5C2A9B6CCEB873B5CC53887FC7C7F2708` |

> APK 文件名标 `v2.2`，包内实际 `versionName=2.1`、`versionCode=212`（在 2.0 基座上增量修改并重签名）。

## 支持设备

- 联想拯救者 Y900 13（TB522FU）
- Xiaomi Pad 8 Pro HyperOS 4.0.6.0（Android 17）移植 ROM
- SukiSU Nova / KernelSU root
- Lenovo Tab Pen Pro 2（已配对）

作者：7-Shadow
