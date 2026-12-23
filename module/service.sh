#!/system/bin/sh
MODDIR=${0%/*}
LOG="$MODDIR/bt_boot.log"

{
  echo "=== firetv_normal_bt service.sh start $(date) ==="

  while [ "$(getprop sys.boot_completed)" != "1" ]; do
    sleep 2
  done

  # Wait until package & overlay services are fully ready
  i=0
  while [ $i -lt 30 ]; do
    if cmd package path android >/dev/null 2>&1 && cmd overlay list com.android.bluetooth >/dev/null 2>&1; then
      break
    fi
    i=$((i + 1))
    sleep 2
  done

  # Ensure Bluetooth profiles are not globally disabled
  CUR_DISABLED=$(settings get global bluetooth_disabled_profiles 2>/dev/null)
  if [ "$CUR_DISABLED" != "0" ] && [ -n "$CUR_DISABLED" ]; then
    settings put global bluetooth_disabled_profiles 0
    echo "Reset bluetooth_disabled_profiles from $CUR_DISABLED to 0"
  fi

  # Grant runtime location permissions to BtNormalSettings so classic BT discovery works
  if pm path com.local.btnormalsettings >/dev/null 2>&1; then
    pm grant com.local.btnormalsettings android.permission.ACCESS_FINE_LOCATION 2>&1
    pm grant com.local.btnormalsettings android.permission.ACCESS_COARSE_LOCATION 2>&1
    echo "Granted location permissions to com.local.btnormalsettings"
  else
    echo "WARN: com.local.btnormalsettings not registered"
  fi

  # Ensure safe extra profiles are enabled and A2DP Sink stays disabled
  # (A2DP Sink causes BtifAvSink/BtifAvSource collision on dual-role Linux PCs)
  if cmd overlay list com.android.bluetooth 2>/dev/null | grep -q "com.local.btprofiles.overlay"; then
    for comp in \
      com.android.bluetooth/.hid.HidDeviceService \
      com.android.bluetooth/.opp.BluetoothOppService \
      com.android.bluetooth/.opp.BluetoothOppReceiver \
      com.android.bluetooth/.pan.PanService; do
      pm enable "$comp" >/dev/null 2>&1 || true
    done
    for comp in \
      com.android.bluetooth/.a2dpsink.A2dpSinkService \
      com.android.bluetooth/.avrcpcontroller.AvrcpControllerService \
      com.android.bluetooth/.avrcpcontroller.BluetoothMediaBrowserService; do
      pm disable "$comp" >/dev/null 2>&1 || true
    done
    echo "Configured Bluetooth profile components in PackageManager"
  else
    echo "WARN: com.local.btprofiles.overlay not listed in cmd overlay list"
  fi

  echo "Overlay status:"
  cmd overlay list com.android.bluetooth 2>&1
  echo "=== firetv_normal_bt service.sh done $(date) ==="
} > "$LOG" 2>&1
