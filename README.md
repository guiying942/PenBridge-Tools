# Y900 13 (TB522FU) 手写笔适配套件 · Y900 PenBridge v3.8

面向 **联想拯救者 Y900 13（TB522FU）** 移植 **Xiaomi Pad 8 Pro HyperOS 4.0.6.0（Android 17）** 的手写笔适配方案，配套 **Lenovo Tab Pen Pro 2**。由合并版 KernelSU / SukiSU Nova 模块、配套 App 与修复版联想便签组成。

- 作者：7-Shadow
- 最终版本：模块 `v3.8`（versionCode 16）· 配套 App `2.0`（versionCode 211）· 便签 `2.0`
- 设备：Lenovo Y900 13 / TB522FU
- 系统：HyperOS 4.0.6.0（Android 17，移植 ROM）
- Root：SukiSU Nova / KernelSU（需支持模块与 systemless 脚本）
- 手写笔：Lenovo Tab Pen Pro 2（已在系统蓝牙中配对）

---

## 仓库结构

| 目录 / 文件 | 内容 |
|---|---|
| `app/` | 配套 App 源码（Java），对应 Release 中的 `LenovoPenBridge_Pro2_2.0.apk` |
| `module/` | SukiSU / KernelSU 模块脚本与配置（最终版），对应 Release 中的 `Y900_PenBridge_v3.8_Merged_SukiSU_Nova.zip`；`prebuilt/` 为预编译 dex 辅助程序 |
| `root_helpers/` | 模块 dex 辅助程序的 Java 源码（`InputDeviceCtl`、`PenCorner`） |
| `RELEASE_v3.8.md` | v3.8 Release 发布说明与 SHA-256 校验值 |
| `LICENSE.txt` | MIT 许可证 |

> 编译产物（APK / 模块 zip）不纳入版本库，统一在 [Releases](../../releases) 页面下载。

---

## 包含文件

| 文件 | 说明 |
|---|---|
| `Y900_PenBridge_v3.8_Merged_SukiSU_Nova.zip` | 合并版 root 模块：手势、触感、分应用笔尖震动、磁吸电量弹窗、自动恢复、120Hz 修复等 |
| `LenovoPenBridge_Pro2_2.0.apk` | 配套 App（包名 `com.x1y9.probe`）：HyperOS 风格设置界面、后台服务、BLE 触感/GATT 与电量读取 |
| `ZuiNotes_2.0_xiaoai.apk` | 修复版联想便签：修复在 Android 17 上的启动闪退、版本号显示 2.0、启用 AI 卡片并接入小爱同学 |

---

## 功能总览

### 1. 手写笔基础与系统修复
- 按配对名称识别 `Lenovo Tab Pen Pro 2`，修复蓝牙 HOGP 链路，开机启用 `/proc/haptics` 震动开关。
- 修复 `/dev/uhid`、`/dev/uinput` 权限，禁用 MIPP 通道，保留联想硬件掌托防误触并随焦点切换。
- 锁定 `persist.vendor.dfps.level` 为 120Hz，修复移植 ROM 刷新率回退。
- **HID 门控 GATT**：仅当系统 HID 已连接后 App 才附加 BLE GATT 读取触感/电量，HID 断开立即释放，避免抢占笔的单一 BLE 链路导致回连失败。

### 2. 手势与按键
| 操作 | 功能 |
|---|---|
| 触控区轻击 2 次 | 打开 App 内所选应用（全系统任意界面生效）；也可切换为“画笔 / 橡皮擦” |
| 侧身键上滑 / 下滑 | 复制（Ctrl+C）/ 粘贴（Ctrl+V） |
| 捏笔身 | 唤起小爱同学（力度可调，默认 4） |
| 双击顶部按键 | 以悬浮小窗打开自定义应用（默认录音机） |
| 右下角斜划 | 新建联想便签手写 |

以上开关均可在配套 App 中独立关闭或自定义目标应用。

### 3. 全系统笔触震动与分应用笔尖纹理
- 落笔时按当前应用与工具通过 BLE 向笔身发送不同震动波形，抬笔停止；App 内可分别调节书写触感（0–5）与倒置橡皮触感（0–5）强度。
- 笔身倒置橡皮在任何应用中统一使用橡皮擦波形。
- **联想便签**：读取当前画笔（中性笔 / 铅笔 / 荧光笔 / 钢笔），映射为 `32 / 33 / 34 / 36` 四种波形。
- **联想文档**：按钢笔、马克笔、下划线、高亮等工具切换波形。
- **GoodNotes（com.goodnotesapp 7.2.4）**：识别钢笔 / 圆珠笔 / 画笔 / 荧光笔 / 铅笔 / 橡皮擦六种笔尖，分别对应与联想笔记一致的笔身震动纹理。仅在 GoodNotes 处于前台时读取工具选择，退出即释放 UiAutomation，不影响其它无障碍服务。
- 其它应用使用标准书写触感波形。

