package top.niunaijun.blackbox.storage;

import android.content.Context;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsProvider;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import java.io.*;
import java.util.UUID;
import top.niunaijun.blackbox.core.env.BEnvironment;

/** Document IDs are scoped to a previously copied directory. */
public class CopyTree extends DocumentsProvider {
    static Uri issue(Context c,File folder) throws IOException {
        File ids=new File(BEnvironment.getSystemDir(),"trees");
        if(!ids.isDirectory() && !ids.mkdirs())throw new IOException();
        String token=UUID.randomUUID().toString();
        try(DataOutputStream out=new DataOutputStream(new FileOutputStream(new File(ids,token)))) {
            out.writeUTF(folder.getCanonicalPath());
        }
        return DocumentsContract.buildTreeDocumentUri(c.getPackageName()+".trees",token);
    }
    protected File base(String token) throws IOException {
        if(!token.matches("[0-9a-f-]{36}"))throw new IOException();
        File id=new File(new File(BEnvironment.getSystemDir(),"trees"),token);
        try(DataInputStream in=new DataInputStream(new FileInputStream(id))) {
            return VirtualFiles.checked(BEnvironment.getVirtualRoot(),new File(in.readUTF()));
        }
    }
    private File resolve(String id) throws FileNotFoundException {
        try {
            String[] split=id.split("/",2);
            File root=base(split[0]);
            File f=split.length==1?root:VirtualFiles.checked(root,new File(root,split[1]));
            if(!f.exists())throw new IOException();
            return f;
        } catch(IOException e){throw new FileNotFoundException();}
    }
    @Override public boolean onCreate(){return true;}
    @Override public Cursor queryRoots(String[] cols) {
        return new MatrixCursor(cols==null?new String[]{Root.COLUMN_ROOT_ID,Root.COLUMN_DOCUMENT_ID,Root.COLUMN_FLAGS,Root.COLUMN_TITLE}:cols);
    }
    @Override public boolean isChildDocument(String parent,String child) {
        try {return child.startsWith(parent+"/") && resolve(child).getPath().startsWith(resolve(parent).getPath()+"/");}
        catch(IOException e){return false;}
    }
    private MatrixCursor cursor(String[] cols) {
        return new MatrixCursor(cols==null?new String[]{Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED,Document.COLUMN_FLAGS}:cols);
    }
    private void add(MatrixCursor c,String id) throws FileNotFoundException {
        File f=resolve(id);
        int flags=f.isDirectory()?Document.FLAG_DIR_SUPPORTS_CREATE:Document.FLAG_SUPPORTS_WRITE;
        if(id.contains("/")) flags|=Document.FLAG_SUPPORTS_DELETE|Document.FLAG_SUPPORTS_RENAME;
        c.newRow().add(Document.COLUMN_DOCUMENT_ID,id).add(Document.COLUMN_DISPLAY_NAME,f.getName())
            .add(Document.COLUMN_MIME_TYPE,f.isDirectory()?Document.MIME_TYPE_DIR:VirtualFiles.type(f))
            .add(Document.COLUMN_SIZE,f.length()).add(Document.COLUMN_LAST_MODIFIED,f.lastModified()).add(Document.COLUMN_FLAGS,flags);
    }
    @Override public Cursor queryDocument(String id,String[] cols) throws FileNotFoundException {
        MatrixCursor c=cursor(cols);add(c,id);return c;
    }
    @Override public Cursor queryChildDocuments(String id,String[] cols,String sort) throws FileNotFoundException {
        MatrixCursor c=cursor(cols);
        String[] names=resolve(id).list();
        if(names!=null)for(String name:names)try{add(c,id+"/"+name);}catch(FileNotFoundException ignored){}
        return c;
    }
    @Override public ParcelFileDescriptor openDocument(String id,String mode,CancellationSignal signal) throws FileNotFoundException {
        return ParcelFileDescriptor.open(resolve(id),ParcelFileDescriptor.parseMode(mode));
    }
    @Override public String createDocument(String parent,String type,String name) throws FileNotFoundException {
        try {return parent+"/"+VirtualFiles.create(resolve(parent),name,Document.MIME_TYPE_DIR.equals(type)).getName();}
        catch(IOException e){throw new FileNotFoundException();}
    }
    @Override public void deleteDocument(String id) throws FileNotFoundException {
        if(!id.contains("/") || !resolve(id).delete())throw new FileNotFoundException();
    }
    @Override public String renameDocument(String id,String name) throws FileNotFoundException {
        if(!id.contains("/") || name.isEmpty() || name.contains("/") || name.equals(".") || name.equals(".."))
            throw new FileNotFoundException();
        File f=resolve(id),dest=new File(f.getParentFile(),name);
        if(dest.exists() || !f.renameTo(dest))throw new FileNotFoundException();
        return id.substring(0,id.lastIndexOf('/')+1)+name;
    }
}
