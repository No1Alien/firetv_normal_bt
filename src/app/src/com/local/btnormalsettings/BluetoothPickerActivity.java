package com.local.btnormalsettings;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class BluetoothPickerActivity extends Activity {
    private static final int REQ_LOC_PERM = 1001;
    private static final int ATTR_STATE_FOCUSED = 0x0101009c;
    private static final int ATTR_STATE_PRESSED = 0x010100a7;

    private BluetoothAdapter mAdapter;
    private BluetoothProfile mA2dp;
    private BluetoothProfile mA2dpSink;
    private BluetoothProfile mHidHost;

    private boolean mPickerMode;
    private boolean mNeedAuth;
    private int mFilterType;
    private String mLaunchPackage;
    private String mLaunchClass;
    private BluetoothDevice mPendingPickDevice;
    private BluetoothDevice mPendingConnectA2dpDevice;

    private final Map<String, BluetoothDevice> mDiscovered = new LinkedHashMap<String, BluetoothDevice>();
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private TextView mStatusText;
    private Button mBtToggleBtn;
    private Button mScanBtn;
    private Button mDiscBtn;
    private Button mLdacBtn;
    private LinearLayout mPairedContainer;
    private LinearLayout mDiscoveredContainer;

    private final BluetoothProfile.ServiceListener mProfileListener = new BluetoothProfile.ServiceListener() {
        @Override
        public void onServiceConnected(int profile, BluetoothProfile proxy) {
            if (profile == BluetoothProfile.A2DP) mA2dp = proxy;
            else if (profile == BluetoothProfile.A2DP_SINK) mA2dpSink = proxy;
            else if (profile == BluetoothProfile.HID_HOST) mHidHost = proxy;
            refreshUi();
        }

        @Override
        public void onServiceDisconnected(int profile) {
            if (profile == BluetoothProfile.A2DP) mA2dp = null;
            else if (profile == BluetoothProfile.A2DP_SINK) mA2dpSink = null;
            else if (profile == BluetoothProfile.HID_HOST) mHidHost = null;
            refreshUi();
        }
    };

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action == null) return;

            if (BluetoothDevice.ACTION_FOUND.equals(action)
                    || BluetoothDevice.ACTION_NAME_CHANGED.equals(action)
                    || BluetoothDevice.ACTION_UUID.equals(action)) {
                BluetoothDevice dev = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if (dev != null && dev.getAddress() != null) {
                    if (dev.getBondState() != BluetoothDevice.BOND_BONDED) {
                        mDiscovered.put(dev.getAddress(), dev);
                    }
                    refreshUi();
                }
            } else if (BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(action)) {
                BluetoothDevice dev = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                int bond = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE);
                if (dev != null && bond == BluetoothDevice.BOND_BONDED) {
                    mDiscovered.remove(dev.getAddress());
                    try { dev.fetchUuidsWithSdp(); } catch (Throwable ignored) {}
                    if (mPendingPickDevice != null && mPendingPickDevice.getAddress().equals(dev.getAddress())) {
                        BluetoothDevice picked = mPendingPickDevice;
                        mPendingPickDevice = null;
                        deliverPickedDevice(picked);
                        return;
                    }
                    if (mPendingConnectA2dpDevice != null && mPendingConnectA2dpDevice.getAddress().equals(dev.getAddress())) {
                        final BluetoothDevice target = dev;
                        mPendingConnectA2dpDevice = null;
                        mHandler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                connectA2dp(target);
                            }
                        }, 800L);
                    }
                }
                refreshUi();
            } else if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)
                    || BluetoothAdapter.ACTION_SCAN_MODE_CHANGED.equals(action)
                    || BluetoothAdapter.ACTION_DISCOVERY_STARTED.equals(action)
                    || BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(action)
                    || "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED".equals(action)
                    || "android.bluetooth.a2dp.profile.action.ACTIVE_DEVICE_CHANGED".equals(action)
                    || "android.bluetooth.a2dp.profile.action.CODEC_CONFIG_CHANGED".equals(action)
                    || "android.bluetooth.a2dp-sink.profile.action.CONNECTION_STATE_CHANGED".equals(action)
                    || "android.bluetooth.input.profile.action.CONNECTION_STATE_CHANGED".equals(action)) {
                refreshUi();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mAdapter = BluetoothAdapter.getDefaultAdapter();
        parseIntent(getIntent());
        buildUi();

        if (mAdapter != null) {
            mAdapter.getProfileProxy(this, mProfileListener, BluetoothProfile.A2DP);
            mAdapter.getProfileProxy(this, mProfileListener, BluetoothProfile.A2DP_SINK);
            mAdapter.getProfileProxy(this, mProfileListener, BluetoothProfile.HID_HOST);
        }

        IntentFilter filter = new IntentFilter();
        filter.addAction(BluetoothDevice.ACTION_FOUND);
        filter.addAction(BluetoothDevice.ACTION_NAME_CHANGED);
        filter.addAction(BluetoothDevice.ACTION_UUID);
        filter.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        filter.addAction(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED);
        filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED);
        filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        filter.addAction("android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED");
        filter.addAction("android.bluetooth.a2dp.profile.action.ACTIVE_DEVICE_CHANGED");
        filter.addAction("android.bluetooth.a2dp.profile.action.CODEC_CONFIG_CHANGED");
        filter.addAction("android.bluetooth.a2dp-sink.profile.action.CONNECTION_STATE_CHANGED");
        filter.addAction("android.bluetooth.input.profile.action.CONNECTION_STATE_CHANGED");
        registerReceiver(mReceiver, filter);

        ensureLocationPermission();
        refreshUi();

        if (mPickerMode && mAdapter != null && mAdapter.isEnabled()) {
            startScan();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        parseIntent(intent);
        refreshUi();
    }

    @Override
    protected void onDestroy() {
        mHandler.removeCallbacksAndMessages(null);
        try { unregisterReceiver(mReceiver); } catch (Throwable ignored) {}
        if (mAdapter != null) {
            try { if (mAdapter.isDiscovering()) mAdapter.cancelDiscovery(); } catch (Throwable ignored) {}
            if (mA2dp != null) mAdapter.closeProfileProxy(BluetoothProfile.A2DP, mA2dp);
            if (mA2dpSink != null) mAdapter.closeProfileProxy(BluetoothProfile.A2DP_SINK, mA2dpSink);
            if (mHidHost != null) mAdapter.closeProfileProxy(BluetoothProfile.HID_HOST, mHidHost);
        }
        super.onDestroy();
    }

    private void parseIntent(Intent intent) {
        mPickerMode = false;
        mNeedAuth = false;
        mFilterType = BtHelper.FILTER_TYPE_ALL;
        mLaunchPackage = null;
        mLaunchClass = null;
        if (intent == null) return;
        String action = intent.getAction();
        if (BtHelper.ACTION_LAUNCH_PICKER.equals(action)) {
            mNeedAuth = intent.getBooleanExtra(BtHelper.EXTRA_NEED_AUTH, false);
            mFilterType = intent.getIntExtra(BtHelper.EXTRA_FILTER_TYPE, BtHelper.FILTER_TYPE_ALL);
            mLaunchPackage = intent.getStringExtra(BtHelper.EXTRA_LAUNCH_PACKAGE);
            mLaunchClass = intent.getStringExtra(BtHelper.EXTRA_LAUNCH_CLASS);
            mPickerMode = (mLaunchPackage != null && mLaunchClass != null)
                    || intent.getBooleanExtra("picker_mode", false);
        }
    }

    private void ensureLocationPermission() {
        if (checkSelfPermission("android.permission.ACCESS_FINE_LOCATION") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.ACCESS_COARSE_LOCATION"
            }, REQ_LOC_PERM);
        }
    }

    private StateListDrawable makeCardBg(int normalColor, int focusColor) {
        StateListDrawable sld = new StateListDrawable();
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(focusColor);
        focused.setCornerRadius(10f);
        focused.setStroke(3, Color.parseColor("#64B5F6"));
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(normalColor);
        normal.setCornerRadius(10f);
        normal.setStroke(1, Color.parseColor("#2E3A4A"));
        sld.addState(new int[]{ATTR_STATE_PRESSED}, focused);
        sld.addState(new int[]{ATTR_STATE_FOCUSED}, focused);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    private Button makeActionButton(String text, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(14f);
        b.setPadding(24, 12, 24, 12);
        b.setFocusable(true);
        b.setClickable(true);
        b.setBackground(makeCardBg(Color.parseColor("#1E293B"), Color.parseColor("#1D4ED8")));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 14, 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(listener);
        return b;
    }

    private TextView makeSectionHeader(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(Color.parseColor("#93C5FD"));
        tv.setTextSize(15f);
        tv.setPadding(4, 22, 4, 10);
        return tv;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0B1120"));
        root.setPadding(48, 32, 48, 28);

        TextView title = new TextView(this);
        title.setText(mPickerMode ? "Bluetooth Device Picker" : "Bluetooth Manager");
        title.setTextColor(Color.WHITE);
        title.setTextSize(26f);
        root.addView(title);

        mStatusText = new TextView(this);
        mStatusText.setTextColor(Color.parseColor("#CBD5E1"));
        mStatusText.setTextSize(13f);
        mStatusText.setPadding(0, 6, 0, 18);
        root.addView(mStatusText);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        mBtToggleBtn = makeActionButton("Bluetooth", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mAdapter == null) return;
                if (mAdapter.isEnabled()) mAdapter.disable();
                else mAdapter.enable();
            }
        });
        bar.addView(mBtToggleBtn);

        mScanBtn = makeActionButton("Scan", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mAdapter == null || !mAdapter.isEnabled()) {
                    toast("Enable Bluetooth first");
                    return;
                }
                if (mAdapter.isDiscovering()) mAdapter.cancelDiscovery();
                else startScan();
            }
        });
        bar.addView(mScanBtn);

        mDiscBtn = makeActionButton("Discoverable", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDiscoverableDialog();
            }
        });
        bar.addView(mDiscBtn);

        bar.addView(makeActionButton("Rename", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRenameDialog();
            }
        }));

        mLdacBtn = makeActionButton("LDAC: --", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleLdacMode();
            }
        });
        bar.addView(mLdacBtn);

        bar.addView(makeActionButton("Refresh", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshUi();
            }
        }));

        root.addView(bar);

        ScrollView scroll = new ScrollView(this);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        slp.setMargins(0, 16, 0, 0);
        scroll.setLayoutParams(slp);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        list.addView(makeSectionHeader("Paired Devices"));
        mPairedContainer = new LinearLayout(this);
        mPairedContainer.setOrientation(LinearLayout.VERTICAL);
        list.addView(mPairedContainer);

        list.addView(makeSectionHeader("Available Devices (All classes, incl. Linux PC)"));
        mDiscoveredContainer = new LinearLayout(this);
        mDiscoveredContainer.setOrientation(LinearLayout.VERTICAL);
        list.addView(mDiscoveredContainer);

        scroll.addView(list);
        root.addView(scroll);
        setContentView(root);
    }

    private void startScan() {
        mDiscovered.clear();
        try {
            if (mAdapter.isDiscovering()) mAdapter.cancelDiscovery();
            boolean ok = mAdapter.startDiscovery();
            if (!ok) toast("Failed to start Bluetooth scan");
        } catch (Throwable t) {
            toast("Scan error: " + t.getMessage());
        }
        refreshUi();
    }

    private void refreshUi() {
        if (mAdapter == null) {
            mStatusText.setText("No Bluetooth adapter available");
            return;
        }
        boolean enabled = mAdapter.isEnabled();
        String name = mAdapter.getName();
        String addr = mAdapter.getAddress();
        int scanMode = mAdapter.getScanMode();
        boolean scanning = enabled && mAdapter.isDiscovering();

        StringBuilder status = new StringBuilder();
        status.append(enabled ? "ON" : "OFF");
        status.append("  |  ").append(name != null ? name : "?");
        status.append("  |  ").append(addr != null ? addr : "?");
        status.append("  |  ").append(BtHelper.scanModeLabel(scanMode));
        status.append("  |  A2DP-Out:").append(mA2dp != null ? "ready" : "off");
        if (mA2dp != null) {
            BluetoothDevice activeDev = BtHelper.getActiveA2dpDevice(mA2dp);
            if (activeDev != null) {
                String codec = BtHelper.getCodecSummary(mA2dp, activeDev);
                if (!codec.isEmpty()) status.append(" [").append(codec).append("]");
            }
        }
        status.append("  A2DP-Sink:").append(mA2dpSink != null ? "ready" : "off");
        status.append("  HID:").append(mHidHost != null ? "ready" : "off");
        if (scanning) status.append("  |  Scanning...");
        mStatusText.setText(status.toString());

        mBtToggleBtn.setText(enabled ? "Turn BT Off" : "Turn BT On");
        mScanBtn.setText(scanning ? "Stop Scan" : "Scan");
        mDiscBtn.setText("Vis: " + BtHelper.scanModeLabel(scanMode));
        if (mLdacBtn != null) {
            BluetoothDevice activeDev = (enabled && mA2dp != null) ? BtHelper.getActiveA2dpDevice(mA2dp) : null;
            if (activeDev != null && BtHelper.isLdacActive(mA2dp, activeDev)) {
                long q = BtHelper.getLdacQuality(mA2dp, activeDev);
                mLdacBtn.setText("LDAC: " + BtHelper.ldacQualityShort(q));
            } else {
                mLdacBtn.setText("LDAC: --");
            }
        }

        mPairedContainer.removeAllViews();
        if (enabled) {
            Set<BluetoothDevice> bonded = mAdapter.getBondedDevices();
            List<BluetoothDevice> bondedList = new ArrayList<BluetoothDevice>();
            if (bonded != null) {
                for (BluetoothDevice d : bonded) {
                    if (!mPickerMode || BtHelper.matchesFilter(d, mFilterType)) {
                        bondedList.add(d);
                    }
                }
            }
            sortDevices(bondedList);
            if (bondedList.isEmpty()) {
                mPairedContainer.addView(makeEmptyRow("No paired devices"));
            } else {
                for (BluetoothDevice d : bondedList) {
                    mPairedContainer.addView(makeDeviceRow(d, true));
                }
            }
        } else {
            mPairedContainer.addView(makeEmptyRow("Bluetooth is turned off"));
        }

        mDiscoveredContainer.removeAllViews();
        if (enabled) {
            List<BluetoothDevice> foundList = new ArrayList<BluetoothDevice>();
            for (BluetoothDevice d : mDiscovered.values()) {
                if (d.getBondState() == BluetoothDevice.BOND_BONDED) continue;
                if (!mPickerMode || BtHelper.matchesFilter(d, mFilterType)) {
                    foundList.add(d);
                }
            }
            sortDevices(foundList);
            if (foundList.isEmpty()) {
                mDiscoveredContainer.addView(makeEmptyRow(scanning ? "Scanning for devices..." : "Press Scan to discover devices"));
            } else {
                for (BluetoothDevice d : foundList) {
                    mDiscoveredContainer.addView(makeDeviceRow(d, false));
                }
            }
        }
    }

    private void sortDevices(List<BluetoothDevice> list) {
        Collections.sort(list, new Comparator<BluetoothDevice>() {
            @Override
            public int compare(BluetoothDevice a, BluetoothDevice b) {
                String na = BtHelper.safeName(a);
                String nb = BtHelper.safeName(b);
                if (na == null && nb == null) return a.getAddress().compareTo(b.getAddress());
                if (na == null) return 1;
                if (nb == null) return -1;
                return na.compareToIgnoreCase(nb);
            }
        });
    }

    private TextView makeEmptyRow(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#64748B"));
        tv.setTextSize(14f);
        tv.setPadding(12, 12, 12, 12);
        return tv;
    }

    private View makeDeviceRow(final BluetoothDevice dev, final boolean paired) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(22, 14, 22, 14);
        row.setFocusable(true);
        row.setClickable(true);

        boolean a2dpConn = mA2dp != null && mA2dp.getConnectionState(dev) == BluetoothProfile.STATE_CONNECTED;
        boolean sinkConn = mA2dpSink != null && mA2dpSink.getConnectionState(dev) == BluetoothProfile.STATE_CONNECTED;
        boolean hidConn = mHidHost != null && mHidHost.getConnectionState(dev) == BluetoothProfile.STATE_CONNECTED;
        BluetoothDevice active = BtHelper.getActiveA2dpDevice(mA2dp);
        boolean isActive = active != null && active.getAddress().equals(dev.getAddress());

        int bg = (a2dpConn || sinkConn || hidConn)
                ? Color.parseColor("#132A2E")
                : Color.parseColor("#151F30");
        row.setBackground(makeCardBg(bg, Color.parseColor("#1E3A5F")));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 10);
        row.setLayoutParams(lp);

        TextView top = new TextView(this);
        String name = BtHelper.safeName(dev);
        StringBuilder title = new StringBuilder();
        title.append((name != null && !name.isEmpty()) ? name : dev.getAddress());
        if (isActive) title.append("  [ACTIVE AUDIO]");
        else if (a2dpConn) title.append("  [A2DP-OUT]");
        if (a2dpConn) {
            String codec = BtHelper.getCodecSummary(mA2dp, dev);
            if (!codec.isEmpty()) title.append("  [").append(codec).append("]");
        }
        if (sinkConn) title.append("  [A2DP-IN]");
        if (hidConn) title.append("  [HID]");
        top.setText(title.toString());
        top.setTextColor((a2dpConn || sinkConn) ? Color.parseColor("#6EE7B7") : Color.WHITE);
        top.setTextSize(17f);
        row.addView(top);

        TextView sub = new TextView(this);
        StringBuilder detail = new StringBuilder();
        detail.append(dev.getAddress());
        detail.append("  •  ").append(BtHelper.classLabel(dev));
        detail.append("  •  ").append(BtHelper.typeLabel(dev));
        if (dev.getBondState() == BluetoothDevice.BOND_BONDING) detail.append("  •  Pairing...");
        String badges = BtHelper.uuidBadges(dev);
        if (!badges.isEmpty()) detail.append("  ").append(badges);
        sub.setText(detail.toString());
        sub.setTextColor(Color.parseColor("#94A3B8"));
        sub.setTextSize(12f);
        sub.setPadding(0, 4, 0, 0);
        row.addView(sub);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mPickerMode) {
                    handlePickerSelect(dev);
                } else {
                    showDeviceDialog(dev, paired);
                }
            }
        });
        return row;
    }

    private void handlePickerSelect(BluetoothDevice dev) {
        try { if (mAdapter.isDiscovering()) mAdapter.cancelDiscovery(); } catch (Throwable ignored) {}
        if (mNeedAuth && dev.getBondState() != BluetoothDevice.BOND_BONDED) {
            mPendingPickDevice = dev;
            toast("Pairing with " + BtHelper.deviceLabel(dev) + "...");
            dev.createBond();
        } else {
            deliverPickedDevice(dev);
        }
    }

    private void deliverPickedDevice(BluetoothDevice dev) {
        if (mLaunchPackage != null && mLaunchClass != null) {
            Intent sel = new Intent(BtHelper.ACTION_DEVICE_SELECTED);
            sel.setClassName(mLaunchPackage, mLaunchClass);
            sel.putExtra(BluetoothDevice.EXTRA_DEVICE, dev);
            sendBroadcast(sel);
        }
        Intent result = new Intent();
        result.putExtra(BluetoothDevice.EXTRA_DEVICE, dev);
        setResult(Activity.RESULT_OK, result);
        finish();
    }

    private void showDeviceDialog(final BluetoothDevice dev, boolean paired) {
        try { if (mAdapter.isDiscovering()) mAdapter.cancelDiscovery(); } catch (Throwable ignored) {}
        final List<String> labels = new ArrayList<String>();
        final List<Runnable> actions = new ArrayList<Runnable>();

        if (!paired) {
            labels.add("Pair & Connect A2DP Speaker");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    mPendingConnectA2dpDevice = dev;
                    toast("Pairing with " + BtHelper.deviceLabel(dev));
                    dev.createBond();
                }
            });
            labels.add("Pair Only");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    toast("Pairing with " + BtHelper.deviceLabel(dev));
                    dev.createBond();
                }
            });
        } else {
            boolean a2dpConn = mA2dp != null && mA2dp.getConnectionState(dev) == BluetoothProfile.STATE_CONNECTED;
            boolean sinkConn = mA2dpSink != null && mA2dpSink.getConnectionState(dev) == BluetoothProfile.STATE_CONNECTED;
            boolean hidConn = mHidHost != null && mHidHost.getConnectionState(dev) == BluetoothProfile.STATE_CONNECTED;

            if (a2dpConn) {
                labels.add("Set as Active Audio Output (Speaker / PC)");
                actions.add(new Runnable() {
                    @Override
                    public void run() {
                        boolean ok = BtHelper.setActiveA2dpDevice(mA2dp, dev);
                        toast(ok ? "Set active audio output" : "Failed to set active");
                        refreshUi();
                    }
                });
                if (BtHelper.isLdacActive(mA2dp, dev)) {
                    long curQ = BtHelper.getLdacQuality(mA2dp, dev);
                    labels.add("LDAC Quality Mode... [" + BtHelper.ldacQualityShort(curQ) + "]");
                    actions.add(new Runnable() {
                        @Override
                        public void run() {
                            showLdacQualityDialog(dev);
                        }
                    });
                }
                labels.add("Disconnect Audio Output (Speaker / PC)");
                actions.add(new Runnable() {
                    @Override
                    public void run() {
                        toast(BtHelper.disconnectProfile(mA2dp, dev) ? "Disconnecting A2DP..." : "Disconnect failed");
                    }
                });
            } else {
                labels.add("Send Fire TV audio TO this device (Speaker / PC)");
                actions.add(new Runnable() {
                    @Override
                    public void run() {
                        connectA2dp(dev);
                    }
                });
            }

            if (mA2dpSink != null) {
                if (sinkConn) {
                    labels.add("Stop receiving audio FROM this device");
                    actions.add(new Runnable() {
                        @Override
                        public void run() {
                            toast(BtHelper.disconnectProfile(mA2dpSink, dev) ? "Disconnecting A2DP Sink..." : "Disconnect failed");
                        }
                    });
                } else {
                    labels.add("Receive audio FROM this device (into Fire TV)");
                    actions.add(new Runnable() {
                        @Override
                        public void run() {
                            toast(BtHelper.connectProfile(mA2dpSink, dev) ? "Connecting A2DP Sink..." : "A2DP Sink connect failed");
                        }
                    });
                }
            }

            if (mHidHost != null) {
                if (hidConn) {
                    labels.add("Disconnect HID");
                    actions.add(new Runnable() {
                        @Override
                        public void run() {
                            toast(BtHelper.disconnectProfile(mHidHost, dev) ? "Disconnecting HID..." : "Disconnect failed");
                        }
                    });
                } else {
                    labels.add("Connect HID (Keyboard/Mouse/Pad)");
                    actions.add(new Runnable() {
                        @Override
                        public void run() {
                            toast(BtHelper.connectProfile(mHidHost, dev) ? "Connecting HID..." : "HID connect failed");
                        }
                    });
                }
            }

            labels.add("Refresh Services (SDP)");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    boolean ok = dev.fetchUuidsWithSdp();
                    toast(ok ? "Refreshing services..." : "SDP fetch failed");
                }
            });

            labels.add("Unpair (Remove Bond)");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    boolean ok = dev.removeBond();
                    toast(ok ? "Unpairing..." : "Unpair failed");
                }
            });
        }

        CharSequence[] items = labels.toArray(new CharSequence[0]);
        new AlertDialog.Builder(this)
                .setTitle(BtHelper.deviceLabel(dev))
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        actions.get(which).run();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void connectA2dp(final BluetoothDevice dev) {
        if (mA2dp == null) {
            toast("A2DP service not ready");
            return;
        }
        boolean ok = BtHelper.connectProfile(mA2dp, dev);
        if (ok) {
            toast("Connecting A2DP to " + BtHelper.deviceLabel(dev));
            mHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    BtHelper.setActiveA2dpDevice(mA2dp, dev);
                    refreshUi();
                }
            }, 1500L);
        } else {
            toast("A2DP connect failed (is Linux PC A2DP sink active?)");
        }
    }

    private void showDiscoverableDialog() {
        CharSequence[] opts = new CharSequence[]{
                "Discoverable (Always)",
                "Discoverable (120 seconds)",
                "Connectable Only (Hidden)",
                "None"
        };
        new AlertDialog.Builder(this)
                .setTitle("Bluetooth Visibility")
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        boolean ok = false;
                        if (which == 0) ok = BtHelper.setScanMode(mAdapter, BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE, 0);
                        else if (which == 1) ok = BtHelper.setScanMode(mAdapter, BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE, 120);
                        else if (which == 2) ok = BtHelper.setScanMode(mAdapter, BluetoothAdapter.SCAN_MODE_CONNECTABLE, 0);
                        else if (which == 3) ok = BtHelper.setScanMode(mAdapter, BluetoothAdapter.SCAN_MODE_NONE, 0);
                        toast(ok ? "Updated visibility" : "Failed to set scan mode");
                        refreshUi();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showRenameDialog() {
        final EditText input = new EditText(this);
        input.setText(mAdapter.getName());
        input.setHint("Device name");
        new AlertDialog.Builder(this)
                .setTitle("Rename Bluetooth Adapter")
                .setView(input)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String val = input.getText().toString().trim();
                        if (!val.isEmpty()) {
                            boolean ok = mAdapter.setName(val);
                            toast(ok ? "Renamed to " + val : "Rename failed");
                            refreshUi();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toggleLdacMode() {
        if (mA2dp == null) {
            toast("A2DP service not ready");
            return;
        }
        BluetoothDevice active = BtHelper.getActiveA2dpDevice(mA2dp);
        if (active == null || !BtHelper.isLdacActive(mA2dp, active)) {
            toast("Connect an LDAC device first");
            return;
        }
        long cur = BtHelper.getLdacQuality(mA2dp, active);
        long next = (cur == BtHelper.LDAC_QUALITY_HQ) ? BtHelper.LDAC_QUALITY_ABR : BtHelper.LDAC_QUALITY_HQ;
        String res = BtHelper.setLdacQuality(mA2dp, active, next);
        toast(res);
        mHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                refreshUi();
            }
        }, 400L);
    }

    private void showLdacQualityDialog(final BluetoothDevice dev) {
        final long cur = BtHelper.getLdacQuality(mA2dp, dev);
        final long[] values = new long[]{
                BtHelper.LDAC_QUALITY_ABR,
                BtHelper.LDAC_QUALITY_HQ,
                BtHelper.LDAC_QUALITY_SQ,
                BtHelper.LDAC_QUALITY_MQ
        };
        CharSequence[] opts = new CharSequence[]{
                (cur == BtHelper.LDAC_QUALITY_ABR ? "* " : "") + "Best Effort (ABR - Adaptive)",
                (cur == BtHelper.LDAC_QUALITY_HQ  ? "* " : "") + "Best Quality (990 kbps)",
                (cur == BtHelper.LDAC_QUALITY_SQ  ? "* " : "") + "Balanced (660 kbps)",
                (cur == BtHelper.LDAC_QUALITY_MQ  ? "* " : "") + "Stable (330 kbps)"
        };
        new AlertDialog.Builder(this)
                .setTitle("LDAC Quality - " + BtHelper.deviceLabel(dev))
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String res = BtHelper.setLdacQuality(mA2dp, dev, values[which]);
                        toast(res);
                        mHandler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                refreshUi();
                            }
                        }, 400L);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
