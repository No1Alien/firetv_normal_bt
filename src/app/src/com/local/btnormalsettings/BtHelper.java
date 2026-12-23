package com.local.btnormalsettings;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.os.ParcelUuid;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class BtHelper {
    public static final String TAG = "BtNormalSettings";

    public static final String ACTION_LAUNCH_PICKER = "android.bluetooth.devicepicker.action.LAUNCH";
    public static final String ACTION_DEVICE_SELECTED = "android.bluetooth.devicepicker.action.DEVICE_SELECTED";
    public static final String EXTRA_NEED_AUTH = "android.bluetooth.devicepicker.extra.NEED_AUTH";
    public static final String EXTRA_FILTER_TYPE = "android.bluetooth.devicepicker.extra.FILTER_TYPE";
    public static final String EXTRA_LAUNCH_PACKAGE = "android.bluetooth.devicepicker.extra.LAUNCH_PACKAGE";
    public static final String EXTRA_LAUNCH_CLASS = "android.bluetooth.devicepicker.extra.DEVICE_PICKER_LAUNCH_CLASS";

    public static final int FILTER_TYPE_ALL = 0;
    public static final int FILTER_TYPE_AUDIO = 1;
    public static final int FILTER_TYPE_TRANSFER = 2;
    public static final int FILTER_TYPE_PANU = 3;
    public static final int FILTER_TYPE_NAP = 4;

    public static final String UUID_A2DP_SOURCE = "0000110a-0000-1000-8000-00805f9b34fb";
    public static final String UUID_A2DP_SINK   = "0000110b-0000-1000-8000-00805f9b34fb";
    public static final String UUID_AVRCP_TGT   = "0000110c-0000-1000-8000-00805f9b34fb";
    public static final String UUID_AVRCP_CT    = "0000110e-0000-1000-8000-00805f9b34fb";
    public static final String UUID_HSP         = "00001108-0000-1000-8000-00805f9b34fb";
    public static final String UUID_HFP         = "0000111e-0000-1000-8000-00805f9b34fb";
    public static final String UUID_HID         = "00001124-0000-1000-8000-00805f9b34fb";
    public static final String UUID_HOGP        = "00001812-0000-1000-8000-00805f9b34fb";
    public static final String UUID_OBEX_OPP    = "00001105-0000-1000-8000-00805f9b34fb";
    public static final String UUID_PANU        = "00001115-0000-1000-8000-00805f9b34fb";
    public static final String UUID_NAP         = "00001116-0000-1000-8000-00805f9b34fb";

    private BtHelper() {}

    public static String deviceLabel(BluetoothDevice dev) {
        String name = safeName(dev);
        String addr = dev.getAddress();
        if (name == null || name.isEmpty()) {
            return addr;
        }
        return name + " (" + addr + ")";
    }

    public static String safeName(BluetoothDevice dev) {
        try {
            return dev.getName();
        } catch (Throwable t) {
            return null;
        }
    }

    public static String classLabel(BluetoothDevice dev) {
        try {
            BluetoothClass bc = dev.getBluetoothClass();
            if (bc == null) return "Unknown";
            int major = bc.getMajorDeviceClass();
            if (major == BluetoothClass.Device.Major.COMPUTER) return "Computer";
            if (major == BluetoothClass.Device.Major.PHONE) return "Phone";
            if (major == BluetoothClass.Device.Major.AUDIO_VIDEO) return "Audio/Video";
            if (major == BluetoothClass.Device.Major.PERIPHERAL) return "Peripheral";
            if (major == BluetoothClass.Device.Major.NETWORKING) return "Networking";
            if (major == BluetoothClass.Device.Major.IMAGING) return "Imaging";
            if (major == BluetoothClass.Device.Major.WEARABLE) return "Wearable";
            if (major == BluetoothClass.Device.Major.TOY) return "Toy";
            if (major == BluetoothClass.Device.Major.HEALTH) return "Health";
            return "Class 0x" + Integer.toHexString(bc.getDeviceClass());
        } catch (Throwable t) {
            return "Unknown";
        }
    }

    public static String typeLabel(BluetoothDevice dev) {
        try {
            int t = dev.getType();
            if (t == BluetoothDevice.DEVICE_TYPE_CLASSIC) return "BR/EDR";
            if (t == BluetoothDevice.DEVICE_TYPE_LE) return "LE";
            if (t == BluetoothDevice.DEVICE_TYPE_DUAL) return "Dual";
        } catch (Throwable ignored) {}
        return "?";
    }

    public static String uuidBadges(BluetoothDevice dev) {
        List<String> badges = new ArrayList<String>();
        try {
            ParcelUuid[] uuids = dev.getUuids();
            if (uuids != null) {
                for (ParcelUuid pu : uuids) {
                    if (pu == null) continue;
                    UUID u = pu.getUuid();
                    if (u == null) continue;
                    String s = u.toString().toLowerCase();
                    if (s.equals(UUID_A2DP_SINK) && !badges.contains("A2DP-Sink")) badges.add("A2DP-Sink");
                    else if (s.equals(UUID_A2DP_SOURCE) && !badges.contains("A2DP-Src")) badges.add("A2DP-Src");
                    else if ((s.equals(UUID_HID) || s.equals(UUID_HOGP)) && !badges.contains("HID")) badges.add("HID");
                    else if (s.equals(UUID_OBEX_OPP) && !badges.contains("OPP")) badges.add("OPP");
                    else if ((s.equals(UUID_PANU) || s.equals(UUID_NAP)) && !badges.contains("PAN")) badges.add("PAN");
                }
            }
        } catch (Throwable ignored) {}
        if (badges.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < badges.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(badges.get(i));
        }
        return "[" + sb.toString() + "]";
    }

    public static boolean hasUuid(BluetoothDevice dev, String targetUuid) {
        try {
            ParcelUuid[] uuids = dev.getUuids();
            if (uuids == null) return false;
            String want = targetUuid.toLowerCase();
            for (ParcelUuid pu : uuids) {
                if (pu != null && pu.getUuid() != null && pu.getUuid().toString().toLowerCase().equals(want)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static boolean matchesFilter(BluetoothDevice dev, int filterType) {
        if (filterType == FILTER_TYPE_ALL) return true;
        BluetoothClass bc = null;
        try { bc = dev.getBluetoothClass(); } catch (Throwable ignored) {}
        if (filterType == FILTER_TYPE_AUDIO) {
            if (hasUuid(dev, UUID_A2DP_SINK) || hasUuid(dev, UUID_A2DP_SOURCE)
                    || hasUuid(dev, UUID_HFP) || hasUuid(dev, UUID_HSP)) {
                return true;
            }
            if (bc != null) {
                int major = bc.getMajorDeviceClass();
                // Always include AUDIO_VIDEO AND COMPUTER (Linux PC A2DP sinks!)
                if (major == BluetoothClass.Device.Major.AUDIO_VIDEO
                        || major == BluetoothClass.Device.Major.COMPUTER) {
                    return true;
                }
            }
            return false;
        }
        if (filterType == FILTER_TYPE_TRANSFER) {
            return hasUuid(dev, UUID_OBEX_OPP)
                    || (bc != null && bc.getMajorDeviceClass() == BluetoothClass.Device.Major.COMPUTER)
                    || (bc != null && bc.getMajorDeviceClass() == BluetoothClass.Device.Major.PHONE);
        }
        if (filterType == FILTER_TYPE_PANU) {
            return hasUuid(dev, UUID_PANU);
        }
        if (filterType == FILTER_TYPE_NAP) {
            return hasUuid(dev, UUID_NAP);
        }
        return true;
    }

    public static boolean setConnectionPolicy(BluetoothProfile proxy, BluetoothDevice dev, int policy) {
        if (proxy == null || dev == null) return false;
        try {
            Method m = proxy.getClass().getMethod("setConnectionPolicy", BluetoothDevice.class, int.class);
            Object res = m.invoke(proxy, dev, policy);
            return Boolean.TRUE.equals(res);
        } catch (Throwable t) {
            Log.w(TAG, "setConnectionPolicy failed: " + t);
            return false;
        }
    }

    public static boolean connectProfile(BluetoothProfile proxy, BluetoothDevice dev) {
        if (proxy == null || dev == null) return false;
        setConnectionPolicy(proxy, dev, BluetoothProfile.CONNECTION_POLICY_ALLOWED);
        try {
            Method m = proxy.getClass().getMethod("connect", BluetoothDevice.class);
            Object res = m.invoke(proxy, dev);
            return Boolean.TRUE.equals(res);
        } catch (Throwable t) {
            Log.e(TAG, "connect failed: " + t);
            return false;
        }
    }

    public static boolean disconnectProfile(BluetoothProfile proxy, BluetoothDevice dev) {
        if (proxy == null || dev == null) return false;
        try {
            Method m = proxy.getClass().getMethod("disconnect", BluetoothDevice.class);
            Object res = m.invoke(proxy, dev);
            return Boolean.TRUE.equals(res);
        } catch (Throwable t) {
            Log.e(TAG, "disconnect failed: " + t);
            return false;
        }
    }

    public static boolean setActiveA2dpDevice(BluetoothProfile a2dpProxy, BluetoothDevice dev) {
        if (a2dpProxy == null) return false;
        try {
            Method m = a2dpProxy.getClass().getMethod("setActiveDevice", BluetoothDevice.class);
            Object res = m.invoke(a2dpProxy, dev);
            return Boolean.TRUE.equals(res);
        } catch (Throwable t) {
            Log.w(TAG, "setActiveDevice failed: " + t);
            return false;
        }
    }

    public static BluetoothDevice getActiveA2dpDevice(BluetoothProfile a2dpProxy) {
        if (a2dpProxy == null) return null;
        try {
            Method m = a2dpProxy.getClass().getMethod("getActiveDevice");
            Object res = m.invoke(a2dpProxy);
            if (res instanceof BluetoothDevice) return (BluetoothDevice) res;
        } catch (Throwable ignored) {}
        return null;
    }

    public static final long LDAC_QUALITY_HQ  = 1000L; // 990 / 909 kbps (Best Quality)
    public static final long LDAC_QUALITY_SQ  = 1001L; // 660 / 606 kbps (Balanced)
    public static final long LDAC_QUALITY_MQ  = 1002L; // 330 / 303 kbps (Stable)
    public static final long LDAC_QUALITY_ABR = 1003L; // Adaptive Bit Rate (Best Effort)
    public static final int CODEC_TYPE_LDAC = 4;
    public static final int CODEC_PRIORITY_HIGHEST = 1000000;

    public static String getCodecSummary(BluetoothProfile a2dpProxy, BluetoothDevice dev) {
        if (a2dpProxy == null || dev == null) return "";
        try {
            Method mStatus = a2dpProxy.getClass().getMethod("getCodecStatus", BluetoothDevice.class);
            Object status = mStatus.invoke(a2dpProxy, dev);
            if (status == null) return "";
            Method mCfg = status.getClass().getMethod("getCodecConfig");
            Object cfg = mCfg.invoke(status);
            if (cfg == null) return "";

            String name = invokeString(cfg, "getCodecName");
            int sr = invokeInt(cfg, "getSampleRate", 0);
            int bps = invokeInt(cfg, "getBitsPerSample", 0);
            int ch = invokeInt(cfg, "getChannelMode", 0);
            long spec1 = invokeLong(cfg, "getCodecSpecific1", 0L);

            StringBuilder sb = new StringBuilder();
            sb.append((name != null && !name.isEmpty()) ? name : "A2DP");
            String srStr = sampleRateLabel(sr);
            if (!srStr.isEmpty()) sb.append(" ").append(srStr);
            String bpsStr = bitsPerSampleLabel(bps);
            if (!bpsStr.isEmpty()) sb.append(" ").append(bpsStr);
            String chStr = channelModeLabel(ch);
            if (!chStr.isEmpty()) sb.append(" ").append(chStr);
            if ("LDAC".equalsIgnoreCase(name)) {
                String q = ldacQualityLabel(spec1);
                if (!q.isEmpty()) sb.append(" ").append(q);
            }
            return sb.toString();
        } catch (Throwable t) {
            Log.w(TAG, "getCodecSummary failed: " + t);
            return "";
        }
    }

    public static boolean isLdacActive(BluetoothProfile a2dpProxy, BluetoothDevice dev) {
        if (a2dpProxy == null || dev == null) return false;
        Object cfg = getCurrentCodecConfig(a2dpProxy, dev);
        if (cfg == null) return false;
        int type = invokeInt(cfg, "getCodecType", -1);
        String name = invokeString(cfg, "getCodecName");
        return type == CODEC_TYPE_LDAC || "LDAC".equalsIgnoreCase(name);
    }

    public static long getLdacQuality(BluetoothProfile a2dpProxy, BluetoothDevice dev) {
        Object cfg = getCurrentCodecConfig(a2dpProxy, dev);
        if (cfg == null) return LDAC_QUALITY_ABR;
        long spec1 = invokeLong(cfg, "getCodecSpecific1", 0L);
        if (spec1 == 0L) return LDAC_QUALITY_ABR;
        return spec1;
    }

    public static String setLdacQuality(BluetoothProfile a2dpProxy, BluetoothDevice dev, long qualityMode) {
        if (a2dpProxy == null || dev == null) return "ERROR: A2DP proxy or device is null";
        try {
            Object cfg = getCurrentCodecConfig(a2dpProxy, dev);
            if (cfg == null) return "ERROR: could not read current codec config";

            int sampleRate = invokeInt(cfg, "getSampleRate", 0x08);
            int bitsPerSample = invokeInt(cfg, "getBitsPerSample", 0x04);
            int channelMode = invokeInt(cfg, "getChannelMode", 0x02);
            if (sampleRate == 0) sampleRate = 0x08;
            if (bitsPerSample == 0) bitsPerSample = 0x04;
            if (channelMode == 0) channelMode = 0x02;

            Class<?> cls = Class.forName("android.bluetooth.BluetoothCodecConfig");
            Object newCfg = null;
            try {
                java.lang.reflect.Constructor<?> ctor = cls.getConstructor(
                        int.class, int.class, int.class, int.class, int.class,
                        long.class, long.class, long.class, long.class);
                newCfg = ctor.newInstance(
                        CODEC_TYPE_LDAC, CODEC_PRIORITY_HIGHEST,
                        sampleRate, bitsPerSample, channelMode,
                        qualityMode, 0L, 0L, 0L);
            } catch (NoSuchMethodException e) {
                // Fallback for Android 13+ Builder API if ever present
                Class<?> bCls = Class.forName("android.bluetooth.BluetoothCodecConfig$Builder");
                Object b = bCls.getConstructor().newInstance();
                bCls.getMethod("setCodecType", int.class).invoke(b, CODEC_TYPE_LDAC);
                bCls.getMethod("setCodecPriority", int.class).invoke(b, CODEC_PRIORITY_HIGHEST);
                bCls.getMethod("setSampleRate", int.class).invoke(b, sampleRate);
                bCls.getMethod("setBitsPerSample", int.class).invoke(b, bitsPerSample);
                bCls.getMethod("setChannelMode", int.class).invoke(b, channelMode);
                bCls.getMethod("setCodecSpecific1", long.class).invoke(b, qualityMode);
                newCfg = bCls.getMethod("build").invoke(b);
            }

            Method setPref = a2dpProxy.getClass().getMethod("setCodecConfigPreference", BluetoothDevice.class, cls);
            setPref.invoke(a2dpProxy, dev, newCfg);
            return "OK: LDAC -> " + ldacQualityLabel(qualityMode)
                    + " (" + sampleRateLabel(sampleRate) + " " + bitsPerSampleLabel(bitsPerSample) + " " + channelModeLabel(channelMode) + ")";
        } catch (Throwable t) {
            Log.e(TAG, "setLdacQuality failed", t);
            return "ERROR: " + t;
        }
    }

    private static Object getCurrentCodecConfig(BluetoothProfile a2dpProxy, BluetoothDevice dev) {
        if (a2dpProxy == null || dev == null) return null;
        try {
            Method mStatus = a2dpProxy.getClass().getMethod("getCodecStatus", BluetoothDevice.class);
            Object status = mStatus.invoke(a2dpProxy, dev);
            if (status == null) return null;
            Method mCfg = status.getClass().getMethod("getCodecConfig");
            return mCfg.invoke(status);
        } catch (Throwable t) {
            Log.w(TAG, "getCurrentCodecConfig failed: " + t);
            return null;
        }
    }

    public static String ldacQualityLabel(long spec1) {
        if (spec1 == LDAC_QUALITY_HQ) return "990kbps (Best Quality)";
        if (spec1 == LDAC_QUALITY_SQ) return "660kbps (Balanced)";
        if (spec1 == LDAC_QUALITY_MQ) return "330kbps (Stable)";
        if (spec1 == LDAC_QUALITY_ABR || spec1 == 0L) return "ABR (Best Effort)";
        return "";
    }

    public static String ldacQualityShort(long spec1) {
        if (spec1 == LDAC_QUALITY_HQ) return "990";
        if (spec1 == LDAC_QUALITY_SQ) return "660";
        if (spec1 == LDAC_QUALITY_MQ) return "330";
        return "ABR";
    }

    private static String invokeString(Object obj, String method) {
        try {
            Object res = obj.getClass().getMethod(method).invoke(obj);
            return (res instanceof String) ? (String) res : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int invokeInt(Object obj, String method, int def) {
        try {
            Object res = obj.getClass().getMethod(method).invoke(obj);
            return (res instanceof Integer) ? ((Integer) res).intValue() : def;
        } catch (Throwable ignored) {
            return def;
        }
    }

    private static long invokeLong(Object obj, String method, long def) {
        try {
            Object res = obj.getClass().getMethod(method).invoke(obj);
            return (res instanceof Long) ? ((Long) res).longValue() : def;
        } catch (Throwable ignored) {
            return def;
        }
    }

    private static String sampleRateLabel(int mask) {
        if ((mask & 0x08) != 0) return "96kHz";
        if ((mask & 0x04) != 0) return "88.2kHz";
        if ((mask & 0x02) != 0) return "48kHz";
        if ((mask & 0x01) != 0) return "44.1kHz";
        return "";
    }

    private static String bitsPerSampleLabel(int mask) {
        if ((mask & 0x04) != 0) return "32-bit";
        if ((mask & 0x02) != 0) return "24-bit";
        if ((mask & 0x01) != 0) return "16-bit";
        return "";
    }

    private static String channelModeLabel(int mask) {
        if ((mask & 0x02) != 0) return "STEREO";
        if ((mask & 0x01) != 0) return "MONO";
        return "";
    }

    public static boolean setScanMode(BluetoothAdapter adapter, int mode, int durationSec) {
        if (adapter == null) return false;
        try {
            Method m = adapter.getClass().getMethod("setScanMode", int.class, int.class);
            Object res = m.invoke(adapter, mode, durationSec);
            return Boolean.TRUE.equals(res);
        } catch (Throwable t) {
            Log.e(TAG, "setScanMode failed: " + t);
            return false;
        }
    }

    public static String scanModeLabel(int mode) {
        if (mode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE) return "Discoverable";
        if (mode == BluetoothAdapter.SCAN_MODE_CONNECTABLE) return "Connectable";
        if (mode == BluetoothAdapter.SCAN_MODE_NONE) return "Hidden";
        return "Mode " + mode;
    }

    public static String stateLabel(int state) {
        if (state == BluetoothProfile.STATE_CONNECTED) return "Connected";
        if (state == BluetoothProfile.STATE_CONNECTING) return "Connecting";
        if (state == BluetoothProfile.STATE_DISCONNECTING) return "Disconnecting";
        return "Disconnected";
    }
}
