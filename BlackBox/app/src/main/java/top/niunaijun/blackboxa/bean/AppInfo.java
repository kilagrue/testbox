package top.niunaijun.blackboxa.bean;

import android.graphics.drawable.Drawable;
import java.util.Objects;

/** Java port of the 2.1.0 AppInfo data class by wukaicheng. */
public final class AppInfo {
    private final String name, packageName, sourceDir;
    private final Drawable icon;
    private final boolean xpModule;

    public AppInfo(String name, Drawable icon, String packageName, String sourceDir, boolean xpModule) {
        this.name = Objects.requireNonNull(name);
        this.icon = Objects.requireNonNull(icon);
        this.packageName = Objects.requireNonNull(packageName);
        this.sourceDir = Objects.requireNonNull(sourceDir);
        this.xpModule = xpModule;
    }

    public String getName() { return name; }
    public Drawable getIcon() { return icon; }
    public String getPackageName() { return packageName; }
    public String getSourceDir() { return sourceDir; }
    public boolean isXpModule() { return xpModule; }
    public String component1() { return name; }
    public Drawable component2() { return icon; }
    public String component3() { return packageName; }
    public String component4() { return sourceDir; }
    public boolean component5() { return xpModule; }

    public AppInfo copy(String n, Drawable i, String p, String s, boolean x) {
        return new AppInfo(n, i, p, s, x);
    }

    public static AppInfo copy$default(AppInfo a, String n, Drawable i, String p, String s,
                                       boolean x, int mask, Object unused) {
        return a.copy((mask & 1) != 0 ? a.name : n, (mask & 2) != 0 ? a.icon : i,
                (mask & 4) != 0 ? a.packageName : p, (mask & 8) != 0 ? a.sourceDir : s,
                (mask & 16) != 0 ? a.xpModule : x);
    }

    @Override public boolean equals(Object other) {
        if (!(other instanceof AppInfo)) return false;
        AppInfo a = (AppInfo) other;
        return name.equals(a.name) && icon.equals(a.icon) && packageName.equals(a.packageName)
                && sourceDir.equals(a.sourceDir) && xpModule == a.xpModule;
    }

    @Override public int hashCode() {
        int h = 31 * name.hashCode() + icon.hashCode();
        h = 31 * h + packageName.hashCode();
        return 31 * (31 * h + sourceDir.hashCode()) + (xpModule ? 1 : 0);
    }

    @Override public String toString() {
        return "AppInfo(name=" + name + ", icon=" + icon + ", packageName=" + packageName
                + ", sourceDir=" + sourceDir + ", isXpModule=" + xpModule + ")";
    }
}
