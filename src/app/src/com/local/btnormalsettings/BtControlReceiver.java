package com.local.btnormalsettings;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.util.List;
import java.util.Set;

public class BtControlReceiver extends BroadcastReceiver {
    private static final String PREFIX = "com.local.btnormalsettings.";

    @Override
    public void onReceive(final Context context, Intent intent) {
        final String action = intent.getAction();
        if (action == null) return;

        final BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            setResult(-1, "ERROR: no BluetoothAdapter", null);
            return;
        }

        if ((PREFIX + "ACTION_PAIR").equals(action)) {
            BluetoothDevice dev = resolveDevice(adapter, intent);
            if (dev == null) { setResult(-1, "ERROR: invalid mac", null); return; }
            boolean ok = dev.createBond();
            setResult(ok ? 0 : -1, "pair " + dev.getAddress() + " -> " + ok, null);
            return;
        }
        if ((PREFIX + "ACTION_UNPAIR").equals(action)) {
            BluetoothDevice dev = resolveDevice(adapter, intent);
            if (dev == null) { setResult(-1, "ERROR: invalid mac", null); return; }
            boolean ok = dev.removeBond();
            setResult(ok ? 0 : -1, "unpair " + dev.getAddress() + " -> " + ok, null);
            return;
        }
        if ((PREFIX + "ACTION_SET_SCAN_MODE").equals(action)) {
            int mode = intent.getIntExtra("mode", BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE);
            int dur = intent.getIntExtra("duration", 0);
            boolean ok = BtHelper.setScanMode(adapter, mode, dur);
            setResult(ok ? 0 : -1, "scan_mode=" + mode + " dur=" + dur + " -> " + ok, null);
            return;
        }
        if ((PREFIX + "ACTION_SET_NAME").equals(action)) {
            String name = intent.getStringExtra("name");
            if (name == null || name.isEmpty()) { setResult(-1, "ERROR: missing name", null); return; }
            boolean ok = adapter.setName(name);
            setResult(ok ? 0 : -1, "name=" + name + " -> " + ok, null);
            return;
        }
        if ((PREFIX + "ACTION_DISCOVER").equals(action)) {
            boolean stop = intent.getBooleanExtra("stop", false);
            boolean ok = stop ? adapter.cancelDiscovery() : adapter.startDiscovery();
            setResult(ok ? 0 : -1, (stop ? "stop_discovery" : "start_discovery") + " -> " + ok, null);
            return;
        }

        final int profile;
        if (action.endsWith("ACTION_CONNECT_A2DP_SINK") || action.endsWith("ACTION_DISCONNECT_A2DP_SINK")) {
            profile = BluetoothProfile.A2DP_SINK;
        } else if (action.endsWith("ACTION_CONNECT_HID") || action.endsWith("ACTION_DISCONNECT_HID")) {
            profile = BluetoothProfile.HID_HOST;
        } else {
            profile = BluetoothProfile.A2DP;
        }

        final boolean isStatus = (PREFIX + "ACTION_STATUS").equals(action);
        final boolean isSetLdac = (PREFIX + "ACTION_SET_LDAC_MODE").equals(action);
        final BluetoothDevice target = (isStatus || isSetLdac) ? null : resolveDevice(adapter, intent);
        if (!isStatus && !isSetLdac && target == null) {
            setResult(-1, "ERROR: invalid mac", null);
            return;
        }
        final String optMac = intent.getStringExtra("mac");
        final String ldacModeStr = intent.getStringExtra("mode");

