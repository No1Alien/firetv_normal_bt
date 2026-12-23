package android.app;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
public class Activity extends Context {
    public static final int RESULT_OK = -1;
    public static final int RESULT_CANCELED = 0;
    protected void onCreate(Bundle savedInstanceState) {}
    protected void onNewIntent(Intent intent) {}
    protected void onResume() {}
    protected void onPause() {}
    protected void onDestroy() {}
    public Intent getIntent() { return null; }
    public void setIntent(Intent newIntent) {}
    public void setContentView(View view) {}
    public void setResult(int resultCode) {}
    public void setResult(int resultCode, Intent data) {}
    public void finish() {}
    public void requestPermissions(String[] permissions, int requestCode) {}
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {}
    public void runOnUiThread(Runnable action) {}
    @Override public Context getApplicationContext() { return null; }
    @Override public Intent registerReceiver(android.content.BroadcastReceiver r, android.content.IntentFilter f) { return null; }
    @Override public void unregisterReceiver(android.content.BroadcastReceiver r) {}
    @Override public void sendBroadcast(Intent intent) {}
    @Override public void startActivity(Intent intent) {}
    @Override public int checkSelfPermission(String permission) { return 0; }
}
