#!/system/bin/sh
# 轻量守护：保持 /proc/haptics=1（震动反馈）与 /dev/uhid、/dev/uinput 权限，
# 防止被 ueventd 或系统服务重置导致震动/蓝牙按键失效。不启动任何 penbridge 实例
# （系统自带 /system/lwky/penbridge_hyperos 已由 init.lwky.rc 的 lwky_pen 服务负责按键桥接）。
LOCK=/data/local/tmp/y900_pen_buttons.lock
MODDIR=${0%/*}
if [ -r "$MODDIR/screen_state.sh" ]; then . "$MODDIR/screen_state.sh"; else screen_on(){ return 0; }; fi

if [ -f "$LOCK" ]; then
    oldpid=$(cat "$LOCK" 2>/dev/null)
    if [ -n "$oldpid" ] && kill -0 "$oldpid" 2>/dev/null; then
        if tr '\0' ' ' < "/proc/$oldpid/cmdline" 2>/dev/null | grep -q "pen_buttons_daemon.sh"; then
            exit 0
        fi
    fi
    rm -f "$LOCK" 2>/dev/null
fi
echo $$ > "$LOCK"
trap 'rm -f "$LOCK" 2>/dev/null' EXIT INT TERM

while true; do
    [ -e /proc/haptics ] && [ "$(cat /proc/haptics 2>/dev/null)" != "1" ] && echo 1 > /proc/haptics 2>/dev/null
    [ -e /dev/uhid ] && [ "$(stat -c %a /dev/uhid 2>/dev/null)" != "666" ] && chmod 0666 /dev/uhid 2>/dev/null
    [ -e /dev/uinput ] && [ "$(stat -c %a /dev/uinput 2>/dev/null)" != "666" ] && chmod 0666 /dev/uinput 2>/dev/null
    # 防止系统/蓝牙栈重启时重新加载 build.prop 的 mipp.supported=piano
    [ -n "$(getprop persist.vendor.bluetooth.mipp.supported 2>/dev/null)" ] && \
        /data/adb/ksud resetprop -d persist.vendor.bluetooth.mipp.supported >/dev/null 2>&1
    if screen_on; then sleep 3; else sleep 15; fi
done