### 4. 磁吸电量弹窗
- 手写笔**放回磁吸充电处**时，在桌面“钱包”与“未成年人模式”图标上方弹出 HyperOS 风格胶囊卡片。
- 数据来自手写笔 BLE Battery Service（`0x180F` / `0x2A19`）真实电量，后台每 15 秒轮询并缓存；未读到时显示 `--%`。
- 图标为拟物金属手写笔，带浅蓝渐变底、柔和内嵌阴影；显示电量百分比与电池/充电图标，约 3 秒后自动收起。
- 触发源为无线充电驱动 `/sys/class/power_supply/cps_wls_tx/online`（仅笔真正吸附充电时为 1），因此只在放回时弹出，拿起时不误触发。
- 开机由模块自动授予悬浮窗、蓝牙连接与通知权限。

### 5. 磁吸久置拿起自动恢复
- 问题：笔在磁吸上静置数秒以上后，HID 仍显示“已连接”，但笔不再上报输入，需重新贴回磁吸才能恢复。
- 方案：模块检测到**静置 ≥10 秒后拿起**且 HOGP 仍连接时，通过内置 root 辅助程序 `penhid.dex` 调用系统 HID Host 服务，**只断开并重连手写笔自己的 HID 连接**（约 0.4 秒完成，拿起后约 0.5 秒即可书写）。不重启蓝牙进程，耳机、键盘等其它蓝牙设备不会断连。
- App「连接与状态」中提供 **“磁吸拿起自动恢复”** 开关（默认开启）。
- 静置超过 1 小时进入待机，不重复动作，下次拿起只恢复一次；另带 30 秒冷却与单实例锁保护。

---

## 安装步骤

1. 确认设备已 root 并安装 SukiSU Nova / KernelSU 管理器。
2. 安装配套 App `LenovoPenBridge_Pro2_2.0.apk`；如需修复版便签，同时安装 `ZuiNotes_2.0_xiaoai.apk`（与系统便签共存，可按需选择打开）。
3. 在 SukiSU / KernelSU 管理器中安装模块 `Y900_PenBridge_v3.8_Merged_SukiSU_Nova.zip`，然后**重启设备**。
4. 重启后模块自动授予 App 所需权限并启动服务；在系统蓝牙设置中确认 `Lenovo Tab Pen Pro 2` 已配对。
5. 打开「联想手写笔适配」App，按需配置手势、目标应用、触感强度与自动恢复开关。

> 模块不修改 bootloader 或固件分区，可在管理器中随时禁用或卸载；卸载便签修复版不会删除便签数据。

---

## 配套 App 设置项

- **手势**：触控区轻击 2 次（开关 + 目标应用 / 切换画笔橡皮）、侧身键上下滑复制粘贴、捏笔身唤起小爱
- **顶部按键**：双击顶部按键小窗打开自定义应用
- **触感**：捏笔力度、书写触感强度、倒置橡皮触感强度
- **连接与状态**：连接状态、磁吸拿起自动恢复开关、重新连接手写笔、打开蓝牙设备

---

## 常见问题

- **弹窗什么时候出现？** 只在笔放回磁吸且吸附充电状态建立后出现，拿起时不弹；电量来自笔本身 BLE 上报。
- **拿起笔要等一下才能写？** 仅久置磁吸后首次拿起时触发约 0.5 秒的 HID 快速重连；可在 App 内关闭“磁吸拿起自动恢复”。
- **会影响耳机/键盘吗？** 不会。恢复流程只操作手写笔本身的 HID 连接，不重启蓝牙进程。
- **GoodNotes 的震动和联想笔记一样吗？** 使用同一套笔身震动波形；GoodNotes 自带的平板扬声器书写音效保持系统原样。
- **需要额外安装 Xposed 吗？** 不需要。

---

## 校验值（SHA-256）

```
LenovoPenBridge_Pro2_2.0.apk            d261157fc1624fbed4f3c7113fe8c1304f50ef0667226bd519ab336d0444ff85
Y900_PenBridge_v3.8_Merged_SukiSU_Nova.zip  640eccc8cacdf8113468eaaeec5b98cf5a1e29b9dfabbbfcfff2adcd06951e8e
ZuiNotes_2.0_xiaoai.apk                 0f921a232077773525cbb02f2a5623072354723b4fa11818fb9c15a38a0a17e2
```
