#!/system/bin/sh
# Track GoodNotes pen/tool selection via UiAutomation TYPE_VIEW_SELECTED events.
# The reader runs ONLY while GoodNotes is the foreground app so ordinary accessibility
# services are not suppressed during normal system use.
LOG=/data/local/tmp/lenovo_pen_bridge.log
MODDIR=${0%/*}
MODE_FILE="$MODDIR/goodnotes_pen_mode"
if [ -r "$MODDIR/screen_state.sh" ]; then . "$MODDIR/screen_state.sh"; else screen_on(){ return 0; }; fi
log(){ echo "$(date '+%F %T') $*" >> "$LOG"; }

event_reader(){
  uiautomator events 2>/dev/null | while IFS= read -r event; do
    case "$event" in
      *'EventType: TYPE_VIEW_SELECTED;'*'PackageName: com.goodnotesapp;'*)
        desc=$(printf '%s' "$event" | sed -n 's/.*ContentDescription: \([^;]*\);.*/\1/p')
        case "$desc" in
          钢笔) mode=fountain ;;
          圆珠笔) mode=ball ;;
          画笔) mode=brush ;;
          荧光笔) mode=highlight ;;
          铅笔) mode=pencil ;;
          橡皮擦) mode=eraser ;;
          笔) mode=pen ;;
          *) continue ;;
        esac
        [ "$(cat "$MODE_FILE" 2>/dev/null)" = "$mode" ] && continue
        echo "$mode" > "$MODE_FILE"
        log "goodnotes pen mode=$mode ($desc)"
        ;;
    esac
  done
}

reader_pid=0
while true; do
  # Screen off / folio closed: stop UiAutomation and skip dumpsys entirely so
  # standby can sleep instead of waking the shell every second.
  if ! screen_on; then
    if [ "$reader_pid" != "0" ]; then
      kill "$reader_pid" 2>/dev/null
      killall uiautomator 2>/dev/null
      reader_pid=0
      log "goodnotes tool monitor stopped (screen off)"
    fi
    [ "$(cat "$MODDIR/focus_app_cache" 2>/dev/null)" = "other" ] || echo other > "$MODDIR/focus_app_cache"
    sleep 5
    continue
  fi
  fg=$(dumpsys window 2>/dev/null | grep -m1 'mCurrentFocus=')
  app=other
  case "$fg" in
    *' com.zui.notes/'*) app=notes ;;
    *' com.lenovo.office/'*) app=office ;;
    *' com.goodnotesapp/'*) app=goodnotes ;;
  esac
  echo "$app" > "$MODDIR/focus_app_cache"
  case "$fg" in
    *' com.goodnotesapp/'*)
      if [ "$reader_pid" = "0" ] || ! kill -0 "$reader_pid" 2>/dev/null; then
        # a leaked uiautomator holds the single UiAutomation connection
        [ -n "$(pidof uiautomator)" ] && killall uiautomator 2>/dev/null
        sleep 0.3
        event_reader &
        reader_pid=$!
        log "goodnotes tool monitor started (pid=$reader_pid)"
        sleep 2
      fi
      ;;
    *)
      if [ "$reader_pid" != "0" ]; then
        kill "$reader_pid" 2>/dev/null
        killall uiautomator 2>/dev/null
        reader_pid=0
        log "goodnotes tool monitor stopped"
      fi
      ;;
  esac
  sleep 1
done