        final PendingResult pr = goAsync();
        final boolean[] finished = new boolean[]{false};
        boolean bound = adapter.getProfileProxy(context.getApplicationContext(), new BluetoothProfile.ServiceListener() {
            @Override
            public void onServiceConnected(int p, BluetoothProfile proxy) {
                if (finished[0]) return;
                finished[0] = true;
                try {
                    String msg;
                    int code = 0;
                    if ((PREFIX + "ACTION_STATUS").equals(action)) {
                        StringBuilder sb = new StringBuilder();
                        sb.append("enabled=").append(adapter.isEnabled());
                        sb.append(" name=").append(adapter.getName());
                        sb.append(" addr=").append(adapter.getAddress());
                        sb.append(" scanMode=").append(BtHelper.scanModeLabel(adapter.getScanMode()));
                        BluetoothDevice active = BtHelper.getActiveA2dpDevice(proxy);
                        sb.append(" activeA2dp=").append(active != null ? active.getAddress() : "none");
                        if (active != null) {
                            String activeCodec = BtHelper.getCodecSummary(proxy, active);
                            if (!activeCodec.isEmpty()) sb.append(" codec=\"").append(activeCodec).append("\"");
                        }
                        List<BluetoothDevice> con = proxy.getConnectedDevices();
                        sb.append(" connectedA2dp=").append(con != null ? con.size() : 0);
                        Set<BluetoothDevice> bonded = adapter.getBondedDevices();
                        if (bonded != null) {
                            for (BluetoothDevice d : bonded) {
                                int st = proxy.getConnectionState(d);
                                sb.append("\n  ").append(d.getAddress())
                                  .append(" [").append(BtHelper.classLabel(d)).append("]")
                                  .append(" a2dp=").append(BtHelper.stateLabel(st));
                                if (st == BluetoothProfile.STATE_CONNECTED) {
                                    String cs = BtHelper.getCodecSummary(proxy, d);
                                    if (!cs.isEmpty()) sb.append(" [").append(cs).append("]");
                                }
                                sb.append(" name=").append(BtHelper.safeName(d));
                            }
                        }
                        msg = sb.toString();
                    } else if (isSetLdac) {
                        BluetoothDevice dev = (optMac != null && !optMac.isEmpty())
                                ? adapter.getRemoteDevice(optMac.toUpperCase())
                                : BtHelper.getActiveA2dpDevice(proxy);
                        if (dev == null) {
                            code = -1;
                            msg = "ERROR: no active A2DP device (pass MAC)";
                        } else if (!BtHelper.isLdacActive(proxy, dev)) {
                            code = -1;
                            msg = "ERROR: device is not using LDAC (" + BtHelper.getCodecSummary(proxy, dev) + ")";
                        } else {
                            long q = parseLdacMode(ldacModeStr, proxy, dev);
                            msg = BtHelper.setLdacQuality(proxy, dev, q);
                            code = msg.startsWith("OK:") ? 0 : -1;
                        }
                    } else if (action.endsWith("ACTION_SET_ACTIVE_A2DP")) {
                        boolean ok = BtHelper.setActiveA2dpDevice(proxy, target);
                        code = ok ? 0 : -1;
                        msg = "set_active_a2dp " + target.getAddress() + " -> " + ok;
                    } else if (action.contains("DISCONNECT")) {
                        boolean ok = BtHelper.disconnectProfile(proxy, target);
                        code = ok ? 0 : -1;
                        msg = "disconnect profile=" + profile + " " + target.getAddress() + " -> " + ok;
                    } else {
                        boolean ok = BtHelper.connectProfile(proxy, target);
                        code = ok ? 0 : -1;
                        msg = "connect profile=" + profile + " " + target.getAddress() + " -> " + ok;
                    }
                    Log.i(BtHelper.TAG, msg);
                    pr.setResultCode(code);
                    pr.setResultData(msg);
                } catch (Throwable t) {
                    Log.e(BtHelper.TAG, "BtControlReceiver error", t);
                    pr.setResultCode(-1);
                    pr.setResultData("ERROR: " + t);
                } finally {
                    try { adapter.closeProfileProxy(profile, proxy); } catch (Throwable ignored) {}
                    pr.finish();
                }
            }

            @Override
            public void onServiceDisconnected(int p) {
                if (finished[0]) return;
                finished[0] = true;
                pr.setResultCode(-1);
                pr.setResultData("ERROR: profile service disconnected: " + p);
                pr.finish();
            }
        }, profile);

        if (!bound) {
            finished[0] = true;
            pr.setResultCode(-1);
            pr.setResultData("ERROR: getProfileProxy failed for profile " + profile);
            pr.finish();
        }
    }

    private long parseLdacMode(String mode, BluetoothProfile a2dpProxy, BluetoothDevice dev) {
        if (mode == null || mode.isEmpty() || "toggle".equalsIgnoreCase(mode)) {
            long cur = BtHelper.getLdacQuality(a2dpProxy, dev);
            return (cur == BtHelper.LDAC_QUALITY_HQ) ? BtHelper.LDAC_QUALITY_ABR : BtHelper.LDAC_QUALITY_HQ;
        }
        String m = mode.toLowerCase();
        if ("best".equals(m) || "hq".equals(m) || "990".equals(m) || "909".equals(m) || "quality".equals(m)) {
            return BtHelper.LDAC_QUALITY_HQ;
        }
        if ("sq".equals(m) || "660".equals(m) || "606".equals(m) || "balanced".equals(m)) {
            return BtHelper.LDAC_QUALITY_SQ;
        }
        if ("mq".equals(m) || "330".equals(m) || "303".equals(m) || "stable".equals(m)) {
            return BtHelper.LDAC_QUALITY_MQ;
        }
        return BtHelper.LDAC_QUALITY_ABR;
    }

    private BluetoothDevice resolveDevice(BluetoothAdapter adapter, Intent intent) {
        String mac = intent.getStringExtra("mac");
        if (mac == null || mac.isEmpty()) return null;
        try {
            return adapter.getRemoteDevice(mac.toUpperCase());
        } catch (Throwable t) {
            return null;
        }
    }
}
