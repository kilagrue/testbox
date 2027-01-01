import java.io.*;
import java.nio.file.*;
import java.util.*;
import top.niunaijun.blackbox.core.env.*;

public class StorageRouterTest {
    static int checks;
    static void eq(Object x,Object y) {
        checks++;
        if(!Objects.equals(x,y)) throw new AssertionError(x+" != "+y);
    }
    static void maps(StorageRouter r,String p,String expected) {
        eq(r.resolve(p),expected);
        eq(r.resolve(r.resolve(p)),expected);
    }
    public static void main(String[] args) throws Exception {
        File temp=Files.createTempDirectory("storage-check").toFile();
        for(int host:new int[]{0,10}) for(boolean arm:new boolean[]{false,true}) {
            String base="/storage/emulated/"+host;
            String abi=arm?"64":"32";
            String suffix="/Android/data/top.rebuild.blackboxa"+abi+"/files/blackbox/VirtualDisk";
            for(int user:new int[]{0,5}) {
                String root=base+suffix, vol=root+"/"+user+"/storage/emulated/0";
                String share=base+"/Download/BlackBox"+abi+"/"+user;
                String pkg="org.test";
                StorageRouter r=new StorageRouter(new File(root),user,host,pkg,"/data/app/lib",arm,base,share,Collections.emptyMap());
                for(String alias:new String[]{base,"/storage/emulated/0","/sdcard","/mnt/sdcard","/storage/self/primary"}) {
                    maps(r,alias,vol);
                    for(String rel:new String[]{"Documents/目录/a","DCIM/a.jpg","Android/data/org.test/files/a",
                            "Android/obb/org.test/a","Android/media/org.test/mp4","Music/track","Pictures/a","file.txt",
                            "Download/BlackBox"+abi+"-copy/file","blackbox/test"}) {
                        maps(r,alias+"/"+rel,vol+"/"+rel);
                        maps(r,alias+suffix+"/"+user+"/storage/emulated/0/"+rel,vol+"/"+rel);
                    }
                    maps(r,alias+"/Download/BlackBox"+abi+"/a",share+"/a");
                    maps(r,alias+"/Android/data/org.test2/files",StorageRouter.DENIED);
                    maps(r,alias+"/Android/obb/other",StorageRouter.DENIED);
                    maps(r,alias+"/Download//./dir/../name",vol+"/Download/name");
                }
                String data=root+"/"+user+"/data/user/0/org.test";
                for(String path:new String[]{"/data/data/","/data/user/0/","/data/user/"+host+"/"}) {
                    maps(r,path+pkg+"/files/item",data+"/files/item");
                    maps(r,path+pkg+"/lib/file","/data/app/lib/file");
                    maps(r,path+pkg+"z/files",StorageRouter.DENIED);
                }
                maps(r,"/data/user_de/0/org.test/files/a",root+"/"+user+"/data/user_de/0/org.test/files/a");
                maps(r,root+"/99/storage/emulated/0/file",StorageRouter.DENIED);
                maps(r,root+"/system/packages",StorageRouter.DENIED);
                maps(r,"/storage/emulated/999/file",StorageRouter.DENIED);
                maps(r,"/system/bin/sh","/system/bin/sh");
                maps(r,"relative","relative");
                File dir=new File(temp,host+"/"+abi+"/VirtualDisk");
                StorageRouter local=new StorageRouter(dir,user,host,pkg,null,arm,base,null,Collections.emptyMap());
                maps(local,"/sdcard/Download/BlackBox"+abi+"/a",StorageRouter.DENIED);
                eq(local.mkdirs("/sdcard/Android/data/other/files"),false);
                for(String path:new String[]{"/sdcard","/sdcard/Documents","/storage/self/primary/Pictures",
                        "/sdcard/Android/data/org.test/cache","/data/data/org.test/files","/data/user_de/0/org.test/files"}) {
                    eq(local.mkdirs(path),true);
                    Path file=Paths.get(local.resolve(path+"/probe"));
                    Files.write(file,new byte[]{(byte)user});
                    eq((int)Files.readAllBytes(file)[0],user);
                    Files.delete(file);
                }
            }
        }
        System.out.println(checks+" resolver checks passed");
    }
}
