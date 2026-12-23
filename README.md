# Fire TV Normal Bluetooth (`firetv_normal_bt`)

[![Build Magisk Module](https://github.com/No1Alien/firetv_normal_bt/actions/workflows/build.yml/badge.svg)](https://github.com/No1Alien/firetv_normal_bt/actions/workflows/build.yml)

A Magisk module that restores standard Android Bluetooth functionality on a rooted **Fire TV Stick 4K Max 2nd gen (`karat`)** running **Fire OS 8** (Android 11, API 30, tested on `RS8180.3739N`, Magisk 31.1).

## Why This Exists

On Fire OS 8 (`karat`), Amazon ships a full AOSP-based Bluetooth stack (`Bluetooth.apk` + `libbluetooth.so`), including Sony's LDAC encoder (`libldacBT_enc.so`, `libldacBT_abr.so`), **but restricts it in several ways**:

1. **Missing system intents**: Fire OS replaces `com.android.settings` with `DummySettings.apk`, so both `android.bluetooth.devicepicker.action.LAUNCH` and `android.settings.BLUETOOTH_SETTINGS` fail with *unable to resolve Intent*.
2. **Disabled Bluetooth profiles**: `Bluetooth.apk` has `profile_supported_hid_device`, `profile_supported_opp`, `profile_supported_pan`, `profile_supported_a2dp_sink`, and `profile_supported_avrcp_controller` set to `false` in `resources.arsc`, and `config_bluetooth_max_connected_audio_devices` is `1`.
3. **Hostile PC / non-speaker classification**: `ConnectivityControllerService`'s `RemoteDeviceManager.getType()` maps `BluetoothClass` major `0x100` (`COMPUTER`, e.g. a Linux PC) to `CATEGORY_MOBILE` (`12`) alongside `Category 6` (audio), making it awkward or impossible to manage a Linux PC as an A2DP sink from stock Fire TV Settings.

## Features

- Restores **`android.bluetooth.devicepicker.action.LAUNCH`** (handles `NEED_AUTH`, `FILTER_TYPE` including `COMPUTER` for audio devices, `LAUNCH_PACKAGE`/`DEVICE_PICKER_LAUNCH_CLASS` → `DEVICE_SELECTED` broadcast, and `RESULT_OK`).
- Restores **`android.settings.BLUETOOTH_SETTINGS`** and adds a TV-launcher app (**Bluetooth Manager**).
- Lists **all** paired and discovered devices (BR/EDR, Dual, and LE) with **no** device-class filtering, showing class (`Computer`, `Audio/Video`, `Peripheral`, etc.), transport type, and UUID badges (`[A2DP-Sink]`, `[HID]`, etc.).
- Live **A2DP codec display** in both the top status bar, each connected device row, and `bt-tool status` (updates live on `CODEC_CONFIG_CHANGED`).
- **LDAC quality toggle** between **Best Effort (`ABR`)**, **Best Quality (`990 kbps`)**, **Balanced (`660 kbps`)**, and **Stable (`330 kbps`)** from:
  - the top **`LDAC: ABR` / `LDAC: 990`** quick-toggle button in **Bluetooth Manager**,
  - the per-device **`LDAC Quality Mode...`** dialog, or
  - `bt-tool ldac [abr|best|660|330|toggle] [MAC]`.
- Enables extra safe profiles via static RRO overlay (`BtProfilesOverlay.apk`): `HID Device`, `OPP`, and `PAN` (keeping `A2DP Source`, `AVRCP Target`, `GATT`, and `HID Host` enabled).
- Raises `persist.bluetooth.maxconnectedaudiodevices` to `2` (and keeps `persist.amzn.wha.bt_disable=false`).
- Adds `/system/bin/bt-tool` CLI helper (usable from plain `adb shell`, no `su` required).

## Repository Layout

```text
.
├── build.sh                                   # Reproducible build & packaging script
├── module/                                    # Magisk module payload
│   ├── module.prop
│   ├── customize.sh
│   ├── service.sh                             # Boot-time permissions & component state
│   ├── system.prop                            # maxconnectedaudiodevices=2, wha.bt_disable=false
│   ├── META-INF/com/google/android/
│   │   ├── update-binary
│   │   └── updater-script
│   └── system/
│       ├── bin/bt-tool                        # CLI wrapper for BtControlReceiver & UI intents
│       ├── etc/permissions/privapp-permissions-btnormalsettings.xml
│       ├── etc/sysconfig/hiddenapi-package-btnormalsettings.xml
│       ├── priv-app/BtNormalSettings/         # (generated APK, gitignored)
│       └── product/overlay/BtProfilesOverlay/ # (generated APK, gitignored)
└── src/
    ├── overlay/                               # Static RRO overlay targeting com.android.bluetooth
    │   ├── AndroidManifest.xml
    │   └── res/values/bools.xml
    ├── app/                                   # Zero-dependency Java app (API 30)
    │   ├── AndroidManifest.xml
    │   ├── res/
    │   └── src/com/local/btnormalsettings/
    │       ├── BluetoothPickerActivity.java   # DevicePicker + Bluetooth Manager UI
    │       ├── BtControlReceiver.java         # Synchronous broadcast backend for bt-tool
    │       └── BtHelper.java                  # Profile/codec/LDAC reflection helpers
    └── stubs/                                 # Minimal compile-time Android API stubs (never bundled)
```

> **Note on `src/stubs/`**: Because no full `android.jar` SDK platform is required, `javac` compiles against minimal stubs under `src/stubs/`, and `d8` dexes **only** `com/local/btnormalsettings/*.class`. No stub classes are included in `classes.dex`.

## Building From Source

### Requirements

- Android SDK `build-tools` (`aapt2`, `d8`, `zipalign`, `apksigner`) — auto-detected from `/opt/android-sdk/build-tools/` or `PATH`, or set `BUILD_TOOLS=/path/to/build-tools/<ver>`.
- JDK (`javac`, `keytool`), `zip`, and `adb` (or set `FRAMEWORK_RES=/path/to/framework-res.apk`).

### Build

```bash
chmod +x build.sh
# Auto-pulls /system/framework/framework-res.apk via adb:
ADB_SERIAL=<firetv-ip>:5555 ./build.sh

# Or supply a local framework-res.apk:
FRAMEWORK_RES=/path/to/framework-res.apk ./build.sh
```

Output: `firetv_normal_bt-v<version>.zip` (built with a local signing keystore at `build/keys/release.jks`, generated automatically if missing and gitignored).

### GitHub Actions CI/CD

Every push/PR to `main` runs [`.github/workflows/build.yml`](.github/workflows/build.yml) to validate shell scripts, compile and sign both APKs against Android API 30 (`android.jar`), verify signatures with `apksigner`, generate a SHA-256 checksum, and upload `firetv_normal_bt-v*.zip` as a workflow artifact.

Pushing a version tag (e.g. `git tag v1.6.0 && git push origin v1.6.0`) automatically publishes a GitHub Release with the zip and checksum attached.

Optional repository secrets for persistent signing across releases:
- `KEYSTORE_BASE64`: base64-encoded JKS keystore (`base64 -w0 release.jks`)
- `KEY_ALIAS`: key alias (default: `btmod`)
- `KEY_PASS`: keystore/key password (default: `android`)

If unset, CI generates an ephemeral keystore per build.

## Installation

```bash
adb push firetv_normal_bt-v1.6.0.zip /data/local/tmp/
adb shell "su -c 'magisk --install-module /data/local/tmp/firetv_normal_bt-v1.6.0.zip && rm -f /data/local/tmp/firetv_normal_bt-v1.6.0.zip'"
adb reboot
```

Verify after reboot:

```bash
adb shell "cmd overlay list com.android.bluetooth"
adb shell "cmd package query-activities -a android.bluetooth.devicepicker.action.LAUNCH"
adb shell "cmd package query-activities -a android.settings.BLUETOOTH_SETTINGS"
adb shell "bt-tool status"
```

## `bt-tool` CLI Reference

Runs from plain `adb shell` (protected by `android.permission.DUMP`, which `com.android.shell` holds):

| Command | Description |
| --- | --- |
| `bt-tool status` | Adapter state, active A2DP device, active codec/LDAC mode, and paired devices |
| `bt-tool ui` | Open **Bluetooth Manager** (`android.settings.BLUETOOTH_SETTINGS`) |
| `bt-tool picker` | Open **Device Picker** (`android.bluetooth.devicepicker.action.LAUNCH`) |
| `bt-tool scan` / `stop-scan` | Start/stop discovery (note: Android 11 requires foreground app for location-gated scans; prefer scanning from the UI) |
| `bt-tool pair <MAC>` / `unpair <MAC>` | Bond / remove bond |
| `bt-tool connect <MAC>` / `disconnect <MAC>` | Connect / disconnect A2DP audio output (Fire TV → speaker / Linux PC) |
| `bt-tool active <MAC>` | Set active A2DP output device |
| `bt-tool sink-connect <MAC>` / `sink-disconnect <MAC>` | Connect / disconnect A2DP Sink (only if `A2dpSinkService` is enabled) |
| `bt-tool hid-connect <MAC>` / `hid-disconnect <MAC>` | Connect / disconnect HID device |
| `bt-tool discoverable [on\|120\|off\|none]` | Set adapter visibility (`on` = always) |
| `bt-tool ldac [abr\|best\|660\|330\|toggle] [MAC]` | Switch or toggle LDAC quality mode (defaults to active A2DP device) |
| `bt-tool rename <NAME>` | Rename Bluetooth adapter |

## Design Notes & Findings

### Why `A2dpSinkService` and `AvrcpControllerService` Are Disabled

Enabling `profile_supported_a2dp_sink` simultaneously with `profile_supported_a2dp` causes a dual-role collision inside Fire OS 8's `libbluetooth.so` (`btif_av.cc`) when connecting to a dual-role Linux PC (BlueZ + PipeWire):

- `BtifAvSink::FindOrCreatePeer` hijacks `bta_handle=0x41` on `STR_OPEN_OK`.
- `BtifAvSource::SetActivePeer` fails with `Error setting <mac> as active Source peer`.
- `BTAudioHalDeviceProxy` never starts `A2DP_SOFTWARE_ENCODING_DATAPATH`, causing `AudioPolicyManager` to fail with `error=1` and leaving `STREAM_MUSIC` stuck on `hdmi`.

Keeping `A2dpSinkService` and `AvrcpControllerService` disabled (and omitting `com.amazon.device.a2dp_sink.enabled`) makes A2DP Source connections to Linux PCs rock-solid and removes the unwanted "Mobile Devices" entry from stock Fire TV Settings.

### Codec Comparison (Fire TV `karat` → Linux PipeWire)

Measured live between a Fire TV (`karat`) and a Linux host (PipeWire 1.6.12; both hosts on 5 GHz Wi-Fi so 2.4 GHz Wi-Fi wasn't interfering with Bluetooth):

| Codec | Frame Interval | Reported Delay | Bitrate / Notes |
| --- | --- | --- | --- |
| **LDAC** (recommended) | 20 ms | **64.0 ms** | **660–990 kbps** (`96 kHz / 32-bit`), 0 drops, native Sony encoder (`libldacBT_enc.so`) |
| **AAC** | 23 ms | 255.6 ms | Higher latency & buffering; occasional stutter burst right after boot/connect |
| **SBC** | 20 ms | — | Universal fallback |

> **Linux LDAC Sink Note:** LDAC decoding *is* available on Linux and works great with Fire TV (`karat`), as shown above — however, most distro `libldac` packages only ship the **encoder** by default, so PipeWire won't act as an LDAC sink out of the box. You will need to research and build/install an LDAC decoder for your own OS/distro (or ask an AI agent to build and configure it for your setup).

### Why `aptX` / `aptX HD` Encoders Are Not Included

`libbluetooth.so` on `karat` contains `dlopen` hooks for `libaptX_encoder.so` and `libaptXHD_encoder.so`, but neither library is shipped on the device. Both were tested using open-source ARMv7VE builds (`notmyst33d/libaptX`, compiled with native hardware `sdiv` and zero external dependencies):

- **`aptX HD`** (`PCM_24_BIT_PACKED`, `format=6`) triggers a `SIGABRT` inside Fire OS's `AudioFlinger::PlaybackThread::threadLoop_write()`.
- **`aptX`** (`PCM_16_BIT`, 48 kHz) negotiated with PipeWire without crashing `audioserver`, but broke YouTube video playback on the Fire TV.

Both libraries were therefore removed in `v1.4.0`.

### Required Android 11 System Configs

- `ro.control_privapp_permissions=enforce` is enabled on Fire OS 8. `BtNormalSettings` requests `android.permission.BLUETOOTH_PRIVILEGED`, which is explicitly allowlisted in `privapp-permissions-btnormalsettings.xml` (removing this will bootloop).
- Hidden API enforcement (`HiddenApiEnforcementPolicy=2`) blocks reflection on privileged Bluetooth methods (e.g. `BluetoothCodecConfig`, `setCodecConfigPreference`, `BluetoothA2dpSink.connect`). `hiddenapi-package-btnormalsettings.xml` exempts `com.local.btnormalsettings`.

## Troubleshooting

- **Pairing fails with `HCI_ERR_AUTH_FAILURE (0x05)`**: Remove the stale pairing on Linux (`bluetoothctl remove <firetv-bt-mac>`) and pair again from **Bluetooth Manager**.
- **Stock Fire TV Settings still shows a PC under Mobile Devices**: `ConnectivityControllerService` hardcodes `BluetoothClass` major `0x100` (`COMPUTER`) as `Category 12`. Use **Bluetooth Manager** (`android.settings.BLUETOOTH_SETTINGS`) / `bt-tool`, or set BlueZ `Class = 0x240414` in `/etc/bluetooth/main.conf` on Linux to advertise as an Audio/Video Loudspeaker.
- **`bt-tool scan` returns `false`**: Android 11 restricts location-gated BT discovery from background broadcast receivers (`COARSE_LOCATION: foreground`). Trigger scanning from the **Bluetooth Manager** / **Device Picker** UI.
- **Boot log**: Check `/data/adb/modules/firetv_normal_bt/bt_boot.log` after reboot.

## Changelog

- **v1.6.0**: Added LDAC quality toggle (`ABR` / `990` / `660` / `330 kbps`) in header button, per-device menu, and `bt-tool ldac`.
- **v1.5.0**: Added live A2DP codec display (header, device rows, `bt-tool status`, `CODEC_CONFIG_CHANGED` listener).
- **v1.4.0**: Reverted experimental `aptX` / `aptX HD` encoders after YouTube playback broke on `aptX` and `AudioFlinger` aborted on `aptX HD`.
- **v1.3.1 / v1.3.0 / v1.2.x**: Experimental ARMv7 / ARMv7VE `aptX` & `aptX HD` encoder tests (later reverted).
- **v1.1.0**: Disabled `A2dpSinkService`/`AvrcpControllerService` and removed `com.amazon.device.a2dp_sink.enabled` (fixes dual-role `BtifAvSink` collision and Mobile Device UI); added `hiddenapi` whitelist and clearer A2DP direction labels.
- **v1.0.0**: Initial release with RRO profile overlay, `BtNormalSettings` (`DevicePicker` + `Bluetooth Manager`), `bt-tool`, and `maxConnectedAudioDevices=2`.
