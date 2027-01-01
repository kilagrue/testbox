package top.niunaijun.blackbox.storage;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import java.io.*;
import java.util.*;
import top.niunaijun.blackbox.core.env.BEnvironment;

/** Only issued copies can be opened. Never accept a caller-provided file path. */
public final class VirtualFiles extends ContentProvider {
    static File checked(File root, File f) throws IOException {
        File canonical=f.getCanonicalFile();
        String base=root.getCanonicalPath();
        if (!canonical.equals(root.getCanonicalFile()) && !canonical.getPath().startsWith(base+"/"))
            throw new IOException("Outside virtual disk");
        return canonical;
    }

    static File create(File dir,String name,boolean folder) throws IOException {
        if (name==null || name.trim().isEmpty() || name.equals(".") || name.equals("..")
                || name.contains("/") || name.contains("\\") || name.indexOf(0)>=0)
            throw new IOException("Invalid file name");
        int dot=name.lastIndexOf('.');
        if (folder || dot<=0) dot=name.length();
        for(int n=0;n<10000;n++) {
            String candidate=n==0?name:name.substring(0,dot)+" ("+n+")"+name.substring(dot);
            File next=checked(dir,new File(dir,candidate));
            if(folder?next.mkdir():next.createNewFile()) return next;
            if(!next.exists()) throw new IOException("Cannot create file");
        }
        throw new IOException("Too many copies");
    }

    static String type(File f) {
        String n=f.getName();
        String mime=MimeTypeMap.getSingleton().getMimeTypeFromExtension(n.substring(n.lastIndexOf('.')+1).toLowerCase(Locale.ROOT));
        return mime==null?"application/octet-stream":mime;
    }

    static Uri issue(Context c,File file,String mime) throws IOException {
        File dir=new File(BEnvironment.getSystemDir(),"documents");
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) throw new IOException();
        String token=UUID.randomUUID().toString();
        try(DataOutputStream out=new DataOutputStream(new FileOutputStream(new File(dir,token)))) {
            out.writeUTF(file.getCanonicalPath());
            out.writeUTF(mime==null || mime.contains("*")?type(file):mime);
        }
        return new Uri.Builder().scheme("content").authority(c.getPackageName()+".copies")
                .appendPath(token).appendPath(file.getName()).build();
    }

    private File resolve(Uri uri,String[] mime) throws FileNotFoundException {
        List<String> parts=uri.getPathSegments();
        if(parts.size()!=2 || !parts.get(0).matches("[0-9a-f-]{36}")) throw new FileNotFoundException();
        File id=new File(new File(BEnvironment.getSystemDir(),"documents"),parts.get(0));
        try(DataInputStream in=new DataInputStream(new FileInputStream(id))) {
            File f=checked(BEnvironment.getVirtualRoot(),new File(in.readUTF()));
            if(!f.isFile() || !f.getName().equals(parts.get(1))) throw new IOException();
            if(mime!=null) mime[0]=in.readUTF();
            return f;
        } catch(IOException e) { throw new FileNotFoundException(); }
    }
    public boolean onCreate(){return true;}
    public ParcelFileDescriptor openFile(Uri u,String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(resolve(u,null),ParcelFileDescriptor.parseMode(mode));
    }
    public String getType(Uri u) {
        String[] t=new String[1];
        try { resolve(u,t);return t[0]; } catch(IOException e){return null;}
    }
    public Cursor query(Uri u,String[] columns,String selection,String[] args,String sort) {
        if(columns==null) columns=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor result=new MatrixCursor(columns);
        try {
            File f=resolve(u,null);
            MatrixCursor.RowBuilder row=result.newRow();
            for(String key:columns) {
                if(OpenableColumns.DISPLAY_NAME.equals(key)) row.add(f.getName());
                else if(OpenableColumns.SIZE.equals(key)) row.add(f.length());
                else row.add(null);
            }
        } catch(IOException ignored) {}
        return result;
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
    public int delete(Uri u,String s,String[] a){
        try {return resolve(u,null).delete()?1:0;} catch(IOException e){return 0;}
    }
}
