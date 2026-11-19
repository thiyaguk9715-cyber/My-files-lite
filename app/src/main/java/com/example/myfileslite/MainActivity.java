package com.example.myfileslite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int PICK=41;
    private final int bg=Color.rgb(16,18,27), card=Color.rgb(30,33,49), ink=Color.WHITE, muted=Color.rgb(171,174,190);
    private Uri root;
    private String folder;
    private final ArrayDeque<String> history=new ArrayDeque<>();
    private final ArrayList<Entry> entries=new ArrayList<>();
    private LinearLayout items;
    private TextView heading,count;
    private EditText search;
    private String category="All";
    private Entry clipboard;
    private String sourceParent;
    private boolean moving=false;

    static class Entry {
        String id,name,mime; long bytes; boolean directory;
        Entry(String i,String n,String m,long s) {
            id=i;name=n;mime=m;bytes=s;
            directory=DocumentsContract.Document.MIME_TYPE_DIR.equals(m);
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        SharedPreferences p=getSharedPreferences("saved",0);
        String previous=p.getString("root",null);
        if(previous!=null) {
            try {root=Uri.parse(previous);folder=DocumentsContract.getTreeDocumentId(root);}
            catch(Exception ignored) {root=null;}
        }
        render();
        refresh();
    }
    private int dp(int x) {return (int)(x*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable shape(int color,int radius) {
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private LinearLayout column() {LinearLayout a=new LinearLayout(this);a.setOrientation(1);return a;}
    private LinearLayout row() {LinearLayout a=new LinearLayout(this);a.setGravity(Gravity.CENTER_VERTICAL);return a;}
    private TextView text(String s,int size,boolean bold) {
        TextView t=new TextView(this);t.setText(s);t.setTextColor(ink);t.setTextSize(size);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL);return t;
    }
    private TextView button(String s,Runnable run) {
        TextView t=text(s,13,true);t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12),dp(11),dp(12),dp(11));t.setBackground(shape(card,12));
        t.setOnClickListener(v->run.run());return t;
    }
    private void space(LinearLayout parent,int size) {
        parent.addView(new View(this),new LinearLayout.LayoutParams(1,dp(size)));
    }
    private void render() {
        LinearLayout main=column();main.setPadding(dp(16),dp(14),dp(16),dp(10));
        main.setBackgroundColor(bg);setContentView(main);
        LinearLayout header=row();
        TextView title=text("My Files Lite",26,true);
        header.addView(title,new LinearLayout.LayoutParams(0,dp(50),1));
        header.addView(button("⋮",()->menu()));
        main.addView(header);
        TextView sub=text("Private • Local • Simple",12,false);sub.setTextColor(muted);main.addView(sub);
        space(main,16);
        search=new EditText(this);search.setTextColor(ink);search.setHintTextColor(muted);
        search.setSingleLine(true);search.setTextSize(14);search.setHint("Search in this folder");
        search.setPadding(dp(16),0,dp(16),0);search.setBackground(shape(card,13));
        main.addView(search,new LinearLayout.LayoutParams(-1,dp(50)));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){list();}
            public void afterTextChanged(Editable e){}
        });
        space(main,14);
        HorizontalScrollView strip=new HorizontalScrollView(this);strip.setHorizontalScrollBarEnabled(false);
        LinearLayout cats=row();
        for(String c:new String[]{"All","Images","Videos","Audio","Docs","Archives"}) {
            TextView chip=button(c,()->{category=c;list();});
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-2,dp(42));cp.rightMargin=dp(8);
            cats.addView(chip,cp);
        }
        strip.addView(cats);main.addView(strip);
        space(main,14);
        LinearLayout pick=column();pick.setPadding(dp(15),dp(13),dp(15),dp(13));
        pick.setBackground(shape(card,17));
        pick.addView(text("▣  Folder Access",17,true));
        TextView detail=text("Select a folder to browse your files",12,false);detail.setTextColor(muted);
        pick.addView(detail);space(pick,8);
        pick.addView(button("Choose folder  →",this::choose));
        main.addView(pick);
        space(main,15);
        LinearLayout actions=row();
        heading=text("Files",17,true);
        actions.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        actions.addView(button("↑",this::up));
        actions.addView(button("+ Folder",this::addFolder));
        main.addView(actions);
        count=text("",12,false);count.setTextColor(muted);main.addView(count);
        space(main,8);
        ScrollView scroller=new ScrollView(this);items=column();scroller.addView(items);
        main.addView(scroller,new LinearLayout.LayoutParams(-1,0,1));
        space(main,6);
        LinearLayout footer=row();
        footer.addView(button("Browse",this::choose),new LinearLayout.LayoutParams(0,dp(46),1));
        footer.addView(button("Paste",this::paste),new LinearLayout.LayoutParams(0,dp(46),1));
        main.addView(footer);
    }
    private Uri document(String id) {return DocumentsContract.buildDocumentUriUsingTree(root,id);}
    private void choose() {
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent,PICK);
    }
    @Override protected void onActivityResult(int req,int result,Intent data) {
        super.onActivityResult(req,result,data);
        if(req!=PICK||result!=RESULT_OK||data==null||data.getData()==null)return;
        try {
            Uri selection=data.getData();
            int f=data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            getContentResolver().takePersistableUriPermission(selection,f);
            root=selection;folder=DocumentsContract.getTreeDocumentId(root);
            history.clear();
            getSharedPreferences("saved",0).edit().putString("root",root.toString()).apply();
            refresh();
        }catch(Exception e){fail("Cannot use selected folder",e);}
    }
    private void refresh() {
        entries.clear();
        if(root==null||folder==null) {
            count.setText("Select a folder to begin");heading.setText("Files");list();return;
        }
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(root,folder);
        String[] fields={DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE};
        try(Cursor c=getContentResolver().query(children,fields,null,null,null)) {
            if(c==null)throw new IllegalStateException("Folder cannot be listed");
            while(c.moveToNext()) {
                String id=c.getString(0),name=c.getString(1),mime=c.getString(2);
                long size=c.isNull(3)?-1:c.getLong(3);
                if(id!=null)entries.add(new Entry(id,name==null?"Unnamed":name,
                        mime==null?"application/octet-stream":mime,size));
            }
            Collections.sort(entries,(a,b)->a.directory==b.directory?
                    a.name.compareToIgnoreCase(b.name):(a.directory?-1:1));
            heading.setText(history.isEmpty()?"Selected folder":"Subfolder • "+history.size());
            count.setText(entries.size()+" items  •  Long press for options");
        }catch(Exception e){count.setText("Folder is inaccessible; choose again");fail("Folder read failed",e);}
        list();
    }
    private boolean visible(Entry e,String q) {
        if(!e.name.toLowerCase(Locale.ROOT).contains(q))return false;
        if(e.directory||"All".equals(category))return true;
        String n=e.name.toLowerCase(Locale.ROOT),m=e.mime.toLowerCase(Locale.ROOT);
        switch(category) {
            case "Images":return m.startsWith("image/");
            case "Videos":return m.startsWith("video/");
            case "Audio":return m.startsWith("audio/");
            case "Docs":return m.startsWith("text/")||m.contains("pdf")||n.endsWith(".docx")||n.endsWith(".xlsx");
            case "Archives":return n.endsWith(".zip")||n.endsWith(".rar")||n.endsWith(".7z");
            default:return true;
        }
    }
    private String icon(Entry e) {
        if(e.directory)return "📁";
        if(e.mime.startsWith("image/"))return "🖼";
        if(e.mime.startsWith("video/"))return "🎞";
        if(e.mime.startsWith("audio/"))return "♫";
        return "📄";
    }
    private String size(long n) {
        if(n<0)return "File";if(n<1024)return n+" B";
        if(n<1048576)return String.format(Locale.ROOT,"%.1f KB",n/1024.0);
        if(n<1073741824)return String.format(Locale.ROOT,"%.1f MB",n/1048576.0);
        return String.format(Locale.ROOT,"%.2f GB",n/1073741824.0);
    }
    private void list() {
        if(items==null)return;
        items.removeAllViews();
        if(root==null) {empty("Tap Choose folder to get started");return;}
        String q=search.getText().toString().toLowerCase(Locale.ROOT).trim();
        int shown=0;
        for(Entry e:entries) {
            if(!visible(e,q))continue;shown++;
            LinearLayout line=row();line.setPadding(dp(12),dp(11),dp(9),dp(11));
            line.setBackground(shape(card,12));
            TextView emoji=text(icon(e),24,false);
            line.addView(emoji,new LinearLayout.LayoutParams(dp(40),dp(42)));
            LinearLayout labels=column();
            TextView name=text(e.name,14,true);name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            labels.addView(name);
            TextView desc=text(e.directory?"Folder":size(e.bytes),12,false);
            desc.setTextColor(muted);labels.addView(desc);
            line.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            TextView dots=button("⋮",()->options(e));
            line.addView(dots);line.setOnClickListener(v->open(e));
            line.setOnLongClickListener(v->{options(e);return true;});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(7);
            items.addView(line,lp);
        }
        if(shown==0)empty("No files found");
    }
    private void empty(String s) {
        TextView t=text(s,14,false);t.setTextColor(muted);t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12),dp(36),dp(12),dp(36));items.addView(t);
    }
    private void open(Entry e) {
        if(e.directory) {
            history.push(folder);folder=e.id;category="All";search.setText("");refresh();return;
        }
        try {
            Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(document(e.id),e.mime);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i,"Open file"));
        }catch(Exception err){fail("No app can open file",err);}
    }
    private void up() {
        if(history.isEmpty()){toast("Already at selected folder");return;}
        folder=history.pop();category="All";search.setText("");refresh();
    }
    private void options(Entry e) {
        String[] choices={"Open","Copy","Move","Rename","Share","Details","Delete"};
        new AlertDialog.Builder(this).setTitle(e.name).setItems(choices,(dialog,choice)->{
            switch(choice){
                case 0:open(e);break;
                case 1:copy(e,false);break;
                case 2:copy(e,true);break;
                case 3:rename(e);break;
                case 4:share(e);break;
                case 5:new AlertDialog.Builder(this).setTitle(e.name)
                        .setMessage("MIME: "+e.mime+"\nSize: "+size(e.bytes))
                        .setPositiveButton("OK",null).show();break;
                case 6:delete(e);break;
            }
        }).show();
    }
    private void copy(Entry e,boolean move) {
        if(e.directory){toast("Folder copy/move is not available in this version");return;}
        clipboard=e;sourceParent=folder;moving=move;
        toast((move?"Move":"Copy")+" selected. Open destination, then tap Paste.");
    }
    private void paste() {
        if(root==null||folder==null){toast("Choose folder first");return;}
        if(clipboard==null){toast("Choose a file with ⋮, then Copy or Move");return;}
        if(sourceParent.equals(folder)){toast("Open a different destination folder");return;}
        try {
            Uri source=document(clipboard.id),destination=document(folder);
            if(moving){
                Uri result=DocumentsContract.moveDocument(getContentResolver(),source,document(sourceParent),destination);
                if(result==null)throw new IllegalStateException("Move not supported by provider");
            }else{
                Uri created=DocumentsContract.createDocument(getContentResolver(),destination,clipboard.mime,clipboard.name);
                if(created==null)throw new IllegalStateException("Create not supported");
                boolean success=false;
                try(InputStream in=getContentResolver().openInputStream(source);
                    OutputStream out=getContentResolver().openOutputStream(created,"w")) {
                    if(in==null||out==null)throw new IllegalStateException("File stream unavailable");
                    byte[] buffer=new byte[32768];int n;
                    while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
                    out.flush();success=true;
                }finally {
                    if(!success)try{DocumentsContract.deleteDocument(getContentResolver(),created);}catch(Exception ignored){}
                }
            }
            toast(moving?"File moved":"File copied");clipboard=null;refresh();
        }catch(Exception ex){fail("Paste failed",ex);}
    }
    private interface Named {void accept(String name);}
    private void ask(String title,String initial,Named callback) {
        EditText input=new EditText(this);input.setSingleLine(true);input.setText(initial);
        input.setSelection(input.length());
        new AlertDialog.Builder(this).setTitle(title).setView(input)
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Save",(dialog,which)->{
                String name=input.getText().toString().trim();
                if(name.isEmpty()||name.contains("/")){toast("Invalid name");return;}
                callback.accept(name);
            }).show();
    }
    private void addFolder() {
        if(root==null){toast("Choose folder first");return;}
        ask("New folder","New Folder",name->{
            try{
                Uri result=DocumentsContract.createDocument(getContentResolver(),document(folder),
                        DocumentsContract.Document.MIME_TYPE_DIR,name);
                if(result==null)throw new IllegalStateException("Create not supported");
                refresh();
            }catch(Exception e){fail("Could not create folder",e);}
        });
    }
    private void rename(Entry e) {
        ask("Rename",e.name,name->{
            try{
                Uri result=DocumentsContract.renameDocument(getContentResolver(),document(e.id),name);
                if(result==null)throw new IllegalStateException("Rename not supported");
                refresh();
            }catch(Exception ex){fail("Rename failed",ex);}
        });
    }
    private void delete(Entry e) {
        new AlertDialog.Builder(this).setTitle("Delete "+e.name+"?")
            .setMessage("Deletion may be permanent. This app has no recycle bin.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Delete",(dialog,which)->{
                try{
                    if(!DocumentsContract.deleteDocument(getContentResolver(),document(e.id)))
                        throw new IllegalStateException("Delete denied");
                    refresh();
                }catch(Exception ex){fail("Delete failed",ex);}
            }).show();
    }
    private void share(Entry e) {
        if(e.directory){toast("Select a file to share");return;}
        try{
            Intent i=new Intent(Intent.ACTION_SEND);
            i.setType(e.mime);i.putExtra(Intent.EXTRA_STREAM,document(e.id));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i,"Share"));
        }catch(Exception ex){fail("Share failed",ex);}
    }
    private void menu() {
        new AlertDialog.Builder(this).setTitle("My Files Lite")
            .setItems(new String[]{"Select folder","Refresh","About"},(dialog,n)->{
                if(n==0)choose();
                else if(n==1)refresh();
                else new AlertDialog.Builder(this).setTitle("About")
                    .setMessage("Independent, offline file manager demo. Uses Android folder permissions. Search and categories apply to the selected folder. ZIP extract and recycle bin are not included.")
                    .setPositiveButton("OK",null).show();
            }).show();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void fail(String s,Exception e) {android.util.Log.e("MyFilesLite",s,e);toast(s);}
    @Override public void onBackPressed(){if(!history.isEmpty())up();else super.onBackPressed();}
}