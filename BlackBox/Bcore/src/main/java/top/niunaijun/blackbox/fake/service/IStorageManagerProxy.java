package top.niunaijun.blackbox.fake.service;

import android.os.IInterface;
import java.io.File;
import top.niunaijun.blackbox.core.IOCore;
import top.niunaijun.blackbox.core.env.BEnvironment;
import top.niunaijun.blackbox.core.env.StoragePaths;
import android.os.storage.StorageVolume;

import java.lang.reflect.Method;

import black.android.os.BRServiceManager;
import black.android.os.mount.BRIMountServiceStub;
import black.android.os.storage.BRIStorageManagerStub;
import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;
import top.niunaijun.blackbox.fake.hook.MethodHook;
import top.niunaijun.blackbox.fake.hook.ProxyMethod;
import top.niunaijun.blackbox.utils.compat.BuildCompat;

/**
 * Created by Milk on 4/10/21.
 * * ∧＿∧
 * (`･ω･∥
 * 丶　つ０
 * しーＪ
 * 此处无Bug
 */
public class IStorageManagerProxy extends BinderInvocationStub {

    public IStorageManagerProxy() {
        super(BRServiceManager.get().getService("mount"));
    }

    @Override
    protected Object getWho() {
        IInterface mount;
        if (BuildCompat.isOreo()) {
            mount = BRIStorageManagerStub.get().asInterface(BRServiceManager.get().getService("mount"));
        } else {
            mount = BRIMountServiceStub.get().asInterface(BRServiceManager.get().getService("mount"));
        }
        return mount;
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService("mount");
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }

    @ProxyMethod("getVolumeList")
    public static class GetVolumeList extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            if (BActivityThread.getAppConfig() == null) return method.invoke(who,args);
            int flags = args != null && args.length>2 && args[2] instanceof Integer ? (int)args[2] : 0;
            StorageVolume[] volumes=BlackBoxCore.getBStorageManager().getVolumeList(
                    BActivityThread.getBUid(),BActivityThread.getAppPackageName(),flags,BActivityThread.getUserId());
            return volumes==null ? new StorageVolume[0] : volumes;
        }
    }

    @ProxyMethod("mkdirs")
    public static class mkdirs extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            if (args != null && args.length > 0 && args[args.length - 1] instanceof String) {
                String path = (String) args[args.length - 1];
                if (BActivityThread.getAppConfig()==null || path==null) return method.invoke(who,args);
                File root = BEnvironment.getExternalUserDir(BActivityThread.getUserId());
                File dir = new File(IOCore.get().redirectPath(path));
                if (dir.getAbsolutePath().startsWith(root.getAbsolutePath() + "/")) {
                    if (!StoragePaths.ensure(root, dir))
                        throw new SecurityException("Virtual storage directory unavailable");
                    if (method.getReturnType() == Void.TYPE) return null;
                    return 0;
                }
                if (dir.getPath().startsWith("/dev/null/")) throw new SecurityException("Outside virtual disk");
            }
            return method.invoke(who, args);
        }
    }
}
