#!/system/bin/sh
# Lenovo stock BigPalmInputPolicy uses mode 1 for pen apps and mode 0 otherwise.
# Limit this device-specific hardware setting to the focused Lenovo Notes app.
MODDIR=${0%/*}
TP=vendor.lenovo.hardware.touchscreen.ITouchscreen/default
active=0
if [ -r "$MODDIR/screen_state.sh" ]; then . "$MODDIR/screen_state.sh"; else screen_on(){ return 0; }; fi

set_mode() {
  response=$(service call "$TP" 7 i32 "$1" 2>/dev/null) || return 1
  case "$response" in *'00000001'*) return 0 ;; *) return 1 ;; esac
}

restore() {
  if [ "$active" = 1 ]; then
    set_mode 0
    active=0
  fi
}
trap 'restore; exit 0' HUP INT TERM
trap 'restore' EXIT

while true; do
  # Screen off / folio closed: restore normal touch mode and skip dumpsys.
  if ! screen_on; then
    restore
    sleep 5
    continue
  fi
  focus=$(dumpsys window 2>/dev/null | sed -n 's/.*mCurrentFocus=Window{[^ ]* [^ ]* \([^}]*\)}.*/\1/p' | head -n 1)
  enabled=$(cat "$MODDIR/palm_rejection_enabled" 2>/dev/null)
  case "$focus" in
    com.zui.notes/*)
      if [ "$enabled" = 0 ]; then
        restore
      elif [ "$active" = 0 ]; then
        if set_mode 1; then
          active=1
          echo "$(date '+%F %T') Lenovo Notes focused: palm rejection on"
        fi
      fi
      ;;
    *)
      if [ "$active" = 1 ]; then
        restore
        echo "$(date '+%F %T') Lenovo Notes unfocused: palm rejection off"
      fi
      ;;
  esac
  sleep 1
done
