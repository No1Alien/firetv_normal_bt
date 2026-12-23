package android.content;
public abstract class Context {
    public abstract Context getApplicationContext();
    public abstract Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter);
    public abstract void unregisterReceiver(BroadcastReceiver receiver);
    public abstract void sendBroadcast(Intent intent);
    public abstract void startActivity(Intent intent);
    public abstract int checkSelfPermission(String permission);
}
