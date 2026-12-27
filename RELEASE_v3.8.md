# Release v3.8 — Y900 PenBridge 最终版

面向 **联想拯救者 Y900 13（TB522FU）** 移植 **HyperOS 4.0.6.0（Android 17）** + **Lenovo Tab Pen Pro 2** 的完整手写笔适配套件。

本 Release 为最终整合版本，包含合并版 root 模块 `v3.8`、配套 App `2.0`（versionCode 211）与修复版联想便签 `2.0`。

## 本次最终版亮点

- **磁吸久置拿起自动恢复**：笔在磁吸上静置 ≥10 秒后拿起失灵的问题自动修复。仅断开并重连手写笔自身的 HID 连接，约 0.5 秒即可书写，**不重启蓝牙进程，耳机/键盘等其它蓝牙设备不断连**；App 内提供开关，静置超 1 小时进入待机，下次拿起只恢复一次。
- **磁吸电量弹窗**：笔放回磁吸充电处时，桌面“钱包 / 未成年人模式”上方弹出 HyperOS 风格拟物手写笔电量卡片；电量来自笔 BLE `0x2A19` 实时读数，约 3 秒自动收起，拿起时不误触发。
- **GoodNotes 分笔尖震动**：钢笔 / 圆珠笔 / 画笔 / 荧光笔 / 铅笔 / 橡皮擦分别触发与联想笔记一致的笔身震动纹理；仅 GoodNotes 前台时识别，退出即释放。
- **全系统手势与触感**：触控区双击打开自定义应用、顶部键双击小窗、捏笔唤起小爱、侧身键上下滑复制粘贴、右下角斜划新建便签；联想笔记 / 联想文档 / GoodNotes 分应用震动纹理，强度可调。
- **稳定性修复**：HID 门控 GATT 避免抢占笔的 BLE 链路；120Hz 刷新率锁定；`/proc/haptics`、`/dev/uhid`、`/dev/uinput` 权限与 HOGP 修复；开机自动授予配套 App 悬浮窗/蓝牙/通知权限。
- **修复版联想便签**：解决 Android 17 上启动闪退，版本号显示 2.0，启用 AI 卡片并支持一键唤起小爱同学。

## 支持设备

- 联想拯救者 Y900 13（TB522FU）
- Xiaomi Pad 8 Pro HyperOS 4.0.6.0（Android 17）移植 ROM
- SukiSU Nova / KernelSU root
- Lenovo Tab Pen Pro 2（已配对）

## 安装

1. 安装 `LenovoPenBridge_Pro2_2.0.apk`（及可选的 `ZuiNotes_2.0_xiaoai.apk`）。
2. 在 SukiSU / KernelSU 管理器中刷入 `Y900_PenBridge_v3.8_Merged_SukiSU_Nova.zip`。
3. **重启**后自动生效，打开配套 App 按需配置手势、触感强度与自动恢复开关。

详细功能与设置说明见仓库 [README](README.md)。

## 文件与校验值（SHA-256）

| 文件 | 大小 | SHA-256 |
|---|---|---|
| `Y900_PenBridge_v3.8_Merged_SukiSU_Nova.zip` | 27,154 B | `640eccc8cacdf8113468eaaeec5b98cf5a1e29b9dfabbbfcfff2adcd06951e8e` |
| `LenovoPenBridge_Pro2_2.0.apk` | 45,617 B | `d261157fc1624fbed4f3c7113fe8c1304f50ef0667226bd519ab336d0444ff85` |
| `ZuiNotes_2.0_xiaoai.apk` | 137,634,086 B | `0f921a232077773525cbb02f2a5623072354723b4fa11818fb9c15a38a0a17e2` |

作者：7-Shadow
