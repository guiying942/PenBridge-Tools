#!/system/bin/sh
# 1) 恢复手写笔识别属性（vendor 白名单 + 蓝牙按键支持）
resetprop persist.sys.stylus.enable 1
resetprop persist.stylus.palm.reject 1
resetprop ro.vendor.config.lgsi.pen.bluetooth_key.support 1
resetprop ro.vendor.config.lgsi.pen.compat.project 1
resetprop ro.vendor.config.lgsi.pen_info "0x617F:0x17EF:Lenovo Tab Pen Plus;0x61A1:0x17EF:Lenovo Tab Pen Pro;0x622E:0x17EF:Lenovo Tab Pen Pro 2"

# 2) 修复触控笔相关 /proc 节点权限
for n in support_pen Pen_ID pen_type pen_wakeup_mode pen_wakeup_switch report_threshold \
         gesture_mode game_mode game_edge HighReportRate hall_mode edge_grid_zone haptics panel_direction; do
    if [ -e "/proc/$n" ]; then
        chown system:system "/proc/$n" 2>/dev/null
        chmod 0660 "/proc/$n" 2>/dev/null
    fi
done
[ -e /proc/support_pen ] && chmod 0666 /proc/support_pen 2>/dev/null
[ -e /dev/lenovo_penraw ] && chmod 0444 /dev/lenovo_penraw 2>/dev/null
[ -e /dev/uinput ] && chmod 0666 /dev/uinput 2>/dev/null
# 修复移植包 ueventd 将 /dev/uhid 设为 uhid:uhid(0660) 导致蓝牙 HID 栈打不开 uhid 驱动
[ -e /dev/uhid ] && chmod 0666 /dev/uhid 2>/dev/null

# 3) 尽早打开内核手写笔开关
[ -e /proc/support_pen ] && echo 1 > /proc/support_pen 2>/dev/null

# 4) 启用手写笔震动反馈开关：
#    原厂 rc 只对 /proc/haptics 做 chown/chmod，从未写入值，开机恒为 0，
#    导致 AP602U 二代 Pro 笔的震动反馈系统始终关闭。写入 1 触发 NVT 驱动
#    nvt_haptics_store: haptics state 1! 启用震动反馈。
[ -e /proc/haptics ] && chmod 0660 /proc/haptics 2>/dev/null
[ -e /proc/haptics ] && [ "$(cat /proc/haptics 2>/dev/null)" != "1" ] && echo 1 > /proc/haptics 2>/dev/null

# 5) 关键：禁用 HyperOS 蓝牙栈的 MIPP 专用笔通道
#    /product/etc/build.prop:206 persist.vendor.bluetooth.mipp.supported=piano
#    使 libbluetooth_jni.so 的 check_mipp_device 判定 support_mipp=true，
#    强制走 /dev/mipp_pen0（联想底包无此节点）或 itouchfeature HAL（接口不匹配），
#    两者皆失败 → bta_hh_co_open failed → hh_open_handler: Failed to open uhid driver，
#    笔的蓝牙 HID 永远建不起来，按键/侧滑/震动全部无响应。
#    删除该 prop 后蓝牙栈回退标准 HOGP→/dev/uhid 通道，笔的按钮键码正常上报。
resetprop -d persist.vendor.bluetooth.mipp.supported 2>/dev/null

# ===== merged from Y900 FPS120 =====
# 修复刷新率被 /odm/etc/build.prop 的 persist.vendor.dfps.level=144 强制锁死 144Hz
/data/adb/ksud resetprop -p persist.vendor.dfps.level 120 >/dev/null 2>&1
