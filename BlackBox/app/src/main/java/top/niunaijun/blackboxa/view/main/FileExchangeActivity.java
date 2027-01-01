package top.niunaijun.blackboxa.view.main;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.widget.*;
import java.io.*;
import java.util.*;
import top.niunaijun.blackbox.core.env.BEnvironment;
import top.niunaijun.blackbox.core.env.StoragePaths;

/** Explicit user-selected transfers. Never resolve a document URI to a raw device path. */
public final class FileExchangeActivity extends Activity {
    private static final int IMPORT = 41, EXPORT = 42;
    private File root, current, pending;
    private TextView status;
    private Button add;
    private ListView list;
    private boolean busy;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        int user = getIntent().getIntExtra("user", -1);
        if (user < 0) { finish(); return; }
        root = BEnvironment.getExternalUserDir(user);
        current = root;
        if (saved != null) {
            current = new File(saved.getString("dir", root.getPath()));
            if (saved.containsKey("file")) pending = new File(saved.getString("file"));
        }
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(16 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad,pad,pad,pad);
        status = new TextView(this);
        status.setTextSize(17);
        add = new Button(this);
        add.setText("从手机导入到当前目录");
        add.setOnClickListener(v -> choose(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), IMPORT));
        list = new ListView(this);
        layout.addView(status);
        layout.addView(add);
        layout.addView(list, new LinearLayout.LayoutParams(-1,0,1));
        setContentView(layout);
        showDir();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        b.putString("dir",current.getPath());
        if (pending != null) b.putString("file",pending.getPath());
        super.onSaveInstanceState(b);
    }

    private boolean allowed(File f) {
        try {
            if (f == null || !f.getCanonicalFile().equals(f.getAbsoluteFile())) return false;
            String base = root.getCanonicalPath();
            String path = f.getCanonicalPath();
            return path.equals(base) || (path.startsWith(base + "/") &&
                    !path.equals(base + "/Android") && !path.startsWith(base + "/Android/"));
        } catch (IOException e) { return false; }
    }

    private void showDir() {
        if (!allowed(current) || !StoragePaths.ensure(root,current)) {
            Toast.makeText(this,"目录不可用",Toast.LENGTH_LONG).show();
            finish(); return;
        }
        status.setText("分身文件  /sdcard" + current.getPath().substring(root.getPath().length())
                + "\n点文件导出到手机，返回键回到上级。\n同一用户的分身可共享这些文件。");
        File[] items = current.listFiles(this::allowed);
        if (items == null) { status.setText("无法读取目录"); return; }
        Arrays.sort(items, (a,b) -> a.getName().compareToIgnoreCase(b.getName()));
        ArrayList<String> labels = new ArrayList<>();
        for (File f: items) labels.add((f.isDirectory() ? "📁  " : "     ") + f.getName());
        list.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,labels));
        list.setOnItemClickListener((parent,v,pos,id) -> {
            File f = items[pos];
            if (f.isDirectory()) { current = f; showDir(); }
            else if (f.isFile()) {
                pending = f;
                choose(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream")
                        .putExtra(Intent.EXTRA_TITLE,f.getName()), EXPORT);
            }
        });
    }

    private void choose(Intent intent, int code) {
        try { startActivityForResult(intent.addCategory(Intent.CATEGORY_OPENABLE),code); }
        catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this,"未找到系统文件选择器",Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onBackPressed() {
        if (busy) return;
        if (current.equals(root)) finish();
        else { current = current.getParentFile(); showDir(); }
    }

    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if (result!=RESULT_OK || data==null || data.getData()==null || (code!=IMPORT && code!=EXPORT)) return;
        Uri uri = data.getData();
        if (!"content".equals(uri.getScheme())) return;
        busy=true;
        add.setEnabled(false);
        list.setEnabled(false);
        status.setText("正在传输…");
        new Thread(() -> {
            String message;
            try {
                if (code==IMPORT) receive(uri);
                else {
                    if (!allowed(pending) || !pending.isFile()) throw new IOException("文件不可用");
                    try (InputStream in=new FileInputStream(pending);
                         OutputStream out=getContentResolver().openOutputStream(uri,"wt")) {
                        transfer(in,out);
                    }
                }
                message = code==IMPORT ? "导入成功" : "导出成功";
            } catch (Exception e) { message = "传输失败 " + e.getMessage(); }
            String text=message;
            runOnUiThread(() -> {
                Toast.makeText(getApplicationContext(),text,Toast.LENGTH_LONG).show();
                if (isDestroyed() || isFinishing()) return;
                busy=false;
                pending=null;
                list.setEnabled(true);
                add.setEnabled(true);
                showDir();
            });
        }).start();
    }

    private void receive(Uri uri) throws IOException {
        String name=null;
        try (Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
            if (c!=null && c.moveToFirst()) name=c.getString(0);
        }
        if (name==null || name.isEmpty() || name.contains("/") || name.contains("\\") ||
                name.equals(".") || name.equals("..")) throw new IOException("文件名无效");
        File target=new File(current,name);
        if (!allowed(target) || !target.createNewFile()) throw new IOException("文件已存在或路径不可用");
        try (InputStream in=getContentResolver().openInputStream(uri);
             OutputStream out=new FileOutputStream(target)) {
            transfer(in,out);
        } catch (IOException | RuntimeException e) { target.delete(); throw e; }
    }

    private static void transfer(InputStream in,OutputStream out) throws IOException {
        if (in==null || out==null) throw new IOException("无法打开文件");
        byte[] buf=new byte[65536];
        int count;
        while ((count=in.read(buf))!=-1) out.write(buf,0,count);
    }
}
