package top.niunaijun.blackbox.storage;

import android.database.*;
import android.provider.DocumentsContract.Root;
import java.io.*;
import top.niunaijun.blackbox.core.env.BEnvironment;

/** System file manager entry. Access is mediated by Android's DocumentsUI. */
public final class DiskDocuments extends CopyTree {
    @Override protected File base(String token) throws IOException {
        if(!"disk".equals(token)) throw new IOException();
        return BEnvironment.getVirtualRoot();
    }
    @Override public Cursor queryRoots(String[] columns) {
        MatrixCursor c=(MatrixCursor)super.queryRoots(columns);
        c.newRow().add(Root.COLUMN_ROOT_ID,"disk").add(Root.COLUMN_DOCUMENT_ID,"disk")
            .add(Root.COLUMN_FLAGS,Root.FLAG_SUPPORTS_CREATE|Root.FLAG_SUPPORTS_IS_CHILD)
            .add(Root.COLUMN_TITLE,"BlackBox · VirtualDisk").add(Root.COLUMN_MIME_TYPES,"*/*")
            .add(Root.COLUMN_ICON,getContext().getApplicationInfo().icon)
            .add(Root.COLUMN_AVAILABLE_BYTES,BEnvironment.getVirtualRoot().getUsableSpace());
        return c;
    }
}
