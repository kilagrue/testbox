package top.niunaijun.blackbox.core;

import top.niunaijun.blackbox.core.env.DiskLayout;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.os.Process;
import android.text.TextUtils;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.core.env.BEnvironment;
import top.niunaijun.blackbox.utils.FileUtils;
import top.niunaijun.blackbox.utils.TrieTree;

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
    private static final TrieTree mTrieTree = new TrieTree();
    private static final TrieTree sBlackTree = new TrieTree();
    private final Map<String, String> mRedirectMap = new LinkedHashMap<>();

    private static final Map<String, Map<String, String>> sCachePackageRedirect = new HashMap<>();

    public static IOCore get() {
        return sIOCore;
    }

    // /data/data/com.google/  ----->  /data/data/com.virtual/data/com.google/
    public void addRedirect(String origPath, String redirectPath) {
        if (TextUtils.isEmpty(origPath) || TextUtils.isEmpty(redirectPath) || mRedirectMap.get(origPath) != null)
            return;
        //Add the key to TrieTree
        mTrieTree.add(origPath);
        mRedirectMap.put(origPath, redirectPath);
        File redirectFile = new File(redirectPath);
        if (!redirectFile.exists()) {
            FileUtils.mkdirs(redirectPath);
        }
        NativeCore.addIORule(origPath, redirectPath);
    }

    public void addBlackRedirect(String path) {
        if (TextUtils.isEmpty(path))
            return;
        sBlackTree.add(path);
    }

    private volatile String volume;
    private String diskRoot, owner, tunnel, exchange, privateDir, deDir;
    private static final String DENIED = "/dev/null/blackbox-denied";

    public String redirectPath(String path) {
        if (TextUtils.isEmpty(path) || volume == null || !path.startsWith("/")) return path;
        if (DENIED.equals(path)) return DENIED;
        try {
            String p = DiskLayout.normalize(path);
            if (exchange != null && DiskLayout.under(p, exchange)) return p;
            String mapped = DiskLayout.under(p,diskRoot) ? p : DiskLayout.route(p,mRedirectMap);
            if (DiskLayout.under(mapped,volume))
                return DiskLayout.external(mapped,volume,owner,tunnel,exchange);
            if (DiskLayout.under(mapped,diskRoot)) {
                if (DiskLayout.under(mapped,privateDir) || DiskLayout.under(mapped,deDir)
                        || DiskLayout.under(mapped,diskRoot+"/data/app/"+owner)
                        || DiskLayout.under(mapped,diskRoot+"/cache")
                        || DiskLayout.under(mapped,diskRoot+"/proc")) return mapped;
                return DENIED;
            }
            if (DiskLayout.under(p,"/storage") || DiskLayout.under(p,"/mnt/media_rw"))
                return DENIED;
            if (DiskLayout.under(p,"/data/data") || DiskLayout.under(p,"/data/user") ||
                    DiskLayout.under(p,"/data/user_de")) {
                if (mapped.equals(p)) return DENIED;
            }
            return mapped;
        } catch (SecurityException denied) {
            return DENIED;
        }
    }

    public File redirectPath(File path) {
        if (path == null)
            return null;
        String pathStr = path.getAbsolutePath();
        return new File(redirectPath(pathStr));
    }

    public String redirectPath(String path, Map<String, String> rule) {
        if (TextUtils.isEmpty(path))
            return path;

        return DiskLayout.route(DiskLayout.normalize(path),rule);
    }

    public File redirectPath(File path, Map<String, String> rule) {
        if (path == null)
            return null;
        String pathStr = path.getAbsolutePath();
        return new File(redirectPath(pathStr, rule));
    }

    // 由于正常情况Application已完成重定向，以下重定向是怕代码写死。
    public void enableRedirect(Context context) {
        Map<String, String> rule = new LinkedHashMap<>();
        Set<String> blackRule = new HashSet<>();
        String packageName = context.getPackageName();

        try {
            ApplicationInfo packageInfo = BlackBoxCore.getBPackageManager().getApplicationInfo(packageName, PackageManager.GET_META_DATA, BActivityThread.getUserId());
            int systemUserId = BlackBoxCore.getHostUserId();
            rule.put(String.format("/data/data/%s/lib", packageName), packageInfo.nativeLibraryDir);
            rule.put(String.format("/data/user/%d/%s/lib", systemUserId, packageName), packageInfo.nativeLibraryDir);

            rule.put(String.format("/data/data/%s", packageName), packageInfo.dataDir);
            rule.put(String.format("/data/user/%d/%s", systemUserId, packageName), packageInfo.dataDir);

            int user = BActivityThread.getUserId();
            String external = BEnvironment.getExternalUserDir(user).getAbsolutePath();
            owner = packageName;
            diskRoot = BEnvironment.getVirtualRoot().getAbsolutePath();
            privateDir = BEnvironment.getDataDir(owner,user).getAbsolutePath();
            deDir = BEnvironment.getDeDataDir(owner,user).getAbsolutePath();
            tunnel = DiskLayout.tunnelName(BlackBoxCore.is64Bit());
            File publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File share = new File(publicDir, tunnel + "/" + user);
            try {
                if (share.getCanonicalFile().equals(share) && (share.isDirectory() || share.mkdirs())
                        && share.canRead() && share.canWrite()) exchange = share.getAbsolutePath();
            } catch (java.io.IOException | SecurityException unavailable) {
                android.util.Log.w(TAG,"Exchange directory not available");
            }
            rule.put("/data/user/0/" + owner + "/lib", packageInfo.nativeLibraryDir);
            rule.put("/data/user/0/" + owner, privateDir);
            rule.put("/data/user_de/0/" + owner, deDir);
            rule.put("/data/user_de/" + systemUserId + "/" + owner, deDir);
            rule.put("/mnt/sdcard", external);
            rule.put("/storage/emulated/0", external);
            rule.put("/sdcard", external);
            rule.put("/storage/self/primary", external);
            rule.put("/storage/emulated/" + systemUserId, external);
            BEnvironment.prepareStorage(packageName, user);

            if (BlackBoxCore.get().isHideRoot()) {
                hideRoot(rule);
            }
            proc(rule);
        } catch (Exception e) {
            throw new IllegalStateException("Virtual disk setup failed", e);
        }
        for (String key : rule.keySet()) {
            get().addRedirect(key, rule.get(key));
        }
        for (String s : blackRule) {
            get().addBlackRedirect(s);
        }
        volume = BEnvironment.getExternalUserDir(BActivityThread.getUserId()).getAbsolutePath();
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
