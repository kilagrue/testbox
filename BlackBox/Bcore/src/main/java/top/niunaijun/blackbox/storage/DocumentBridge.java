package top.niunaijun.blackbox.storage;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.core.env.BEnvironment;

/** Runs in the host process. No original document grants are returned to guests. */
public final class DocumentBridge extends Activity {
    private static final String PHOTO="android.provider.action.PICK_IMAGES";
    private static final int OPEN=113;
    private File volume;

    public static Intent wrap(Intent original) {
        Intent req=original;
        if (Intent.ACTION_CHOOSER.equals(req.getAction())) {
            Intent nested=req.getParcelableExtra(Intent.EXTRA_INTENT);
            if(nested==null) return null;
            req=nested;
        }
        String a=req.getAction();
        if (!Intent.ACTION_GET_CONTENT.equals(a) && !Intent.ACTION_OPEN_DOCUMENT.equals(a)
                && !Intent.ACTION_CREATE_DOCUMENT.equals(a) && !Intent.ACTION_OPEN_DOCUMENT_TREE.equals(a)
                && !PHOTO.equals(a) && !(Intent.ACTION_PICK.equals(a) &&
                ("media".equals(req.getData()==null?null:req.getData().getAuthority()) ||
                        (req.getType()!=null && (req.getType().startsWith("image/") || req.getType().startsWith("video/")))))) return null;
        String type=req.getType();
        if (type==null && Intent.ACTION_PICK.equals(a))
            type=req.getDataString()!=null && req.getDataString().contains("video")?"video/*":"image/*";
        return new Intent().setClassName(BlackBoxCore.getHostPkg(),DocumentBridge.class.getName())
                .putExtra("limit",req.getIntExtra("android.provider.extra.PICK_IMAGES_MAX",2)).putExtra("user",BActivityThread.getUserId()).putExtra("operation",a)
                .putExtra("mime",type).putExtra("types",req.getStringArrayExtra(Intent.EXTRA_MIME_TYPES))
                .putExtra("title",req.getStringExtra(Intent.EXTRA_TITLE))
                .putExtra("multi",req.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE,false)
                        || req.getIntExtra("android.provider.extra.PICK_IMAGES_MAX",1)>1);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setResult(RESULT_CANCELED);
        int id=getIntent().getIntExtra("user",-1);
        if(id<0){finish();return;}
        volume=BEnvironment.getExternalUserDir(id);
        String action=getIntent().getStringExtra("operation");
        if(Intent.ACTION_CREATE_DOCUMENT.equals(action)) { save();return; }
        if(state!=null) return;
        Intent open;
        if(Intent.ACTION_OPEN_DOCUMENT_TREE.equals(action)) {
            open=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        } else {
            String mime=getIntent().getStringExtra("mime");
            open=new Intent(PHOTO.equals(action) ? PHOTO : Intent.ACTION_OPEN_DOCUMENT)
                    .setType(mime==null?"*/*":mime).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,getIntent().getBooleanExtra("multi",false));
            if(!PHOTO.equals(action)) open.addCategory(Intent.CATEGORY_OPENABLE);
            else if(getIntent().getBooleanExtra("multi",false) && android.os.Build.VERSION.SDK_INT>=33)
                open.putExtra("android.provider.extra.PICK_IMAGES_MAX",getIntent().getIntExtra("limit",2));
            String[] types=getIntent().getStringArrayExtra("types");
            if(types!=null)open.putExtra(Intent.EXTRA_MIME_TYPES,types);
        }
        try { startActivityForResult(open,OPEN); }
        catch(ActivityNotFoundException e){ fail(); }
    }

    private void save() {
        String[] dirs={"Download","Documents","Pictures","DCIM","Movies","Music"};
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        Spinner location=new Spinner(this);
        location.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,dirs));
        EditText name=new EditText(this);
        name.setSingleLine();
        String title=getIntent().getStringExtra("title");
        name.setText(title==null?"document":title);
        box.addView(location);box.addView(name);
        new AlertDialog.Builder(this).setTitle("保存到分身虚拟磁盘").setView(box)
                .setOnCancelListener(d->finish()).setNegativeButton(android.R.string.cancel,(d,i)->finish())
                .setPositiveButton(android.R.string.ok,(d,i)->{
                    try {
                        File dir=VirtualFiles.checked(volume,new File(volume,dirs[location.getSelectedItemPosition()]));
                        if(!dir.isDirectory() && !dir.mkdirs()) throw new IOException();
                        File created=VirtualFiles.create(dir,name.getText().toString(),false);
                        done(Collections.singletonList(VirtualFiles.issue(this,created,getIntent().getStringExtra("mime"))));
                    } catch(Exception e){fail();}
                }).show();
    }

    private void done(List<Uri> uris) {
        Intent result=new Intent().setData(uris.get(0));
        if(uris.size()>1) {
            ClipData clip=ClipData.newRawUri("Virtual copies",uris.get(0));
            for(int i=1;i<uris.size();i++) clip.addItem(new ClipData.Item(uris.get(i)));
            result.setClipData(clip);
        }
        setResult(RESULT_OK,result);
        finish();
    }
    private void fail() {
        Toast.makeText(this,"分身文件操作失败，请检查授权和可用空间",Toast.LENGTH_LONG).show();
        finish();
    }

    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if(code!=OPEN || result!=RESULT_OK || data==null){finish();return;}
        if(Intent.ACTION_OPEN_DOCUMENT_TREE.equals(getIntent().getStringExtra("operation"))) {
            Uri tree=data.getData();
            if(tree==null){finish();return;}
            new AlertDialog.Builder(this).setMessage("将所选目录及子目录复制到分身磁盘？最多 1000 项，原目录不会同步。")
                    .setOnCancelListener(d->finish()).setNegativeButton(android.R.string.cancel,(d,i)->finish())
                    .setPositiveButton(android.R.string.ok,(d,i)->copy(Collections.singletonList(tree),true)).show();
            return;
        }
        List<Uri> docs=new ArrayList<>();
        if(data.getClipData()!=null) {
            for(int i=0;i<data.getClipData().getItemCount();i++)docs.add(data.getClipData().getItemAt(i).getUri());
        } else if(data.getData()!=null)docs.add(data.getData());
        if(docs.isEmpty()){finish();return;}
        copy(docs,false);
    }

    private void copy(List<Uri> docs,boolean tree) {
        ProgressDialog progress=new ProgressDialog(this);
        progress.setMessage("正在复制到分身磁盘…");
        progress.setOnCancelListener(d->{cancelled=true;finish();});
        progress.show();
        new Thread(()->{
            List<Uri> results=new ArrayList<>();
            try {
                File base=VirtualFiles.checked(volume,new File(volume,"Download/Imported"));
                if(!base.isDirectory() && !base.mkdirs()) throw new IOException();
                for(Uri uri:docs) {
                    if(uri==null || !"content".equals(uri.getScheme()) ||
                       uri.getAuthority()==null || uri.getAuthority().startsWith(getPackageName()+".")) throw new IOException();
                    if(tree) {
                        File folder=VirtualFiles.create(base,"Imported",true);
                        created.add(folder);
                        copyTree(uri,DocumentsContract.getTreeDocumentId(uri),folder,0);
                        results.add(CopyTree.issue(this,folder));
                    } else {
                        String name="document";
                        try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
                            if(c!=null && c.moveToFirst() && !c.isNull(0)) name=c.getString(0);
                        }
                        File target=base;
                        if ("com.android.externalstorage.documents".equals(uri.getAuthority())
                                && DocumentsContract.isDocumentUri(this,uri)) {
                            String id=DocumentsContract.getDocumentId(uri);
                            int slash=id.lastIndexOf('/');
                            if(id.startsWith("primary:") && slash>8) {
                                String sub=id.substring(8,slash);
                                if(!sub.contains("..") && !sub.startsWith("/") && !sub.toLowerCase(Locale.ROOT).startsWith("android") && !sub.toLowerCase(Locale.ROOT).startsWith("download/blackbox")) {
                                    target=VirtualFiles.checked(volume,new File(volume,sub));
                                    if(!target.isDirectory() && !target.mkdirs())throw new IOException();
                                }
                            }
                        }
                        results.add(VirtualFiles.issue(this,copyOne(uri,target,name),getContentResolver().getType(uri)));
                    }
                }
            } catch(Exception error) {
                for(int i=created.size()-1;i>=0;i--) created.get(i).delete();
                results.clear();
            }
            runOnUiThread(()->{
                if(isFinishing() || isDestroyed())return;
                progress.dismiss();
                if(results.isEmpty())fail();else done(results);
            });
        }).start();
    }
    private volatile boolean cancelled;
    private final List<File> created=new ArrayList<>();
    private int count;
    private void copyTree(Uri tree,String id,File dir,int depth) throws IOException {
        if(depth>32 || cancelled)throw new IOException();
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
        try(Cursor c=getContentResolver().query(children,new String[]{"document_id","_display_name","mime_type"},null,null,null)) {
            if(c==null)throw new IOException();
            while(c.moveToNext()) {
                if(++count>1000 || cancelled)throw new IOException();
                String child=c.getString(0),name=c.getString(1);
                if(DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))) {
                    File next=VirtualFiles.create(dir,name,true);
                    created.add(next);
                    copyTree(tree,child,next,depth+1);
                } else copyOne(DocumentsContract.buildDocumentUriUsingTree(tree,child),dir,name);
            }
        }
    }
    private File copyOne(Uri uri,File dir,String name) throws IOException {
        File dest=VirtualFiles.create(dir,name,false);
        created.add(dest);
        try(InputStream in=getContentResolver().openInputStream(uri); OutputStream out=new FileOutputStream(dest)) {
            if(in==null)throw new IOException();
            byte[] buffer=new byte[65536];
            int n;
            while((n=in.read(buffer))!=-1) {
                if(cancelled || dir.getUsableSpace()<16777216L) throw new IOException();
                out.write(buffer,0,n);
            }
        }
        return dest;
    }
}
