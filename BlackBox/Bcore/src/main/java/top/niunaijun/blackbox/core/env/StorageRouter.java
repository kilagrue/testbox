package top.niunaijun.blackbox.core.env;

import java.io.File;
import java.util.*;
import static top.niunaijun.blackbox.core.env.DiskLayout.*;

/** Immutable per-process snapshot. No File calls here: they can re-enter the resolver. */
public final class StorageRouter {
    public static final String DENIED="/dev/null/blackbox-denied";
    public final String volume, exchange;
    private final String root, pkg, ce, de, tunnel, lib, primary;
    private final Map<String,String> rules=new LinkedHashMap<>();
    private final List<String> aliases=new ArrayList<>();

    public StorageRouter(File disk,int user,int systemUser,String packageName,String library,
                         boolean arm64,String physicalPrimary,String share,Map<String,String> extras) {
        if (packageName==null || packageName.isEmpty() || packageName.contains("/"))
            throw new IllegalArgumentException("Missing package");
        root=disk.getAbsolutePath();
        pkg=packageName;
        String base=user(disk,user).getAbsolutePath();
        ce=base+"/data/user/0/"+pkg;
        de=base+"/data/user_de/0/"+pkg;
        volume=media(disk,user).getAbsolutePath();
        tunnel=tunnelName(arm64);
        primary=physicalPrimary;
        exchange=share;
        lib=library==null?root+"/data/app/"+pkg+"/lib":library;
        for (String prefix:new String[]{"/data/data/","/data/user/0/","/data/user/"+systemUser+"/"}) {
            rules.put(prefix+pkg+"/lib",lib);
            rules.put(prefix+pkg,ce);
        }
        rules.put("/data/user_de/0/"+pkg,de);
        rules.put("/data/user_de/"+systemUser+"/"+pkg,de);
        for (String alias:new String[]{"/mnt/sdcard","/sdcard","/storage/self/primary",
                "/storage/emulated/0","/storage/emulated/"+systemUser,primary}) {
            if (alias==null || alias.isEmpty() || aliases.contains(alias)) continue;
            aliases.add(alias);
            rules.put(alias,volume);
        }
        rules.putAll(extras);
    }

    public Map<String,String> rules(){return Collections.unmodifiableMap(rules);}

    public String resolve(String path) {
        if (path==null || !path.startsWith("/") || DENIED.equals(path)) return path;
        try {
            String p=normalize(path);
            if (exchange!=null && under(p,exchange)) return p;
            // Canonical names returned by File and Context can use any primary alias.
            if (under(root,primary)) {
                String suffix=root.substring(primary.length());
                for(String alias:aliases) {
                    String diskAlias=alias+suffix;
                    if(under(p,diskAlias)) {
                        p=root+p.substring(diskAlias.length());
                        break;
                    }
                }
            }
            String mapped=under(p,root)?p:route(p,rules);
            if (under(mapped,volume)) return external(mapped,volume,pkg,tunnel,exchange);
            if (under(mapped,root)) {
                if (under(mapped,ce) || under(mapped,de) || under(mapped,root+"/data/app/"+pkg)
                        || under(mapped,root+"/cache") || under(mapped,root+"/proc")) return mapped;
                return DENIED;
            }
            if (under(mapped,lib)) return mapped;
            if (under(p,"/storage") || under(p,"/mnt/media_rw") || under(p,"/data/data")
                    || under(p,"/data/user") || under(p,"/data/user_de")) return DENIED;
            return mapped.equals(p) ? path : mapped;
        } catch (SecurityException denied) { return DENIED; }
    }

    public boolean mkdirs(String path) {
        String mapped=resolve(path);
        if (mapped==null || DENIED.equals(mapped)) return false;
        for(String base:new String[]{volume,ce,de,exchange}) {
            if(base!=null && under(mapped,base)) return StoragePaths.ensure(new File(base),new File(mapped));
        }
        return false;
    }
}
