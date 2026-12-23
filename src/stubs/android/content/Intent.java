package android.content;
import android.os.Parcelable;
public class Intent {
    public Intent() {}
    public Intent(String action) {}
    public String getAction() { return null; }
    public Intent setAction(String action) { return this; }
    public Intent setClassName(String pkg, String cls) { return this; }
    public Intent addFlags(int flags) { return this; }
    public Intent putExtra(String name, boolean value) { return this; }
    public Intent putExtra(String name, int value) { return this; }
    public Intent putExtra(String name, String value) { return this; }
    public Intent putExtra(String name, Parcelable value) { return this; }
    public boolean getBooleanExtra(String name, boolean defaultValue) { return defaultValue; }
    public int getIntExtra(String name, int defaultValue) { return defaultValue; }
    public String getStringExtra(String name) { return null; }
    public <T extends Parcelable> T getParcelableExtra(String name) { return null; }
    public Parcelable[] getParcelableArrayExtra(String name) { return null; }
}
