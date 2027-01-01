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
            if (!IOCore.get().ready() || BActivityThread.getAppConfig()==null)
                return method.invoke(who,args);
            if (args != null) {
                for (int i=args.length-1;i>=0;i--) {
                    if (!(args[i] instanceof String) || !((String)args[i]).startsWith("/")) continue;
                    if (!IOCore.get().createStorageDir((String)args[i])) break;
                    if (method.getReturnType()==Void.TYPE) return null;
                    if (method.getReturnType()==Boolean.TYPE) return true;
                    return 0;
                }
            }
            throw new SecurityException("Requested virtual directory unavailable");
        }
    }
}
