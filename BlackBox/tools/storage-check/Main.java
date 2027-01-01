package top.rebuild.storagecheck;

import android.app.Activity;
import android.os.*;
import android.content.*;
import android.database.sqlite.SQLiteDatabase;
import android.database.Cursor;
import android.widget.*;
import android.net.Uri;
import android.provider.MediaStore;
import java.io.*;
import java.util.UUID;

public class Main extends Activity {
    private final StringBuilder report = new StringBuilder();
    private TextView text;
    private Button run;
    private final String nonce="bb-"+UUID.randomUUID();
    private interface Step { String perform() throws Exception; }
    private void test(String label, Step step) {
        String value;
        try {value="通过  "+label+"  "+step.perform();}
        catch(Exception | LinkageError e) {value="失败  "+label+"  "+e;}
        synchronized(report){report.append(value).append("\n\n");}
        runOnUiThread(()->{ synchronized(report){text.setText(report.toString());} });
    }
    private Button button(LinearLayout parent,String label,Runnable handler) {
        Button b=new Button(this); b.setText(label); b.setOnClickListener(v->handler.run()); parent.addView(b); return b;
    }
    public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(12*getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);
        TextView title=new TextView(this); title.setText("分身路径检测  ·  Android "+Build.VERSION.SDK_INT+
                "\n请在分身内运行。使用随机临时文件，不上传数据。文件选择测试请用非敏感文件。");box.addView(title);
        run=button(box,"检测目录与读写",()->{
            run.setEnabled(false);
            new Thread(()->{try {check();}finally{runOnUiThread(()->run.setEnabled(true));}}).start();
        });
        button(box,"选择文件并读取一个字节",()->test("选择器启动",()->{
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),50);
            return "";
        }));
        button(box,"复制报告",()->{
            synchronized(report) {
                ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("StorageCheck",report.toString()));
            }
            Toast.makeText(this,"已复制",Toast.LENGTH_SHORT).show();
        });
        ScrollView scroll=new ScrollView(this);text=new TextView(this);text.setTextIsSelectable(true); scroll.addView(text);
        box.addView(scroll,new LinearLayout.LayoutParams(-1,0,1)); setContentView(box);
    }
    protected void onActivityResult(int code,int status,Intent data) {
        super.onActivityResult(code,status,data);
        if(code!=50 || status!=RESULT_OK || data==null || data.getData()==null)return;
        Uri u=data.getData();
        new Thread(()->test("选择器副本 "+u.getAuthority(),()->{
            if(!String.valueOf(u.getAuthority()).matches("top\\.rebuild\\.blackboxa(32|64)\\.copies"))
                throw new IOException("未返回分身副本，已停止读取");
            try(InputStream in=getContentResolver().openInputStream(u)){in.read();}
            return "可读取";
        })).start();
    }
    private String io(File parent,File other) throws Exception {
        if(parent==null)throw new IOException("目录为空");
        File file=new File(parent,nonce);
        if(!file.createNewFile())throw new IOException("创建失败 "+parent);
        try {
            try(FileOutputStream out=new FileOutputStream(file)){out.write(73);}
            File check=other==null?file:new File(other,nonce);
            try(FileInputStream in=new FileInputStream(check)){if(in.read()!=73)throw new IOException("内容不一致");}
            if(!file.exists()) throw new IOException("文件状态与读取结果不符");
            return parent+" → "+file.getCanonicalFile().getParent();
        } finally {if(!file.delete()) throw new IOException("清理失败 "+file);}
    }
    private void check(){
        synchronized(report){report.setLength(0);report.append("SDK ").append(Build.VERSION.SDK_INT).append("\n");}
        test("内部 files",()->io(getFilesDir(),null));
        test("内部 cache",()->io(getCacheDir(),null));
        test("内部别名",()->io(getFilesDir(),new File("/data/data/"+getPackageName()+"/files")));
        test("应用外部 files",()->io(getExternalFilesDir(null),null));
        test("应用外部 cache",()->io(getExternalCacheDir(),null));
        test("SQLite",()->{
            String name=nonce+".db";
            try(SQLiteDatabase db=openOrCreateDatabase(name,0,null)){
                db.execSQL("CREATE TABLE probe(n INTEGER)");
                db.execSQL("INSERT INTO probe VALUES(73)");
                try(Cursor c=db.rawQuery("SELECT n FROM probe",null)){
                    if(!c.moveToFirst()||c.getInt(0)!=73)throw new IOException();
                }
                return db.getPath();
            } finally {deleteDatabase(name);}
        });
        test("主卷",()->io(Environment.getExternalStorageDirectory(),null));
        for(String d:new String[]{"Download","Documents","Pictures","DCIM","Music"})
            test(d,()->io(Environment.getExternalStoragePublicDirectory(d),new File("/sdcard/"+d)));
        for(String alias:new String[]{"/sdcard","/storage/emulated/0","/storage/self/primary","/mnt/sdcard"})
            test(alias,()->io(new File(alias),new File("/sdcard")));
        test("创建子目录",()->{
            File dir=new File("/sdcard/"+nonce);
            if(!dir.mkdir())throw new IOException("mkdir failed");
            try{return io(dir,null);}finally{if(!dir.delete())throw new IOException("目录清理失败");}
        });
        test("媒体查询",()->{
            try(Cursor c=getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,new String[]{"_id"},"1=0",null,null)){
                if(c==null) throw new IOException("未提供媒体查询");return "提供者已响应";
            }
        });
    }
}
