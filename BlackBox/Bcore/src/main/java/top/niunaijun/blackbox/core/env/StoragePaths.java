package top.niunaijun.blackbox.core.env;

import java.io.File;
import java.io.IOException;

public final class StoragePaths {
    private StoragePaths() {}

    public static boolean ensure(File root, File dir) {
        try {
            String base = root.getCanonicalPath();
            String target = dir.getCanonicalPath();
            if (!target.equals(base) && !target.startsWith(base + File.separator)) return false;
            return dir.isDirectory() || dir.mkdirs() || dir.isDirectory();
        } catch (IOException | SecurityException e) {
            return false;
        }
    }

    public static String map(String path, String prefix, String destination) {
        if (prefix == null || prefix.isEmpty() || destination == null) return path;
        if (!path.equals(prefix) && !path.startsWith(prefix + "/")) return path;
        return destination + path.substring(prefix.length());
    }
}
