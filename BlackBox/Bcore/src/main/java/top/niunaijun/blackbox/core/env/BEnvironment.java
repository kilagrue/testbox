package top.niunaijun.blackbox.core.env;

import java.io.File;
import java.util.Locale;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.utils.FileUtils;

/**
 * Created by Milk on 4/22/21.
 * * ∧＿∧
 * (`･ω･∥
 * 丶　つ０
 * しーＪ
 * 此处无Bug
 */
public class BEnvironment {
    // Captured during host attachment before the guest volume service is installed.
    private static final File PRIMARY = android.os.Environment.getExternalStorageDirectory();
    public static File getPhysicalPrimary() { return PRIMARY; }

    private static final File sVirtualRoot = externalRoot();
    private static final File sExternalVirtualRoot = sVirtualRoot;

    private static File externalRoot() {
        File dir = BlackBoxCore.getContext().getExternalFilesDir("blackbox");
        if (dir == null) throw new IllegalStateException("BlackBox external storage unavailable");
        File disk = new File(dir, "VirtualDisk");
        if (!StoragePaths.ensure(dir,disk) || !disk.canWrite())
            throw new IllegalStateException("BlackBox virtual disk is not writable");
        return disk;
    }

    public static File disk(int id) { return DiskLayout.user(sVirtualRoot,id); }

    public static void prepareStorage(String pkg, int userId) {
        File data = getDataDir(pkg,userId);
        for (String name : new String[]{"files","cache","databases","shared_prefs","code_cache","no_backup"}) {
            if (!StoragePaths.ensure(data,new File(data,name)))
                android.util.Log.w("BlackBoxStorage","Private storage unavailable: " + name);
        }
        File root = getExternalUserDir(userId);
        for (String name : new String[]{"Download", "Download/" + DiskLayout.tunnelName(BlackBoxCore.is64Bit()), "Alarms", "Audiobooks", "Notifications", "Podcasts", "Recordings", "Ringtones", "Documents", "Pictures", "DCIM", "Movies", "Music",
                "Android/data/" + pkg + "/files", "Android/data/" + pkg + "/cache",
                "Android/media/" + pkg, "Android/obb/" + pkg}) {
            if (!StoragePaths.ensure(root, new File(root, name))) {
                android.util.Log.w("BlackBoxStorage", "Cannot create virtual directory: " + name);
            }
        }
    }

    public static File JUNIT_JAR = new File(getCacheDir(), "junit.apk");
    public static File EMPTY_JAR = new File(getCacheDir(), "empty.apk");

    public static void load() {
        FileUtils.mkdirs(sVirtualRoot);
        FileUtils.mkdirs(sExternalVirtualRoot);
        FileUtils.mkdirs(getSystemDir());
        FileUtils.mkdirs(getCacheDir());
        FileUtils.mkdirs(getProcDir());
    }

    public static File getVirtualRoot() {
        return sVirtualRoot;
    }

    public static File getExternalVirtualRoot() {
        return sExternalVirtualRoot;
    }

    public static File getSystemDir() {
        return new File(sVirtualRoot, "system");
    }

    public static File getProcDir() {
        return new File(sVirtualRoot, "proc");
    }

    public static File getCacheDir() {
        return new File(sVirtualRoot, "cache");
    }

    public static File getUserInfoConf() {
        return new File(getSystemDir(), "user.conf");
    }

    public static File getAccountsConf() {
        return new File(getSystemDir(), "accounts.conf");
    }

    public static File getUidConf() {
        return new File(getSystemDir(), "uid.conf");
    }

    public static File getSharedUserConf() {
        return new File(getSystemDir(), "shared-user.conf");
    }

    public static File getXPModuleConf() {
        return new File(getSystemDir(), "xposed-module.conf");
    }

    public static File getFakeLocationConf() {
        return new File(getSystemDir(), "fake-location.conf");
    }

    public static File getPackageConf(String packageName) {
        return new File(getAppDir(packageName), "package.conf");
    }

    public static File getExternalUserDir(int userId) {
        return DiskLayout.media(sVirtualRoot, userId);
    }

    public static File getUserDir(int userId) {
        return new File(disk(userId), "data/user/0");
    }

    public static File getDeDataDir(String packageName, int userId) {
        return new File(disk(userId), "data/user_de/0/" + packageName);
    }

    public static File getExternalDataDir(String packageName, int userId) {
        return new File(getExternalUserDir(userId), String.format(Locale.CHINA, "Android/data/%s", packageName));
    }


    public static File getDataDir(String packageName, int userId) {
        return new File(getUserDir(userId), packageName);
    }

    public static File getProcDir(int pid) {
        File file = new File(getProcDir(), String.format(Locale.CHINA, "%d", pid));
        FileUtils.mkdirs(file);
        return file;
    }

    public static File getExternalDataFilesDir(String packageName, int userId) {
        return new File(getExternalDataDir(packageName, userId), "files");
    }

    public static File getDataFilesDir(String packageName, int userId) {
        return new File(getDataDir(packageName, userId), "files");
    }

    public static File getExternalDataCacheDir(String packageName, int userId) {
        return new File(getExternalDataDir(packageName, userId), "cache");
    }

    public static File getDataCacheDir(String packageName, int userId) {
        return new File(getDataDir(packageName, userId), "cache");
    }

    public static File getDataLibDir(String packageName, int userId) {
        return new File(getDataDir(packageName, userId), "lib");
    }

    public static File getDataDatabasesDir(String packageName, int userId) {
        return new File(getDataDir(packageName, userId), "databases");
    }

    public static File getAppRootDir() {
        return getAppDir("");
    }

    public static File getAppDir(String packageName) {
        return new File(sVirtualRoot, "data/app/" + packageName);
    }

    public static File getBaseApkDir(String packageName) {
        return new File(sVirtualRoot, "data/app/" + packageName + "/base.apk");
    }

    public static File getAppLibDir(String packageName) {
        return new File(getAppDir(packageName), "lib");
    }

    public static File getXSharedPreferences(String packageName, String prefFileName) {
       return new File(BEnvironment.getDataDir(packageName, BActivityThread.getUserId()), "shared_prefs/" + prefFileName + ".xml");
    }
}
