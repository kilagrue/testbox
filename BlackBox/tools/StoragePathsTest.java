import java.io.File;
import java.nio.file.*;
import top.niunaijun.blackbox.core.env.StoragePaths;

public class StoragePathsTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        File root = Files.createTempDirectory("storage-test").toFile();
        String dest = root.getPath();
        for (String prefix : new String[]{"/sdcard","/storage/emulated/0","/storage/self/primary"}) {
            for (String suffix : new String[]{"/Pictures/photo.jpg","/Download/name.txt","/Android/data/pkg/files/a.bin","/Documents/sdcard/file"}) {
                String path = StoragePaths.map(prefix+suffix,prefix,dest);
                check(path.equals(dest+suffix));
                File f = new File(path);
                check(StoragePaths.ensure(root,f.getParentFile()));
                Files.write(f.toPath(),new byte[]{1,2,3});
                check(Files.readAllBytes(f.toPath())[2]==3);
                check(!StoragePaths.ensure(root,f));
            }
            check(StoragePaths.map(prefix+"1/x",prefix,dest).equals(prefix+"1/x"));
        }
        check(!StoragePaths.ensure(root,new File(root,"../outside")));
        Files.createSymbolicLink(new File(root,"link").toPath(),root.toPath().getParent());
        check(!StoragePaths.ensure(root,new File(root,"link/test")));
        System.out.println("StoragePaths OK");
    }
}
