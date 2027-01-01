package top.niunaijun.blackbox.core.env;

import java.io.File;
import java.util.Map;

/** Layout and routing have no Android dependencies so they can be tested on a JVM. */
public final class DiskLayout {
    private DiskLayout() {}
    public static File user(File root, int id) {
        if (id < 0) throw new IllegalArgumentException("Invalid virtual user");
        return new File(root, Integer.toString(id));
    }
    public static File media(File root, int id) {
        return new File(user(root,id), "storage/emulated/0");
    }
    public static boolean under(String p, String base) {
        return p.equals(base) || p.startsWith(base + "/");
    }
    public static String route(String path, Map<String,String> rules) {
        String best = null;
        for (String key : rules.keySet()) {
            if (under(path,key) && (best == null || key.length() > best.length())) best = key;
        }
        return best == null ? path : StoragePaths.map(path,best,rules.get(best));
    }
    public static String normalize(String path) {
        if (!path.startsWith("/")) return path;
        StringBuilder result = new StringBuilder();
        for (String part : path.split("/")) {
            if (part.isEmpty() || part.equals(".")) continue;
            if (part.equals("..")) {
                if (result.length()==0) throw new SecurityException("Invalid path");
                result.setLength(result.lastIndexOf("/"));
            } else result.append('/').append(part);
        }
        return result.length()==0 ? "/" : result.toString();
    }
    public static String tunnelName(boolean arm64) { return arm64 ? "BlackBox64" : "BlackBox32"; }

    public static String external(String path, String volume, String pkg, String tunnel, String real) {
        String p=normalize(path);
        if (!under(p,volume)) throw new SecurityException("Outside virtual volume");
        for (String type : new String[]{"data","obb"}) {
            String base=volume+"/Android/"+type;
            if (under(p.toLowerCase(java.util.Locale.ROOT),base.toLowerCase(java.util.Locale.ROOT)) && !under(p,base+"/"+pkg))
                throw new SecurityException("Private external directory");
        }
        String mount=volume+"/Download/"+tunnel;
        if (under(p,mount)) {
            if (real==null) throw new SecurityException("Tunnel unavailable");
            return real+p.substring(mount.length());
        }
        return p;
    }
}
