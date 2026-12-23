package android.bluetooth;
import android.os.ParcelUuid;
import android.os.Parcelable;
public final class BluetoothDevice implements Parcelable {
    public static final String ACTION_FOUND = "android.bluetooth.device.action.FOUND";
    public static final String ACTION_NAME_CHANGED = "android.bluetooth.device.action.NAME_CHANGED";
    public static final String ACTION_UUID = "android.bluetooth.device.action.UUID";
    public static final String ACTION_BOND_STATE_CHANGED = "android.bluetooth.device.action.BOND_STATE_CHANGED";
    public static final String EXTRA_DEVICE = "android.bluetooth.device.extra.DEVICE";
    public static final String EXTRA_NAME = "android.bluetooth.device.extra.NAME";
    public static final String EXTRA_UUID = "android.bluetooth.device.extra.UUID";
    public static final String EXTRA_BOND_STATE = "android.bluetooth.device.extra.BOND_STATE";
    public static final int BOND_NONE = 10;
    public static final int BOND_BONDING = 11;
    public static final int BOND_BONDED = 12;
    public static final int DEVICE_TYPE_UNKNOWN = 0;
    public static final int DEVICE_TYPE_CLASSIC = 1;
    public static final int DEVICE_TYPE_LE = 2;
    public static final int DEVICE_TYPE_DUAL = 3;
    public String getAddress() { return null; }
    public String getName() { return null; }
    public int getBondState() { return 0; }
    public int getType() { return 0; }
    public BluetoothClass getBluetoothClass() { return null; }
    public ParcelUuid[] getUuids() { return null; }
    public boolean fetchUuidsWithSdp() { return false; }
    public boolean createBond() { return false; }
    public boolean removeBond() { return false; }
}
