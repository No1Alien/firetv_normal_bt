package android.bluetooth;
import java.util.List;
public interface BluetoothProfile {
    int HEADSET = 1;
    int A2DP = 2;
    int HID_HOST = 4;
    int PAN = 5;
    int A2DP_SINK = 11;
    int STATE_DISCONNECTED = 0;
    int STATE_CONNECTING = 1;
    int STATE_CONNECTED = 2;
    int STATE_DISCONNECTING = 3;
    int CONNECTION_POLICY_FORBIDDEN = 0;
    int CONNECTION_POLICY_ALLOWED = 100;
    String EXTRA_STATE = "android.bluetooth.profile.extra.STATE";
    String EXTRA_PREVIOUS_STATE = "android.bluetooth.profile.extra.PREVIOUS_STATE";
    interface ServiceListener {
        void onServiceConnected(int profile, BluetoothProfile proxy);
        void onServiceDisconnected(int profile);
    }
    List<BluetoothDevice> getConnectedDevices();
    int getConnectionState(BluetoothDevice device);
}
