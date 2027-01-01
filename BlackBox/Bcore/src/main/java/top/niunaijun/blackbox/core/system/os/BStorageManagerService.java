package top.niunaijun.blackbox.core.system.os;

import android.net.Uri;
import android.os.Process;
import android.os.RemoteException;
import android.os.storage.StorageVolume;

import java.io.File;

import black.android.os.storage.BRStorageManager;
import black.android.os.storage.BRStorageVolume;
import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.core.env.BEnvironment;
import top.niunaijun.blackbox.core.system.ISystemService;
import top.niunaijun.blackbox.core.system.user.BUserHandle;
import top.niunaijun.blackbox.fake.provider.FileProvider;
import top.niunaijun.blackbox.proxy.ProxyManifest;
import top.niunaijun.blackbox.utils.compat.BuildCompat;

/**
 * Created by Milk on 4/10/21.
 * * ∧＿∧
 * (`･ω･∥
 * 丶　つ０
 * しーＪ
 * 此处无Bug
 */
public class BStorageManagerService extends IBStorageManagerService.Stub implements ISystemService {
    private static final BStorageManagerService sService = new BStorageManagerService();

    public static BStorageManagerService get() {
        return sService;
    }

    public BStorageManagerService() {
    }

    @Override
    public StorageVolume[] getVolumeList(int uid, String packageName, int flags, int userId) throws RemoteException {
        try {
            StorageVolume primary = null;
            if (android.os.Build.VERSION.SDK_INT >= 24) {
                android.os.storage.StorageManager sm = (android.os.storage.StorageManager)
                        BlackBoxCore.getContext().getSystemService(android.content.Context.STORAGE_SERVICE);
                if (sm != null) primary = sm.getPrimaryStorageVolume();
            }
            if (primary == null) {
                StorageVolume[] volumes = BRStorageManager.get().getVolumeList(BUserHandle.getUserId(Process.myUid()), flags);
                if (volumes == null || volumes.length == 0) return null;
                primary = volumes[0];
            }
            // Do not mutate a cached service volume.
            android.os.Parcel parcel = android.os.Parcel.obtain();
            try {
                primary.writeToParcel(parcel,0);
                parcel.setDataPosition(0);
                primary = StorageVolume.CREATOR.createFromParcel(parcel);
            } finally { parcel.recycle(); }
            File visible = new File("/storage/emulated/0");
            BRStorageVolume.get(primary)._set_mPath(visible);
            if (BuildCompat.isPie()) BRStorageVolume.get(primary)._set_mInternalPath(visible);
            return new StorageVolume[]{primary};
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    @Override
    public Uri getUriForFile(String file) throws RemoteException {
        return FileProvider.getUriForFile(BlackBoxCore.getContext(), ProxyManifest.getProxyFileProvider(), new File(file));
    }

    @Override
    public void systemReady() {

    }
}
