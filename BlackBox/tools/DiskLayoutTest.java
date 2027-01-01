import java.io.File;
import java.nio.file.Files;
import java.util.*;
import top.niunaijun.blackbox.core.env.DiskLayout;
public final class DiskLayoutTest {
    static void eq(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
    static void deny(Runnable r){try {r.run();throw new AssertionError("allowed");}catch(SecurityException expected){}}
    public static void main(String[] args) throws Exception {
        File root=Files.createTempDirectory("disk").toFile();
        for(boolean arm64:new boolean[]{false,true}) for(int id:new int[]{0,5}) {
            String vol=DiskLayout.media(root,id).getPath();
            eq(vol,root+"/"+id+"/storage/emulated/0");
            String name=DiskLayout.tunnelName(arm64);
            eq(name,arm64?"BlackBox64":"BlackBox32");
            String real=root+"/real/Download/"+name+"/"+id;
            Map<String,String> map=new LinkedHashMap<>();
            for(String alias:new String[]{"/sdcard","/mnt/sdcard","/storage/self/primary","/storage/emulated/0"}) {
                map.put(alias,vol);
                String path=DiskLayout.route(alias+"/Download/"+name+"/notes",map);
                eq(DiskLayout.external(path,vol,"app",name,real),real+"/notes");
                eq(DiskLayout.external(vol+"/Download/"+name+"x/test",vol,"app",name,real),vol+"/Download/"+name+"x/test");
                eq(DiskLayout.route(alias+"1",map),alias+"1");
                File file=new File(DiskLayout.external(path,vol,"app",name,real));
                file.getParentFile().mkdirs();
                Files.write(file.toPath(),new byte[]{(byte)id});
                eq((int)Files.readAllBytes(new File(real,"notes").toPath())[0],id);
                deny(()->DiskLayout.external(path,vol,"app",name,null));
            }
            eq(DiskLayout.external(vol+"/Android/data/app/files",vol,"app",name,real),vol+"/Android/data/app/files");
            deny(()->DiskLayout.external(vol+"/Android/data/app2/files",vol,"app",name,real));
            deny(()->DiskLayout.external(vol+"/Android/obb/b",vol,"app",name,real));
            deny(()->DiskLayout.external(vol+"/android/DATA/b",vol,"app",name,real));
            deny(()->DiskLayout.external(vol+"/Download/../../x",vol,"app",name,real));
            map.put("/data/data/app","private");
            map.put("/data/data/app/lib","native");
            eq(DiskLayout.route("/data/data/app/lib/a.so",map),"native/a.so");
            eq(DiskLayout.route("/data/data/app/lib2",map),"private/lib2");
        }
        System.out.println("DiskLayout tests passed");
    }
}
