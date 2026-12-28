#!/system/bin/sh
# Read only tool preferences, never note contents. Sets TEX_WAVE/TEX_LEVEL/TEX_MODE.
# Sourced by service.sh on stroke-down (zero fork); also callable as a standalone script.
resolve_texture(){
  TEX_WAVE=''; TEX_LEVEL=''; TEX_MODE=''
  # Read only tool preferences, never note contents. Output wave, level, tip mode.
  MODDIR=${MODDIR:-${0%/*}}
  # Flipped pen tip always uses the eraser haptic in every app.
  if [ "$1" = rubber ]; then set -- 35 3 0; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3; return 0; fi
  # Focus app is cached on pen-up and by goodnotes_tool_monitor so a stroke-down
  # never pays the ~27ms dumpsys window cost.
  app=''
  [ -r "$MODDIR/focus_app_cache" ] && IFS= read -r app < "$MODDIR/focus_app_cache"
  if [ -z "$app" ]; then
    focus=$(dumpsys window 2>/dev/null | grep 'mCurrentFocus=')
    app=other
    case "$focus" in
      *' com.zui.notes/'*) app=notes ;;
      *' com.lenovo.office/'*) app=office ;;
      *' com.goodnotesapp/'*) app=goodnotes ;;
    esac
    echo "$app" > "$MODDIR/focus_app_cache"
  fi
  # Per-app nib palettes take priority: GoodNotes / ZuiNotes / Office keep their
  # own per-tool haptics even when a global haptic texture is selected in the app.
  if [ "$app" = office ]; then
    mode=''
    [ -r "$MODDIR/office_pen_mode" ] && IFS= read -r mode < "$MODDIR/office_pen_mode"
    [ "$mode" = off ] && return 0
    if [ "$mode" = eraser ]; then set -- 35 3 0; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3; return 0; fi
    case "$mode" in
      fountain) set -- 36 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      marker) set -- 33 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      underline) set -- 32 4 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      highlight) set -- 34 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      *) set -- 36 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
    esac
    return 0
  fi
  if [ "$app" = goodnotes ]; then
    # GoodNotes nib palette: distinct pen haptic textures mapped to the same wave set
    # used by ZuiNotes (com.zui.common.utils.HapticUtil).
    mode=''
    [ -r "$MODDIR/goodnotes_pen_mode" ] && IFS= read -r mode < "$MODDIR/goodnotes_pen_mode"
    case "$mode" in
      eraser) set -- 35 3 0; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      fountain) set -- 36 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      ball|pen) set -- 32 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      pencil) set -- 33 3 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      brush) set -- 33 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      highlight) set -- 34 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      *) set -- 33 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
    esac
    return 0
  fi
  if [ "$app" = notes ]; then
    base=/data/user/0/com.zui.notes/shared_prefs
    tool=''
    for pref in $(ls -t "$base/Annotation_SP.xml" "$base/Notes_sp.xml" 2>/dev/null); do
      tool=$(sed -n 's/.*<string name="last_time_painting_tool">\([^<]*\)<\/string>.*/\1/p' "$pref")
      [ -n "$tool" ] && break
    done
    # Exact mapping from com.zui.common.utils.HapticUtil.getPenType in ZuiNotes.
    case "$tool" in
      *'$GelPen$'*) set -- 32 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      *'$Pencil$'*) set -- 33 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      *'$Highlighter$'*) set -- 34 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      *'$FountainPen$'*) set -- 36 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
      *) set -- 32 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3 ;;
    esac
    return 0
  fi
  # Global pen haptic texture override from companion app (手写笔增强 settings).
  # Uses the GoodNotes nib waveform palette; follow/empty keeps per-app behaviour.
  # Scoped to apps without a built-in nib palette (system / third-party apps) so it
  # never flattens GoodNotes / ZuiNotes / Office per-tool haptics.
  PEN_PREF=/data/user/0/com.x1y9.probe/shared_prefs/pen.xml
  global_mode=''
  if [ -r "$PEN_PREF" ]; then
    while IFS= read -r _ln; do
      case "$_ln" in
        *'name="global_haptic_texture"'*)
          global_mode=${_ln#*'>'}
          global_mode=${global_mode%%'<'*}
          break ;;
      esac
    done < "$PEN_PREF"
  fi
  case "$global_mode" in
    fountain) set -- 36 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3; return 0 ;;
    ball|pen) set -- 32 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3; return 0 ;;
    brush) set -- 33 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3; return 0 ;;
    highlight) set -- 34 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3; return 0 ;;
    pencil) set -- 33 3 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3; return 0 ;;
    eraser) set -- 35 3 0; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3; return 0 ;;
  esac
  # System-wide fallback: any other app or system UI gets the standard pen writing haptic.
  set -- 32 5 1; TEX_WAVE=$1; TEX_LEVEL=$2; TEX_MODE=$3
}
[ -n "${SOURCE_ONLY:-}" ] || { resolve_texture "$1"; [ -n "$TEX_WAVE" ] && echo "$TEX_WAVE $TEX_LEVEL $TEX_MODE"; }
