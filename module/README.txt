Y900 13 (TB522FU) HyperOS 4.0.6.0 手写笔适配 + 120Hz 刷新率 合并模块
Version v3.8  ·  Author: 7-Shadow

本模块合并了：
1) Lenovo Tab Pen Pro 2 Bridge v2.0（手写笔手势 / 触感 / 掌托 / 便签快捷）
2) Y900 PenButtons（震动开关、/dev/uhid 权限、蓝牙 HOGP 修复、MIPP 禁用）
3) Y900 FPS120（persist.vendor.dfps.level 锁定 120Hz 修复）

Features:
- Lenovo Tab Pen Pro 2 support (paired-name matching, input device names, haptic GATT profile)
- 触控区轻击 2 次：打开 App 内选择的任意应用（默认联想便签，全系统任意界面生效）；也可在 App 内改为“切换画笔 / 橡皮擦”
- 侧身键上滑复制 / 下滑粘贴（Ctrl+C / Ctrl+V）
- 捏笔身：唤起小爱同学
- 顶部按键双击：以悬浮小窗打开自定义应用（默认录音机小窗）
- 右下角斜划（从角向内）：新建联想便签手写
- 全系统书写 / 倒置橡皮触感，App 内可分别调 0-5 强度
- 分应用笔触震动纹理：联想笔记（中性笔/铅笔/荧光笔/钢笔）、联想文档（钢笔/马克笔/高亮等），
  v3.8 新增 GoodNotes（com.goodnotesapp 7.2.4）：钢笔/圆珠笔/画笔/荧光笔/铅笔/橡皮擦分别触发
  与联想笔记同一套笔身震动波形；仅 GoodNotes 在前台时监听其笔尖选中事件，退出即释放，
  不影响系统无障碍服务
- 联想笔记掌托防误触随焦点自动开关
- 开机启用 /proc/haptics 震动开关，修复 /dev/uhid、/dev/uinput 权限与蓝牙 HOGP 链路
- 刷新率修复：开机将 persist.vendor.dfps.level 与用户档位对齐到 120Hz 并守护
- 手写笔自动回连修复（v3.1）：配套 App 只在系统 HID 已连接后才附加 GATT 读取触感服务，
  HID 断开时立即释放链路，不再抢占笔的 BLE 连接；笔从磁吸处拿起后由系统 HID 自动重连，
  触感/按键/手势随 HID 恢复自动就绪，无需手动重新连接
- 磁吸电量弹窗（v3.2 / v3.3）：手写笔放回磁吸充电处时，在桌面“钱包”与“未成年人模式”
  图标上方弹出 HyperOS 风格电量卡片（拟物手写笔图标，读取笔 BLE Battery Level 0x2A19），
  约 3 秒后自动收起；开机由模块自动授予配套 App 悬浮窗（SYSTEM_ALERT_WINDOW）、蓝牙连接与通知权限。
  v3.3 触发信号改用无线充电驱动 cps_wls_tx/online（笔吸附充电时为 1、拿起后为 0），
  不再使用会随移动瞬时跳变的 hall3，因此只在放回时弹出、拿起时不弹
- 磁吸后拿起失灵自动恢复（v3.4 ~ v3.6）：笔在磁吸处充电数秒以上后，HID 连接仍显示已连接但笔
  不再上报输入（书写/按键/触感全失效，需重新放回磁吸才能恢复）。模块检测到静置 ≥10 秒后
  拿起且 HOGP 仍连接时，自动重新建立 HID 连接，无需手动重放。
  v3.6：改用 root 辅助程序 penhid.dex（app_process）调用系统 HID Host 服务，只断开并重连
  手写笔自己的 HID 连接；不再重启蓝牙进程，耳机、键盘等其它蓝牙设备不会断连。
  v3.7：恢复速度优化——拿起检测轮询 0.1 秒，辅助程序在断开生效（约 30ms）后间隔 0.2 秒立即
  重连，并在 HID 重新连接（约 0.4 秒）时立即退出；拿起后约 0.5 秒笔即可书写
  v3.5：阈值 10 秒；App“连接与状态”新增“磁吸拿起自动恢复”开关（auto_recover，默认开）；
  静置超过 1 小时进入待机（不重复动作），下次拿起只恢复一次；恢复任务单实例 + 30 秒冷却

Requirements:
- Lenovo Y900 13 / TB522FU running HyperOS 4.0.6.0 (Android 17)
- unlocked bootloader and SukiSU Nova / KernelSU root
- paired Lenovo Tab Pen Pro 2
- companion APK com.x1y9.probe (LenovoPenBridge 2.0, versionCode 211+) installed with Bluetooth/notification permissions

Install companion APK first, then install this module ZIP in SukiSU/KernelSU manager and reboot.
This module does not modify bootloader or firmware partitions.
