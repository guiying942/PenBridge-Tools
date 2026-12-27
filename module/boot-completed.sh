#!/system/bin/sh
# ===== merged from Y900 FPS120 =====
# 刷新率开机对齐到 120Hz：HyperOS 开机会把 user_refresh_rate 重置回 60，
# 与固定的 dfps.level=120 不一致会导致 DFPS 降到 60Hz；此处对齐保证稳定 120Hz。
settings put secure user_refresh_rate 120 2>/dev/null
settings put secure miui_refresh_rate 120 2>/dev/null

# ===== merged from Y900 PenButtons =====
# 开机完成后再补一次节点权限、开关与震动（部分节点 late_start 才出现）
resetprop persist.sys.stylus.enable 1
[ -e /proc/support_pen ] && chmod 0666 /proc/support_pen 2>/dev/null && echo 1 > /proc/support_pen 2>/dev/null
[ -e /dev/lenovo_penraw ] && chmod 0444 /dev/lenovo_penraw 2>/dev/null
[ -e /dev/uinput ] && chmod 0666 /dev/uinput 2>/dev/null
[ -e /dev/uhid ] && chmod 0666 /dev/uhid 2>/dev/null
[ -e /proc/haptics ] && chmod 0660 /proc/haptics 2>/dev/null
# 仅在值非 1 时写入，避免每次开机重建 NVTCapacitivePen 输入设备
[ -e /proc/haptics ] && [ "$(cat /proc/haptics 2>/dev/null)" != "1" ] && echo 1 > /proc/haptics 2>/dev/null

# 补齐 HyperOS 触觉反馈设置（移植系统这几项为 null，会导致 framework 侧不触发震动请求）
settings put secure haptic_feedback_enabled 1 2>/dev/null
settings put secure haptic_feedback_intensity 2 2>/dev/null
settings put secure haptic_feedback_scale 1 2>/dev/null

# 禁用 MIPP 专用笔通道，回退标准 HOGP→/dev/uhid（见 post-fs-data.sh 说明）
resetprop -d persist.vendor.bluetooth.mipp.supported 2>/dev/null
