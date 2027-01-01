package top.niunaijun.blackbox.storage;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.util.*;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.core.env.BEnvironment;

/** Process-local collection over virtual public folders. Never forward to device MediaStore. */
public final class VirtualMedia extends ContentProvider {
    private static final String[] DEFAULT={"_id","_display_name","_data","mime_type","_size","date_modified","relative_path"};
    private static final List<String> PUBLIC=Arrays.asList("DCIM","Pictures","Movies","Music","Documents",
            "Download","Recordings","Ringtones","Alarms","Notifications","Audiobooks","Podcasts");
    private File root;
    private final Map<Long,File> index=new HashMap<>();

    @Override public boolean onCreate(){
        root=BEnvironment.getExternalUserDir(BActivityThread.getUserId());
        return true;
    }
    private static String collection(Uri uri){
        List<String> p=uri.getPathSegments();
        if(!"media".equals(uri.getAuthority()) || p.size()<2 ||
                !("external".equals(p.get(0)) || "external_primary".equals(p.get(0)))) return "";
        String kind=p.get(1);
        if("file".equals(kind)||"downloads".equals(kind))return kind;
        if(p.size()>2 && "media".equals(p.get(2)) &&
                ("images".equals(kind)||"audio".equals(kind)||"video".equals(kind)))return kind;
        return "";
    }
    private static boolean accepts(String kind,File f,String rel){
        switch(kind){
            case "downloads":return rel.startsWith("Download/");
            case "file":return true;
            case "images":return VirtualFiles.type(f).startsWith("image/");
            case "video":return VirtualFiles.type(f).startsWith("video/");
            case "audio":return VirtualFiles.type(f).startsWith("audio/");
            default:return false;
        }
    }
    private static long key(String rel){
        long value=1125899906842597L;
        for(int i=0;i<rel.length();i++)value=31*value+rel.charAt(i);
        return value & Long.MAX_VALUE;
    }
    private String relative(File f) throws IOException {
        File canonical=VirtualFiles.checked(root,f);
        if(!canonical.equals(f) || f.equals(root))throw new IOException();
        String rel=f.getAbsolutePath().substring(root.getAbsolutePath().length()+1);
        String[] parts=rel.split("/");
        if(!PUBLIC.contains(parts[0]) || (parts.length>1 && parts[0].equals("Download") &&
                (parts[1].equalsIgnoreCase("BlackBox32") || parts[1].equalsIgnoreCase("BlackBox64"))))
            throw new IOException();
        return rel;
    }
    private void scan(){
        index.clear();
        ArrayDeque<File> dirs=new ArrayDeque<>();
        for(String dir:PUBLIC)dirs.add(new File(root,dir));
        int budget=10000;
        while(!dirs.isEmpty() && budget>0) {
            File dir=dirs.removeFirst();
            File[] entries=dir.listFiles();
            if(entries==null)continue;
            for(File f:entries) {
                if(--budget<0)break;
                if(f.getName().startsWith("."))continue;
                try {
                    String rel=relative(f);
                    if(f.isDirectory())dirs.addLast(f);
                    else if(f.isFile())index.put(key(rel),f);
                }catch(IOException ignored){}
            }
        }
    }
    @Override public synchronized Cursor query(Uri uri,String[] projection,String where,String[] args,String order){
        String[] columns=projection==null?DEFAULT:projection;
        MatrixCursor c=new MatrixCursor(columns);
        String kind=collection(uri);
        if(kind.isEmpty() || "1=0".equals(where))return c;
        String wanted=uri.getLastPathSegment();
        if(!wanted.matches("[0-9]+"))wanted=null;
        if(where!=null && !where.trim().isEmpty()){
            if(!where.replace(" ","").equals("_id=?") || args==null || args.length!=1)return c;
            if(wanted!=null && !wanted.equals(args[0]))return c;
            wanted=args[0];
        }
        scan();
        for(Map.Entry<Long,File> entry:index.entrySet()){
            File f=entry.getValue();
            if(wanted!=null && !wanted.equals(entry.getKey().toString()))continue;
            try {
                String rel=relative(f);
                if(!accepts(kind,f,rel))continue;
                MatrixCursor.RowBuilder row=c.newRow();
                for(String col:columns){
                    switch(col){
                        case "_id":row.add(entry.getKey());break;
                        case "_display_name":case "title":row.add(f.getName());break;
                        case "_data":row.add("/storage/emulated/0/"+rel);break;
                        case "_size":row.add(f.length());break;
                        case "mime_type":row.add(VirtualFiles.type(f));break;
                        case "relative_path":row.add(rel.substring(0,rel.lastIndexOf('/')+1));break;
                        case "date_modified":case "date_added":row.add(f.lastModified()/1000);break;
                        case "is_pending":row.add(0);break;
                        default:row.add(null);
                    }
                }
            }catch(IOException ignored){}
        }
        return c;
    }
    private synchronized File item(Uri uri) throws FileNotFoundException {
        try {
            long id=ContentUris.parseId(uri);
            if(!index.containsKey(id))scan();
            File f=index.get(id);
            if(f!=null && f.isFile() && accepts(collection(uri),f,relative(f)))return f;
        }catch(IOException|IllegalArgumentException ignored){}
        throw new FileNotFoundException();
    }
    @Override public String getType(Uri uri){
        try{return VirtualFiles.type(item(uri));}catch(IOException e){return null;}
    }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        return ParcelFileDescriptor.open(item(uri),ParcelFileDescriptor.parseMode(mode));
    }
    @Override public synchronized Uri insert(Uri uri,ContentValues values){
        String kind=collection(uri);
        if(kind.isEmpty() || values==null)return null;
        String dir=values.getAsString("relative_path"),name=values.getAsString("_display_name");
        if(dir==null) {
            switch(kind){
                case "images":dir="Pictures";break;
                case "video":dir="Movies";break;
                case "audio":dir="Music";break;
                default:dir="Download";
            }
        }
        if(dir.startsWith("/") || dir.contains("..") || dir.contains("\\"))return null;
        try {
            File folder=new File(root,dir);
            relative(folder);
            if(!folder.isDirectory() && !folder.mkdirs())return null;
            File f=VirtualFiles.create(folder,name,false);
            String rel=relative(f);
            if(!accepts(kind,f,rel)){f.delete();return null;}
            long id=key(rel);
            index.put(id,f);
            return ContentUris.withAppendedId(uri,id);
        }catch(IOException e){return null;}
    }
    @Override public int update(Uri uri,ContentValues values,String where,String[] args){return 0;}
    @Override public int delete(Uri uri,String where,String[] args){return 0;}
}
