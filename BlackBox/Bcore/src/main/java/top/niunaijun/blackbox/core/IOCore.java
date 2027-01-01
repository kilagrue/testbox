package top.niunaijun.blackbox.core;

import top.niunaijun.blackbox.core.env.DiskLayout;
import top.niunaijun.blackbox.core.env.StorageRouter;
import android.content.pm.ApplicationInfo;
import android.annotation.SuppressLint;
import android.os.Process;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.core.env.BEnvironment;

/**
 * Created by Milk on 4/9/21.
 * * ∧＿∧
 * (`･ω･∥
 * 丶　つ０
 * しーＪ
 * 此处无Bug
 */
@SuppressLint("SdCardPath")
public class IOCore {
    public static final String TAG = "IOCore";

    private static final IOCore sIOCore = new IOCore();
    private volatile StorageRouter routing;

    public static IOCore get() { return sIOCore; }

    public String redirectPath(String path) {
        StorageRouter current = routing;
        return current == null ? path : current.resolve(path);
    }

    public File redirectPath(File file) {
        if (file == null) return null;
        String absolute = file.getAbsolutePath();
        String mapped = redirectPath(absolute);
        return absolute.equals(mapped) && file.isAbsolute() ? file : new File(mapped);
    }

    public boolean ready() { return routing != null; }

    public boolean createStorageDir(String path) {
        StorageRouter current = routing;
        return current != null && current.mkdirs(path);
    }

    public synchronized void enableRedirect(ApplicationInfo info) {
        if (routing != null) return;
        int user = BActivityThread.getUserId();
        String owner = info.packageName;
        boolean arm64 = BlackBoxCore.is64Bit();
        File primary = BEnvironment.getPhysicalPrimary();
        File share = new File(primary,"Download/" + DiskLayout.tunnelName(arm64) + "/" + user);
        String exchange = null;
        try {
            if (share.getCanonicalFile().equals(share) && (share.isDirectory() || share.mkdirs())
                    && share.canRead() && share.canWrite()) exchange = share.getAbsolutePath();
        } catch (java.io.IOException | SecurityException ignored) { }
        if (exchange == null) android.util.Log.w(TAG,"Download tunnel unavailable for user " + user);
        BEnvironment.prepareStorage(owner,user);
        Map<String,String> extras = new LinkedHashMap<>();
        if (BlackBoxCore.get().isHideRoot()) hideRoot(extras);
        proc(extras);
        StorageRouter snapshot = new StorageRouter(BEnvironment.getVirtualRoot(),user,
                BlackBoxCore.getHostUserId(),owner,info.nativeLibraryDir,arm64,
                primary.getAbsolutePath(),exchange,extras);
        for (Map.Entry<String,String> entry : snapshot.rules().entrySet()) {
            NativeCore.addIORule(entry.getKey(),entry.getValue());
        }
        routing = snapshot;
        NativeCore.enableIO();
    }

    private void hideRoot(Map<String, String> rule) {
        rule.put("/system/app/Superuser.apk", "/system/app/Superuser.apk-fake");
        rule.put("/sbin/su", "/sbin/su-fake");
        rule.put("/system/bin/su", "/system/bin/su-fake");
        rule.put("/system/xbin/su", "/system/xbin/su-fake");
        rule.put("/data/local/xbin/su", "/data/local/xbin/su-fake");
        rule.put("/data/local/bin/su", "/data/local/bin/su-fake");
        rule.put("/system/sd/xbin/su", "/system/sd/xbin/su-fake");
        rule.put("/system/bin/failsafe/su", "/system/bin/failsafe/su-fake");
        rule.put("/data/local/su", "/data/local/su-fake");
        rule.put("/su/bin/su", "/su/bin/su-fake");
    }

    private void proc(Map<String, String> rule) {
        int appPid = BActivityThread.getAppPid();
        int pid = Process.myPid();
        String selfProc = "/proc/self/";
        String proc = "/proc/" + pid + "/";

        String cmdline = new File(BEnvironment.getProcDir(appPid), "cmdline").getAbsolutePath();
        rule.put(proc + "cmdline", cmdline);
        rule.put(selfProc + "cmdline", cmdline);
    }
}
