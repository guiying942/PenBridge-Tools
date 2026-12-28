#!/system/bin/sh
# 防御性监测：若运行期 dfps.level 被其它进程改走（如 144），写回 120。
# 绝不 kill surfaceflinger —— 此移植系统杀 SF 会触发 face HAL binder 死亡回调 abort，
# 导致 system_server 崩溃重启。
RESETPROP=/data/adb/ksud
LOCK=/data/local/tmp/y900_fps120_daemon.lock
TARGET=120
MODDIR=${0%/*}
if [ -r "$MODDIR/screen_state.sh" ]; then . "$MODDIR/screen_state.sh"; else screen_on(){ return 0; }; fi

if [ -f "$LOCK" ]; then
    oldpid=$(cat "$LOCK" 2>/dev/null)
    if [ -n "$oldpid" ] && kill -0 "$oldpid" 2>/dev/null; then
        if tr '\0' ' ' < "/proc/$oldpid/cmdline" 2>/dev/null | grep -q "fps_daemon.sh"; then
            exit 0
        fi
    fi
    rm -f "$LOCK" 2>/dev/null
fi
echo $$ > "$LOCK"
trap 'rm -f "$LOCK" 2>/dev/null' EXIT INT TERM

while true; do
    cur=$(getprop persist.vendor.dfps.level 2>/dev/null)
    [ "$cur" = "$TARGET" ] || "$RESETPROP" resetprop -p persist.vendor.dfps.level "$TARGET" >/dev/null 2>&1
    if screen_on; then sleep 3; else sleep 15; fi
done
