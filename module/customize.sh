#!/system/bin/sh
chmod 0755 "$MODDIR/service.sh" "$MODDIR/post-fs-data.sh" "$MODDIR/boot-completed.sh"   "$MODDIR/palm_rejection.sh" "$MODDIR/select_texture.sh"   "$MODDIR/pen_buttons_daemon.sh" "$MODDIR/fps_daemon.sh"   "$MODDIR/goodnotes_tool_monitor.sh" 2>/dev/null
chmod 0644 "$MODDIR/module.prop" "$MODDIR/screen_state.sh" "$MODDIR/corner.dex" "$MODDIR/inputctl.dex"   "$MODDIR/penhid.dex" "$MODDIR/palm_rejection_enabled" "$MODDIR/sepolicy.rule" 2>/dev/null
if command -v ui_print >/dev/null 2>&1; then
    ui_print "- [Y900 PenBridge v3.12] 手写笔适配 + 120Hz 刷新率合并模块已安装 (作者 7-Shadow)"
fi
