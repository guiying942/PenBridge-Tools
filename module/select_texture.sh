#!/system/bin/sh
# Read only tool preferences, never note contents. Output wave, level, tip mode.
MODDIR=${0%/*}
focus=$(dumpsys window 2>/dev/null | grep 'mCurrentFocus=')
app=other
case "$focus" in
  *' com.zui.notes/'*) app=notes ;;
  *' com.lenovo.office/'*) app=office ;;
  *' com.goodnotesapp/'*) app=goodnotes ;;
esac
# Flipped pen tip always uses the eraser haptic in every app.
if [ "$1" = rubber ]; then echo '35 3 0'; exit 0; fi
if [ "$app" = office ]; then
  mode=$(cat "$MODDIR/office_pen_mode" 2>/dev/null)
  [ "$mode" = off ] && exit 0
  if [ "$mode" = eraser ]; then echo '35 3 0'; exit 0; fi
  case "$mode" in
    fountain) echo '36 5 1' ;;
    marker) echo '33 5 1' ;;
    underline) echo '32 4 1' ;;
    highlight) echo '34 5 1' ;;
    *) echo '36 5 1' ;;
  esac
  exit 0
fi
if [ "$app" = goodnotes ]; then
  # GoodNotes nib palette: distinct pen haptic textures mapped to the same wave set
  # used by ZuiNotes (com.zui.common.utils.HapticUtil).
  mode=$(cat "$MODDIR/goodnotes_pen_mode" 2>/dev/null)
  case "$mode" in
    eraser) echo '35 3 0' ;;
    fountain) echo '36 5 1' ;;
    ball|pen) echo '32 5 1' ;;
    pencil) echo '33 3 1' ;;
    brush) echo '33 5 1' ;;
    highlight) echo '34 5 1' ;;
    *) echo '33 5 1' ;;
  esac
  exit 0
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
    *'$GelPen$'*) echo '32 5 1' ;;
    *'$Pencil$'*) echo '33 5 1' ;;
    *'$Highlighter$'*) echo '34 5 1' ;;
    *'$FountainPen$'*) echo '36 5 1' ;;
    *) echo '32 5 1' ;;
  esac
  exit 0
fi
# System-wide fallback: any other app or system UI gets the standard pen writing haptic.
echo '32 5 1'
