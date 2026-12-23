package android.content;
public abstract class BroadcastReceiver {
    public static class PendingResult {
        public final void setResultCode(int code) {}
        public final void setResultData(String data) {}
        public final void finish() {}
    }
    public BroadcastReceiver() {}
    public abstract void onReceive(Context context, Intent intent);
    public final PendingResult goAsync() { return null; }
    public final void setResult(int code, String data, android.os.Bundle extras) {}
}
