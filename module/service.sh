#!/system/bin/sh
LOG=/data/local/tmp/lenovo_pen_bridge.log
MODDIR=${0%/*}
PIDFILE=/data/local/tmp/y900_pen_bridge.pid
oldpid=$(cat "$PIDFILE" 2>/dev/null)
if [ -n "$oldpid" ] && kill -0 "$oldpid" 2>/dev/null && tr '\000' ' ' < "/proc/$oldpid/cmdline" 2>/dev/null | grep -q 'y900_pen_bridge/service.sh'; then exit 0; fi
echo $$ > "$PIDFILE"
if [ -r "$MODDIR/screen_state.sh" ]; then . "$MODDIR/screen_state.sh"; else screen_on(){ return 0; }; fi
log(){ echo "$(date '+%F %T') $*" >> "$LOG"; }
while [ "$(getprop sys.boot_completed)" != "1" ]; do sleep 2; done
# ===== merged from Y900 PenButtons + FPS120 =====
resetprop persist.sys.stylus.enable 1 2>/dev/null
for n in support_pen Pen_ID pen_type pen_wakeup_mode pen_wakeup_switch report_threshold gesture_mode game_mode game_edge HighReportRate hall_mode edge_grid_zone haptics panel_direction; do
  if [ -e "/proc/$n" ]; then
    chown system:system "/proc/$n" 2>/dev/null
    chmod 0660 "/proc/$n" 2>/dev/null
  fi
done
[ -e /proc/support_pen ] && chmod 0666 /proc/support_pen 2>/dev/null && echo 1 > /proc/support_pen 2>/dev/null
[ -e /dev/lenovo_penraw ] && chmod 0444 /dev/lenovo_penraw 2>/dev/null
[ -e /dev/uinput ] && chmod 0666 /dev/uinput 2>/dev/null
[ -e /dev/uhid ] && chmod 0666 /dev/uhid 2>/dev/null
[ -e /proc/haptics ] && chmod 0660 /proc/haptics 2>/dev/null
[ -e /proc/haptics ] && [ "$(cat /proc/haptics 2>/dev/null)" != "1" ] && echo 1 > /proc/haptics 2>/dev/null
resetprop -d persist.vendor.bluetooth.mipp.supported 2>/dev/null
setsid nohup "$MODDIR/pen_buttons_daemon.sh" >/dev/null 2>&1 < /dev/null &
setsid nohup "$MODDIR/fps_daemon.sh" >/dev/null 2>&1 < /dev/null &
log "merged pen buttons + fps120 helpers started"
cmd deviceidle whitelist +com.x1y9.probe >/dev/null 2>&1
pm grant com.x1y9.probe android.permission.BLUETOOTH_CONNECT >/dev/null 2>&1
pm grant com.x1y9.probe android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
appops set com.x1y9.probe SYSTEM_ALERT_WINDOW allow >/dev/null 2>&1
am start-foreground-service -n com.x1y9.probe/com.x1y9.app.PenBridgeService >/dev/null 2>&1
# Mirror the stock framework state after a Lenovo pen finishes connecting.
service call vendor.lenovo.hardware.touchscreen.ITouchscreen/default 11 i32 1 >/dev/null 2>&1
service call vendor.lenovo.hardware.touchscreen.ITouchscreen/default 12 i32 0 >/dev/null 2>&1
service call vendor.lenovo.hardware.touchscreen.ITouchscreen/default 14 i32 1 >/dev/null 2>&1
log "v3 merged bridge started"
# Keep Lenovo's hardware palm rejection active while Lenovo Notes has focus.
# The helper restores the normal touch mode when focus leaves the app.
sh "$MODDIR/palm_rejection.sh" >> "$LOG" 2>&1 &
sh "$MODDIR/goodnotes_tool_monitor.sh" >> "$LOG" 2>&1 &
CLASSPATH="$MODDIR/corner.dex" app_process /system/bin PenCorner >> /data/local/tmp/pen-corner.log 2>&1 &
office_tool_monitor(){
  while true; do
    uiautomator events 2>/dev/null | while IFS= read -r event; do
      case "$event" in
        *'EventType: TYPE_VIEW_CLICKED;'*'PackageName: com.lenovo.office;'*)
          case "$event" in
            *'ContentDescription: 选择;'*) mode=off ;;
            *'ContentDescription: 钢笔;'*) mode=fountain ;;
            *'ContentDescription: 马克笔;'*) mode=marker ;;
            *'ContentDescription: 橡皮擦;'*) mode=eraser ;;
            *'ContentDescription: 下划线;'*) mode=underline ;;
            *'ContentDescription: 高亮;'*) mode=highlight ;;
            *) continue ;;
          esac
          echo "$mode" > "$MODDIR/office_pen_mode"
          [ "$mode" = off ] && haptic_stop
          log "office pen mode=$mode"
          ;;
      esac
    done
    sleep 1
  done
}
haptic_impact(){
  wave="$1"; level="${2:-3}"; repeat="${3:-1}"
  (am start-foreground-service -a com.x1y9.probe.HAPTIC_IMPACT \
    -n com.x1y9.probe/com.x1y9.app.PenBridgeService \
    --ei wave "$wave" --ei level "$level" --ei repeat "$repeat" </dev/null >/dev/null 2>&1) &
}
haptic_continuous(){
  wave="$1"; level="${2:-3}"; mode="${3:-1}"
  (am start-foreground-service -a com.x1y9.probe.HAPTIC_CONTINUOUS \
    -n com.x1y9.probe/com.x1y9.app.PenBridgeService \
    --ei wave "$wave" --ei level "$level" --ei friction 1 --ei mode "$mode" </dev/null >/dev/null 2>&1) &
}
haptic_stop(){
  (am start-foreground-service -a com.x1y9.probe.HAPTIC_STOP \
    -n com.x1y9.probe/com.x1y9.app.PenBridgeService </dev/null >/dev/null 2>&1) &
}
refresh_focus_cache(){
  fg=$(dumpsys window 2>/dev/null | grep -m1 'mCurrentFocus=')
  app=other
  case "$fg" in
    *' com.zui.notes/'*) app=notes ;;
    *' com.lenovo.office/'*) app=office ;;
    *' com.goodnotesapp/'*) app=goodnotes ;;
  esac
  echo "$app" > "$MODDIR/focus_app_cache"
}
# Source the texture resolver once (zero fork / zero dumpsys on stroke-down).
SOURCE_ONLY=1
. "$MODDIR/select_texture.sh"
start_selected_texture(){
  resolve_texture "$1"
  [ -n "$TEX_WAVE" ] || return
  haptic_continuous "$TEX_WAVE" "$TEX_LEVEL" "$TEX_MODE"
  log "haptic texture wave=$TEX_WAVE level=$TEX_LEVEL mode=$TEX_MODE"
}
pen_event_stream(){
  getevent -lt "$1" 2>/dev/null &
  reader=$!
  while kill -0 "$reader" 2>/dev/null; do
    if ls -l "/proc/$reader/fd" 2>/dev/null | grep -q '(deleted)'; then
      log "pen input removed; reconnecting reader $reader"
      date +%s > /data/local/tmp/.pen_input_reset 2>/dev/null
      kill "$reader" 2>/dev/null
      break
    fi
    if screen_on; then sleep 1; else sleep 5; fi
  done
  wait "$reader" 2>/dev/null
}
haptic_pen_monitor(){
  while true; do
    pdev=""
    for node in /sys/class/input/event*; do
      [ -r "$node/device/name" ] || continue
      [ "$(cat "$node/device/name")" = "NVTCapacitivePen" ] || continue
      pdev="/dev/input/${node##*/}"; break
    done
    if [ -z "$pdev" ]; then sleep 2; continue; fi
    log "haptic listening $pdev"
    refresh_focus_cache
    rubber=0; touching=0
    pen_event_stream "$pdev" | while IFS= read -r line; do
      case "$line" in
        *BTN_TOOL_RUBBER*DOWN*) rubber=1; touching=1; start_selected_texture rubber; log "haptic eraser start" ;;
        *BTN_TOOL_RUBBER*UP*) rubber=0; touching=0; haptic_stop; (refresh_focus_cache) & log "haptic eraser stop" ;;
        *BTN_TOUCH*DOWN*)
          if [ "$rubber" -eq 0 ] && [ "$touching" -eq 0 ]; then
            touching=1
            [ -r "$MODDIR/focus_app_cache" ] || refresh_focus_cache
            start_selected_texture pen
          fi ;;
        *BTN_TOUCH*UP*)
          if [ "$rubber" -eq 0 ] && [ "$touching" -eq 1 ]; then touching=0; haptic_stop; (refresh_focus_cache) & log "haptic ballpoint stop"; fi ;;
      esac
    done
    sleep 1
  done
}
haptic_pen_monitor &
# Show the pen battery pill when the pen is placed back on the magnetic charger.
# Do NOT use the och1909 hall3 node: it only pulses briefly (HALL3_NEAR/FAR) on any
# pen movement near the magnet, so it fires on pickup as well. The CPS wireless
# charger driver exposes the settled state: cps_wls_tx/online is 1 only while the
# pen is attached and being charged (kernel uevent attach:ATTACHED=1), and 0 after removal.
PEN_WLS=/sys/class/power_supply/cps_wls_tx/online
PEN_PREF=/data/user/0/com.x1y9.probe/shared_prefs/pen.xml
PEN_RECOVER_LOCK=/data/local/tmp/.pen_recover.lock
PEN_INPUT_RESET=/data/local/tmp/.pen_input_reset
PEN_SELF_REFRESH=/data/local/tmp/.pen_self_refresh
PEN_RECOVER_MIN_DOCK=10
PEN_RECOVER_LONG_DOCK=3600
PEN_RECOVER_COOLDOWN=30
recover_enabled(){
  # App switch "auto_recover" (default on); disabled when pen.xml stores value="false"
  if [ -r "$PEN_PREF" ] && grep -q 'name="auto_recover" value="false"' "$PEN_PREF" 2>/dev/null; then
    return 1
  fi
  return 0
}
pen_mac(){
  # NOTE: avoid bracket-escaping in awk regex here: module service.sh may run with
  # busybox awk where gsub(/[\[\]]/, ...) behaves differently; strip with tr instead.
  awk '
    /^\[[0-9a-fA-F][0-9a-fA-F]:[0-9a-fA-F][0-9a-fA-F]:/ { a=$0 }
    /^Name = / { if (index($0, "Pen") > 0 || index($0, "Lenovo") > 0) { print a; exit } }
  ' /data/misc/bluedroid/bt_config.conf 2>/dev/null | tr -d '[]\r'
}
recover_pen_hid(){
  docked="$1"
  # Mark this as a module-initiated HID refresh so pen_attach_monitor does not
  # mistake the resulting input-device re-enumeration for an external pen wake.
  date +%s > "$PEN_SELF_REFRESH" 2>/dev/null
  # Stop any continuous haptic before the link bounces, otherwise a write may be
  # left running after the pen is lifted (strokes and vibration out of sync).
  haptic_stop
  # Ask the companion app to close its BLE GATT client FIRST. Its own HID_HOST
  # disconnect needs BLUETOOTH_PRIVILEGED (unavailable to uid 10297), so root
  # penhid.dex performs the actual HID disconnect/reconnect below. Closing GATT
  # first frees the ACL for HID reconnect and lets the app reattach GATT and
  # finish haptic config immediately on HID CONNECTED instead of waiting for its
  # 1.5s hidPoll (the source of the 1-2s haptic lag after pickup).
  (am start-foreground-service -a com.x1y9.probe.HID_REFRESH     -n com.x1y9.probe/com.x1y9.app.PenBridgeService </dev/null >/dev/null 2>&1) &
  sleep 0.1
  # Only drop and re-open the pen's HID profile through the system HID host service
  # (root app_process helper). This does NOT restart the bluetooth process, so other
  # connected devices (earbuds, keyboards) stay connected.
  mac=$(pen_mac)
  log "pen recovery: refreshing pen HID + GATT (docked ${docked}s mac=${mac:-auto})"
  t0=$(date +%s)
  attempt=0
  while [ "$attempt" -lt 2 ]; do
    attempt=$((attempt + 1))
    out=$(CLASSPATH="$MODDIR/penhid.dex" app_process /system/bin PenHidRefresh $mac 2>&1)
    rc=$?
    echo "$out" | while IFS= read -r line; do
      [ -n "$line" ] && log "penhid: $line"
    done
    if [ "$rc" = "0" ]; then
      # Trigger the companion app's fast GATT reconnect (500ms) instead of waiting
      # for its 1.5s hidPoll, so haptic config finishes ~0.6s after HID is back.
      (am start-foreground-service -a reconfigure         -n com.x1y9.probe/com.x1y9.app.PenBridgeService </dev/null >/dev/null 2>&1) &
      t1=$(date +%s)
      log "pen recovery done in $((t1 - t0))s (pen HID reconnected, app GATT reconfigured)"
      # Any stale continuous command was already cleared before the link bounce
      # (recover_pen_hid start + app HID_REFRESH). Do NOT schedule a delayed stop
      # here: it used to cut off the very first stroke right after pickup.
      return
    fi
    log "pen recovery: helper exit=$rc (attempt $attempt)"
    sleep 0.5
  done
}
last_recover=0
maybe_recover(){
  reason="$1"; docked="${2:-0}"
  if ! recover_enabled; then
    log "pen recovery skipped: disabled in app settings ($reason)"
    return 1
  fi
  now=$(date +%s)
  lock_ts=$(cat "$PEN_RECOVER_LOCK" 2>/dev/null)
  if [ -n "$lock_ts" ] && [ $((now - lock_ts)) -lt 25 ]; then
    log "pen recovery skipped: already running ($reason)"
    return 1
  fi
  if [ "$last_recover" != "0" ] && [ $((now - last_recover)) -lt "$PEN_RECOVER_COOLDOWN" ]; then
    log "pen recovery skipped: cooldown ($reason)"
    return 1
  fi
  echo "$now" > "$PEN_RECOVER_LOCK" 2>/dev/null
  last_recover=$now
  log "pen recovery trigger: $reason (docked ${docked}s)"
  ( recover_pen_hid "$docked"; rm -f "$PEN_RECOVER_LOCK" ) &
  return 0
}
pen_attach_monitor(){
  [ -r "$PEN_WLS" ] || return
  last=$(cat "$PEN_WLS" 2>/dev/null)
  dock_at=0
  [ "$last" = "1" ] && dock_at=$(date +%s)
  long_dock=0
  last_reset=""
  pen_asleep=0
  sleep_since=0
  sleep_attempts=0
  screen_was_on=0
  need_wake_recover=0
  tick=0
  log "pen attach monitor started (cps_wls_tx online=$last)"
  while true; do
    v=$(cat "$PEN_WLS" 2>/dev/null)
    now=$(date +%s)
    if [ "$v" = "1" ] && [ "$last" != "1" ]; then
      # debounce: require two consecutive online reads
      sleep 0.3
      v2=$(cat "$PEN_WLS" 2>/dev/null)
      if [ "$v2" = "1" ]; then
        lvl=$(cat /sys/class/power_supply/cps_wls_tx/capacity 2>/dev/null)
        dock_at=$(date +%s)
        long_dock=0
        sleep_attempts=0
        need_wake_recover=0
        log "pen placed on charger (online=1 capacity=$lvl)"
        if screen_on; then
          (am start-foreground-service -a com.x1y9.probe.PEN_ATTACHED \
            -n com.x1y9.probe/com.x1y9.app.PenBridgeService </dev/null >/dev/null 2>&1) &
        else
          log "screen off: skip pen battery pill"
        fi
        last=1
      fi
    elif [ "$v" != "1" ] && [ "$last" = "1" ]; then
      now=$(date +%s)
      docked=$((now - ${dock_at:-$now}))
      log "pen picked up from charger (online=0 docked=${docked}s)"
      if [ "$long_dock" = "1" ]; then
        log "pen was idle on charger over 1h; single recovery on pickup"
        long_dock=0
      fi
      if [ "$docked" -ge "$PEN_RECOVER_MIN_DOCK" ]; then
        maybe_recover "pickup after ${docked}s on charger" "$docked"
      fi
      dock_at=0
      last="$v"
    elif [ "$v" = "1" ] && [ "$dock_at" != "0" ] && [ "$long_dock" = "0" ]; then
      if [ $((now - dock_at)) -ge "$PEN_RECOVER_LONG_DOCK" ]; then
        long_dock=1
        log "pen idle on charger for over 1h: auto-recovery idle, will run once on next pickup"
      fi
      last="$v"
    else
      last="$v"
    fi
    # The touchscreen driver re-enumerates NVTCapacitivePen when the pen digitizer sleeps.
    # Ignore re-enumeration caused by our own HID refresh: it used to clear
    # sleep_attempts and re-arm recovery forever, bouncing HID/GATT every 30s while
    # the pen was simply idle, which interrupted haptics mid-stroke.
    rm_ts=$(cat "$PEN_INPUT_RESET" 2>/dev/null)
    self_ts=$(cat "$PEN_SELF_REFRESH" 2>/dev/null)
    self_recent=0
    if [ -n "$self_ts" ] && [ $((now - self_ts)) -lt 5 ]; then self_recent=1; fi
    if [ -n "$rm_ts" ] && [ "$rm_ts" != "$last_reset" ]; then
      last_reset="$rm_ts"
      if [ "$self_recent" = "1" ]; then
        log "pen input re-enumerated (self HID refresh, ignored)"
      else
        need_wake_recover=1
        log "pen digitizer re-enumerated externally; armed HID refresh for next wake"
      fi
    fi
    tick=$((tick + 1))
    if [ $((tick % 10)) -eq 0 ]; then
      if cat /proc/fw_pen_state >/dev/null 2>&1; then
        if [ "$pen_asleep" = "1" ]; then
          asleep_for=$((now - sleep_since))
          pen_asleep=0
          log "pen digitizer awake after ${asleep_for}s asleep"
          # Recover ONCE on a genuine asleep -> awake transition (pen picked up
          # from desk / first hover), never on a periodic idle timer.
          if [ "$need_wake_recover" = "1" ] || [ "$asleep_for" -ge 45 ]; then
            need_wake_recover=0
            maybe_recover "pen woke up after ${asleep_for}s asleep"
          fi
        fi
      else
        if [ "$pen_asleep" != "1" ]; then
          pen_asleep=1
          sleep_since=$now
          screen_was_on=0
          haptic_stop
          log "pen digitizer asleep (no pen fw response)"
        fi
      fi
    fi
    # Screen off / folio closed: idle the pickup poll at 1s instead of 0.1s so
    # standby stops waking 10 times a second; resume fast polling when lit.
    if screen_on; then sleep 0.1; else sleep 1; fi
  done
}
pen_attach_monitor &
# uiautomator events holds a UiAutomation connection and suppresses ordinary
# accessibility services (including Scene) for as long as this monitor runs.
# Keep Office tool-mode tracking off until it uses a non-UiAutomation source.
disable_system_shortcuts(){
  CLASSPATH="$MODDIR/inputctl.dex" app_process /system/bin InputDeviceCtl disable >> "$LOG" 2>&1
}
toggle_creation_brush_eraser(){
  if [ -z "$creation_brush_x" ]; then
    xml=/data/local/tmp/pen_creation_ui.xml
    uiautomator dump "$xml" >/dev/null 2>&1 || return
    normalized=$(sed 's/></>\n</g' "$xml")
    brush=$(printf '%s\n' "$normalized" | grep 'resource-id="com.miui.creation:id/creation_brush_select"' | head -n 1)
    eraser=$(printf '%s\n' "$normalized" | grep 'resource-id="com.miui.creation:id/creation_brush_eraser"' | head -n 1)
    [ -n "$brush" ] && [ -n "$eraser" ] || return
    bb=$(printf '%s' "$brush" | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1,\2,\3,\4/p')
    eb=$(printf '%s' "$eraser" | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1,\2,\3,\4/p')
    IFS=, read bx1 by1 bx2 by2 <<EOF
$bb
EOF
    IFS=, read ex1 ey1 ex2 ey2 <<EOF
$eb
EOF
    creation_brush_x=$(((bx1+bx2)/2)); creation_brush_y=$(((by1+by2)/2))
    creation_eraser_x=$(((ex1+ex2)/2)); creation_eraser_y=$(((ey1+ey2)/2))
    [ "$ey1" -lt "$by1" ] && creation_is_eraser=1 || creation_is_eraser=0
  fi
  if [ "$creation_is_eraser" -eq 1 ]; then
    input tap "$creation_brush_x" "$creation_brush_y"; creation_is_eraser=0; log "creation: eraser -> brush (cached)"
  else
    input tap "$creation_eraser_x" "$creation_eraser_y"; creation_is_eraser=1; log "creation: brush -> eraser (cached)"
  fi
}
PEN_PREF=/data/user/0/com.x1y9.probe/shared_prefs/pen.xml
pref_bool(){
  sed -n "s/.*<boolean name=\"$1\" value=\"\([^\"]*\)\".*/\1/p" "$PEN_PREF" 2>/dev/null | head -n 1
}
pref_str(){
  sed -n "s/.*<string name=\"$1\">\([^<]*\)<\/string>.*/\1/p" "$PEN_PREF" 2>/dev/null | head -n 1
}
pref_int(){
  sed -n "s/.*<int name=\"$1\" value=\"\([0-9]*\)\".*/\1/p" "$PEN_PREF" 2>/dev/null | head -n 1
}
start_top_window(){
  if [ "$(pref_bool tail)" = "false" ]; then
    log "top button double press: disabled in app settings"
    return
  fi
  comp=$(pref_str top_button_component)
  if [ -n "$comp" ]; then
    (am start --windowingMode 5 -n "$comp" </dev/null >/dev/null 2>&1) &
    log "top button double press: $comp in freeform window"
  else
    (am start --windowingMode 5 -a miui.intent.action.DIRECT_RECORD \
      -n com.android.soundrecorder/.RecorderActivityProxy \
      --ez extra_short_cuts_start_record true </dev/null >/dev/null 2>&1) &
    log "top button double press: recording started in freeform window"
  fi
}
node_center(){
  printf '%s' "$1" | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
pixel_blue(){
  # args: x y ; uses $SC_RAW from screencap raw (width/height header + RGBA)
  wh=$(od -An -tu4 -N8 "$SC_RAW" 2>/dev/null)
  set -- $wh "$1" "$2"
  w=$1; h=$2; x=$3; y=$4
  [ -n "$w" ] && [ -n "$x" ] || return 1
  off=$((12 + (y * w + x) * 4))
  rgb=$(dd if="$SC_RAW" bs=1 skip=$off count=3 2>/dev/null | od -An -tu1)
  set -- $rgb
  [ -n "$1" ] || return 1
  [ "$3" -gt 150 ] && [ "$1" -lt 130 ]
}
toggle_notes_brush_eraser(){
  xml=/data/local/tmp/pen_notes_ui.xml
  SC_RAW=/data/local/tmp/pen_notes_sc.raw
  uiautomator dump "$xml" >/dev/null 2>&1 || return
  normalized=$(sed 's/></>\n</g' "$xml")
  eraser=$(printf '%s\n' "$normalized" | grep 'content-desc="像素橡皮擦"' | head -n 1)
  brush=$(printf '%s\n' "$normalized" | grep 'content-desc="画笔"' | head -n 1)
  if [ -z "$eraser" ] || [ -z "$brush" ]; then
    log "notes toolbar not visible; sending stylus primary key"
    input keyevent 308
    return
  fi
  set -- $(node_center "$eraser"); ex=$1; ey=$2
  set -- $(node_center "$brush"); bx=$1; by=$2
  [ -n "$ex" ] && [ -n "$bx" ] || return
  screencap "$SC_RAW" 2>/dev/null
  if pixel_blue "$ex" "$ey"; then
    input tap "$bx" "$by"
    log "notes: eraser -> brush"
  else
    input tap "$ex" "$ey"
    log "notes: brush -> eraser"
  fi
  rm -f "$SC_RAW"
}
toggle_brush_eraser(){
  focus=$(dumpsys window 2>/dev/null | grep -m1 'mCurrentFocus=')
  case "$focus" in
    *com.zui.notes/*) toggle_notes_brush_eraser ;;
    *com.miui.creation/*) toggle_creation_brush_eraser ;;
    *) input keyevent 308; log "double tap: sent stylus primary key (308)" ;;
  esac
}
start_double_tap_action(){
  comp=$(pref_str double_tap_component)
  case "$comp" in
    "")
      log "tap action: no app selected, ignored" ;;
    toggle)
      toggle_brush_eraser ;;
    *)
      (am start -n "$comp" </dev/null >/dev/null 2>&1) &
      log "tap action: open $comp" ;;
  esac
}
handle_tap(){
  got="$1"
  want=$(pref_int tap_count)
  [ "$want" = "3" ] || want=2
  log "tap gesture: ${got}x (configured ${want}x)"
  if [ "$got" = "$want" ]; then
    haptic_impact 4 3 1
    start_double_tap_action
  fi
}
handle_device(){
  dev="$1"; squeezing=0; squeeze_at=0; top_release_at=""
  disable_system_shortcuts
  log "listening $dev with HyperOS shortcut channel disabled"
  pen_event_stream "$dev" | while IFS= read -r line; do
    case "$line" in
      *MSC_SCAN*000c0601*) handle_tap 2 ;;
      *MSC_SCAN*000c0602*) handle_tap 3 ;;
      *MSC_SCAN*000c0613*) haptic_impact 1 2 1; input keycombination 113 31; log "swipe up: ctrl+c" ;;
      *MSC_SCAN*000c0612*) haptic_impact 1 2 1; input keycombination 113 50; log "swipe down: ctrl+v" ;;
      *MSC_SCAN*000c0619*) haptic_impact 7 3 1; squeezing=1; squeeze_at=$(date +%s%3N) ;;
      *MSC_SCAN*000c0620*)
        if [ "$squeezing" -eq 1 ]; then
          now=$(date +%s%3N); held=$((now-squeeze_at)); squeezing=0
          if [ "$held" -ge 80 ] && [ "$held" -le 5000 ]; then
            am start-foreground-service -a android.intent.action.ASSIST -n com.miui.voiceassist/com.xiaomi.voiceassistant.VoiceService --es voice_assist_start_from_key home_xiaoai >/dev/null 2>&1
            log "squeeze release ${held}ms: global screen catcher + circle selection"
          fi
        fi ;;
      *MSC_SCAN*000c0623*) haptic_impact 1 3 1; log "top button down" ;;
      *MSC_SCAN*000c0624*)
        now=$(date +%s%3N)
        if [ -n "$top_release_at" ]; then
          gap=$(awk -v now="$now" -v prev="$top_release_at" 'BEGIN { printf "%.0f", now-prev }')
        else
          gap=0
        fi
        log "top button up gap=${gap}ms"
        if [ -n "$top_release_at" ] && awk -v gap="$gap" 'BEGIN { exit !(gap>=60 && gap<=650) }'; then
          top_release_at=""
          start_top_window
        else
          top_release_at=$now
        fi ;;
      *MSC_SCAN*) log "raw scan: $line" ;;
    esac
  done
}
while true; do
  disable_system_shortcuts
  dev=""
  for node in /sys/class/input/event*; do
    [ -r "$node/device/name" ] || continue
    case "$(cat "$node/device/name")" in "Lenovo Tab Pen Pro"*"Consumer Control") ;; *) continue ;; esac
    dev="/dev/input/${node##*/}"; break
  done
  [ -n "$dev" ] && handle_device "$dev" || sleep 1
done
