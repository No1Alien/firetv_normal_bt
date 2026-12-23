SKIPUNZIP=0

set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/system/bin/bt-tool" 0 2000 0755
ui_print "- Fire TV Normal Bluetooth installed."
ui_print "- Reboot to activate BT profiles, DevicePicker, and BT Settings."
