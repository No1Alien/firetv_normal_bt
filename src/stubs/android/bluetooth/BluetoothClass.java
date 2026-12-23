package android.bluetooth;
public class BluetoothClass {
    public static class Device {
        public static class Major {
            public static final int MISC = 0x0000;
            public static final int COMPUTER = 0x0100;
            public static final int PHONE = 0x0200;
            public static final int NETWORKING = 0x0300;
            public static final int AUDIO_VIDEO = 0x0400;
            public static final int PERIPHERAL = 0x0500;
            public static final int IMAGING = 0x0600;
            public static final int WEARABLE = 0x0700;
            public static final int TOY = 0x0800;
            public static final int HEALTH = 0x0900;
            public static final int UNCATEGORIZED = 0x1F00;
        }
    }
    public int getMajorDeviceClass() { return 0; }
    public int getDeviceClass() { return 0; }
    public boolean hasService(int service) { return false; }
}
