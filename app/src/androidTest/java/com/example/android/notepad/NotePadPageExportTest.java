package com.example.android.notepad;

import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.LinearLayout;
import java.io.File;
import java.io.FileOutputStream;
import java.io.ByteArrayOutputStream;

/** Checks actual persisted stationery, migration, complete exports and the system save flow. */
public class NotePadPageExportTest extends ActivityInstrumentationTestCase2<NoteEditor> {
    private NoteEditor editor; private Uri note;
    private boolean hadFont; private int oldFont;
    public NotePadPageExportTest() { super(NoteEditor.class); }
    private void main(Runnable r) {getInstrumentation().runOnMainSync(r); getInstrumentation().waitForIdleSync();}
    @Override protected void setUp() throws Exception {
        super.setUp(); SharedPreferences p=NoteFeatures.preferences(getInstrumentation().getTargetContext());
        hadFont=p.contains("font_index");oldFont=p.getInt("font_index",1);
        ContentValues v=new ContentValues();v.put("title","页面验证笔记");v.put("note","中文正文，保留段落。\n第二行：<&> 与表情😀\n末尾内容");
        note=getInstrumentation().getTargetContext().getContentResolver().insert(NotePad.Notes.CONTENT_URI,v);
        setActivityIntent(new Intent(Intent.ACTION_EDIT,note));editor=getActivity();
        getInstrumentation().waitForIdleSync();main(new Runnable(){@Override public void run(){
            ((android.view.inputmethod.InputMethodManager)editor.getSystemService(android.content.Context.INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(editor.findViewById(R.id.note).getWindowToken(),0);
        }});SystemClock.sleep(250);
    }
    private AccessibilityNodeInfo find(AccessibilityNodeInfo n,String label) {
        if(n==null)return null;
        if(n.isClickable() && (label.contentEquals(n.getContentDescription()==null?"":n.getContentDescription())
                || label.contentEquals(n.getText()==null?"":n.getText())))return n;
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo r=find(n.getChild(i),label);if(r!=null)return r;}return null;
    }
    private AccessibilityNodeInfo described(AccessibilityNodeInfo n,String label) {
        if(n==null)return null;if(label.contentEquals(n.getContentDescription()==null?"":n.getContentDescription()))return n;
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo r=described(n.getChild(i),label);if(r!=null)return r;}return null;
    }
    private void tap(String label) {
        AccessibilityNodeInfo n=null;long end=SystemClock.uptimeMillis()+6000;
        while(n==null && SystemClock.uptimeMillis()<end){n=find(getInstrumentation().getUiAutomation().getRootInActiveWindow(),label);if(n==null)SystemClock.sleep(80);}
        assertNotNull(label,n);assertTrue(label,n.performAction(AccessibilityNodeInfo.ACTION_CLICK));
        getInstrumentation().waitForIdleSync();SystemClock.sleep(220);
    }
    private void shot(String name) throws Exception {
        SystemClock.sleep(200);Bitmap b=getInstrumentation().getUiAutomation().takeScreenshot();
        File folder=new File(editor.getFilesDir(),"page_export_checks");folder.mkdirs();
        try(FileOutputStream out=new FileOutputStream(new File(folder,name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,out);}finally{b.recycle();}
    }
    private int column(String key) {
        Cursor c=editor.getContentResolver().query(note,new String[]{key},null,null,null);
        try{assertTrue(c.moveToFirst());return c.getInt(0);}finally{c.close();}
    }
    private long number(Uri uri,String key) {
        Cursor c=editor.getContentResolver().query(uri,new String[]{key},null,null,null);
        try{assertTrue(c.moveToFirst());return c.getLong(0);}finally{c.close();}
    }
    private View byDescription(View v,String name) {
        if(name.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))return v;
        if(v instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)v;for(int i=0;i<group.getChildCount();i++){
            View r=byDescription(group.getChildAt(i),name);if(r!=null)return r;
        }}return null;
    }
    public void testPaperControlsPersistAndReopen() throws Exception {
        tap("页面调节");shot("页面调节面板");tap("纸张颜色：浅黄");assertEquals(1,column("background"));
        tap("更多纸张风格");shot("内置信纸网格");tap("信纸：绿叶");assertEquals(5,column("paper_style"));
        assertNull("Selecting stationery returns directly to the editor",find(getInstrumentation().getUiAutomation().getRootInActiveWindow(),"关闭页面调节"));
        tap("页面调节");
        assertNull(described(getInstrumentation().getUiAutomation().getRootInActiveWindow(),"纸张质感"));
        assertNull(described(getInstrumentation().getUiAutomation().getRootInActiveWindow(),"页边距"));
        tap("文字颜色：蓝色");assertEquals(4,column("font_color"));
        tap("字号：大");tap("关闭页面调节");shot("蓝色文字与绿叶信纸");
        main(new Runnable(){@Override public void run(){editor.onBackPressed();}});
        final NoteEditor reopened=(NoteEditor)getInstrumentation().startActivitySync(new Intent(Intent.ACTION_EDIT,note,
                getInstrumentation().getTargetContext(),NoteEditor.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        getInstrumentation().waitForIdleSync();editor=reopened;
        assertEquals(5,column("paper_style"));assertEquals(4,column("font_color"));
        main(new Runnable(){@Override public void run(){assertEquals(NoteFeatures.dp(editor,NoteFeatures.PAGE_INSET_DP),editor.findViewById(R.id.note).getPaddingLeft());
            assertEquals(NoteFeatures.TEXT_COLORS[4],((EditText)editor.findViewById(R.id.note)).getCurrentTextColor());
            assertEquals(NoteFeatures.TEXT_COLORS[4],((EditText)editor.findViewById(R.id.note_title)).getCurrentTextColor());}});
    }
    public void testImageAndTextFormatsAndCompleteLongImage() throws Exception {
        File folder=new File(editor.getFilesDir(),"page_export_checks");folder.mkdirs();
        StringBuilder body=new StringBuilder("中文与符号 <&>\t空格  😀\n");
        for(int i=0;i<60;i++)body.append("第 ").append(i).append(" 行：完整导出测试\n");body.append("最后一行 END-OF-NOTE");
        NoteExport.Snapshot s=new NoteExport.Snapshot("测试 <标题> 😀",body.toString(),0,0,5,4,17);
        for(int i=0;i<NoteExport.LABELS.length;i++)try(FileOutputStream out=new FileOutputStream(new File(folder,"format."+NoteExport.EXTENSIONS[i]))){NoteExport.write(out,i,s);}
        Bitmap image=BitmapFactory.decodeFile(new File(folder,"format.png").getPath());
        assertNotNull(image);assertTrue("Export must include content below the screen",image.getHeight()>5000);
        int[] pixels=new int[image.getWidth()*image.getHeight()];image.getPixels(pixels,0,image.getWidth(),0,0,image.getWidth(),image.getHeight());
        int matches=0;for(int color:pixels)if(color==NoteFeatures.TEXT_COLORS[4])matches++;
        assertTrue("PNG must render the selected text color",matches>100);image.recycle();
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();NoteExport.write(bytes,1,s);
        assertEquals(s.title+"\n\n"+s.body,bytes.toString("UTF-8"));
        for(int removed:new int[]{2,3}) {
            try{NoteExport.write(new ByteArrayOutputStream(),removed,s);fail("Removed format accepted");}
            catch(IllegalArgumentException expected){}
        }
        assertEquals("未命名笔记.txt",NoteExport.filename(new NoteExport.Snapshot("","正文",0,0,0,0,17),1));
        assertFalse(NoteExport.filename(new NoteExport.Snapshot("a/b:c?d","",0,0,0,0,17),1).contains("/"));
        try {NoteExport.write(new ByteArrayOutputStream(),0,new NoteExport.Snapshot("",new String(new char[200000]).replace('\0','中'),0,0,0,0,17));fail("Must reject oversized PNG instead of truncating");}
        catch(java.io.IOException expected){assertTrue(expected.getMessage().contains("内容过长"));}
    }
    public void testV5MigrationAndProviderValidation() throws Exception {
        SQLiteDatabase db=SQLiteDatabase.create(null);NotePadProvider.DatabaseHelper helper=new NotePadProvider.DatabaseHelper(editor);
        try{db.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY,title TEXT,note TEXT,lock_hash TEXT,lock_salt TEXT)");
            db.execSQL("INSERT INTO notes VALUES(71,'旧标题','旧正文','原哈希','原盐')");helper.onUpgrade(db,5,6);
            Cursor c=db.rawQuery("SELECT title,note,lock_hash,lock_salt,paper_style,paper_texture,paper_margin FROM notes",null);
            try{assertTrue(c.moveToFirst());assertEquals("旧正文",c.getString(1));assertEquals("原哈希",c.getString(2));assertEquals("原盐",c.getString(3));assertEquals(0,c.getInt(4));assertEquals(0,c.getInt(5));assertEquals(1,c.getInt(6));}finally{c.close();}
        }finally{db.close();helper.close();}
        for(String key:new String[]{"paper_style","font_color","font_size"}){
            ContentValues invalid=new ContentValues();invalid.put(key,999);
            try{editor.getContentResolver().update(note,invalid,null,null);fail("Invalid paper metadata accepted");}catch(IllegalArgumentException expected){}
        }
    }
    public void testV7MigrationRetainsContentAndPaperAndDefaultsTextColor() throws Exception {
        SQLiteDatabase db=SQLiteDatabase.create(null);NotePadProvider.DatabaseHelper helper=new NotePadProvider.DatabaseHelper(editor);
        try {
            helper.onCreate(db);
            // Recreate the previous version's schema with nondefault values in retired fields.
            db.execSQL("DROP TABLE notes");
            db.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY,title TEXT,note TEXT,created INTEGER,modified INTEGER,pinned INTEGER,background INTEGER,category_id INTEGER,deleted_at INTEGER,importance INTEGER,paper_style INTEGER,paper_texture INTEGER,paper_margin INTEGER)");
            db.execSQL("INSERT INTO categories VALUES(8,'学习')");
            db.execSQL("INSERT INTO notes VALUES(17,'旧标题','原正文😀',123,456,1,3,8,0,2,5,4,4)");
            db.execSQL("INSERT INTO notes VALUES(31,'删除标题','删除正文',111,222,0,4,8,123456,1,6,3,3)");
            helper.onUpgrade(db,7,8);
            Cursor c=db.rawQuery("SELECT * FROM notes ORDER BY _id",null);
            try {
                assertEquals(2,c.getCount());assertTrue(c.moveToFirst());assertEquals(17,c.getLong(0));
                assertEquals("原正文😀",c.getString(2));assertEquals(456,c.getLong(4));assertEquals(5,c.getInt(c.getColumnIndexOrThrow("paper_style")));
                assertEquals(0,c.getInt(c.getColumnIndexOrThrow("font_color")));assertEquals(-1,c.getColumnIndex("paper_texture"));assertEquals(-1,c.getColumnIndex("paper_margin"));
                assertTrue(c.moveToNext());assertEquals(31,c.getLong(0));assertEquals(123456,c.getLong(c.getColumnIndexOrThrow("deleted_at")));
            }finally{c.close();}
            c=db.rawQuery("SELECT name FROM categories WHERE _id=8",null);try{assertTrue(c.moveToFirst());assertEquals("学习",c.getString(0));}finally{c.close();}
        }finally{db.close();helper.close();}
    }
    public void testTextColorIsPerNoteSurvivesRecreationAndUpdatesTime() throws Exception {
        Cursor c=editor.getContentResolver().query(note,new String[]{"modified"},null,null,null);long originalTime;
        try{assertTrue(c.moveToFirst());originalTime=c.getLong(0);}finally{c.close();}
        tap("页面调节");tap("文字颜色：红色");tap("关闭页面调节");assertEquals(1,column("font_color"));
        android.app.Instrumentation.ActivityMonitor monitor=getInstrumentation().addMonitor(NoteEditor.class.getName(),null,false);
        main(new Runnable(){@Override public void run(){editor.recreate();}});
        NoteEditor recreated=(NoteEditor)getInstrumentation().waitForMonitorWithTimeout(monitor,6000);
        getInstrumentation().removeMonitor(monitor);assertNotNull(recreated);editor=recreated;getInstrumentation().waitForIdleSync();
        main(new Runnable(){@Override public void run(){assertEquals(NoteFeatures.TEXT_COLORS[1],((EditText)editor.findViewById(R.id.note)).getCurrentTextColor());}});
        tap("页面调节");tap("文字颜色：绿色");tap("关闭页面调节");assertEquals(3,column("font_color"));
        c=editor.getContentResolver().query(note,new String[]{"modified"},null,null,null);try{assertTrue(c.moveToFirst());assertTrue(c.getLong(0)>originalTime);}finally{c.close();}
        ContentValues other=new ContentValues();other.put("title","独立颜色测试");other.put("note","另一篇笔记");
        Uri second=editor.getContentResolver().insert(NotePad.Notes.CONTENT_URI,other);
        try {
            c=editor.getContentResolver().query(second,new String[]{"font_color"},null,null,null);
            try{assertTrue(c.moveToFirst());assertEquals(0,c.getInt(0));}finally{c.close();}
            NoteExport.Snapshot snapshot=new NoteExport.Snapshot("标题","正文",0,0,0,3,17);
            assertEquals(3,NoteExport.Snapshot.from(snapshot.bundle()).fontColor);
        }finally{editor.getContentResolver().delete(second,null,null);}
        tap("页面调节");tap("文字颜色：黑色");tap("关闭页面调节");assertEquals(0,column("font_color"));
    }
    public void testEveryPageSettingUpdatesTimeAndNoOpDoesNot() throws Exception {
        long previous=number(note,"modified");tap("页面调节");tap("纸张颜色：浅黄");
        long current=number(note,"modified");assertTrue(current>previous);previous=current;
        tap("文字颜色：红色");current=number(note,"modified");assertTrue(current>previous);previous=current;
        tap("字号：大");current=number(note,"modified");assertTrue(current>previous);previous=current;assertEquals(2,column("font_size"));
        tap("更多纸张风格");tap("信纸：方格");current=number(note,"modified");assertTrue(current>previous);
        tap("页面调节");tap("字号：大");tap("文字颜色：红色");tap("关闭页面调节");
        assertEquals("Reselecting values must not refresh the time",current,number(note,"modified"));
        final long saved=current;
        main(new Runnable(){@Override public void run(){editor.findViewById(R.id.editor_back).performClick();}});
        assertEquals(saved,number(note,"modified"));
        editor=(NoteEditor)getInstrumentation().startActivitySync(new Intent(Intent.ACTION_EDIT,note,
                getInstrumentation().getTargetContext(),NoteEditor.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        getInstrumentation().waitForIdleSync();
        main(new Runnable(){@Override public void run(){editor.findViewById(R.id.editor_save).performClick();}});
        assertEquals("Save without edits must not refresh the time",saved,number(note,"modified"));
    }
    public void testFontSizeIsIndependentAndBackAndCheckSave() throws Exception {
        ContentValues values=new ContentValues();values.put("title","字号独立测试");values.put("note","另一篇内容");
        Uri other=editor.getContentResolver().insert(NotePad.Notes.CONTENT_URI,values);
        try {
            long otherTime=number(other,"modified");
            tap("页面调节");tap("字号：特大");tap("文字颜色：蓝色");tap("关闭页面调节");
            long changedTime=number(note,"modified");assertEquals(3,column("font_size"));assertEquals(1,number(other,"font_size"));
            assertEquals(otherTime,number(other,"modified"));
            main(new Runnable(){@Override public void run(){editor.findViewById(R.id.editor_back).performClick();}});
            editor=(NoteEditor)getInstrumentation().startActivitySync(new Intent(Intent.ACTION_EDIT,other,
                    getInstrumentation().getTargetContext(),NoteEditor.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            getInstrumentation().waitForIdleSync();
            main(new Runnable(){@Override public void run(){assertEquals(17f,((EditText)editor.findViewById(R.id.note)).getTextSize()/editor.getResources().getDisplayMetrics().scaledDensity,.2f);}});
            tap("页面调节");tap("字号：小");tap("关闭页面调节");
            main(new Runnable(){@Override public void run(){editor.findViewById(R.id.editor_save).performClick();}});
            assertEquals(0,number(other,"font_size"));assertEquals(3,number(note,"font_size"));assertEquals(changedTime,number(note,"modified"));
            editor=(NoteEditor)getInstrumentation().startActivitySync(new Intent(Intent.ACTION_EDIT,note,
                    getInstrumentation().getTargetContext(),NoteEditor.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            getInstrumentation().waitForIdleSync();
            main(new Runnable(){@Override public void run(){assertEquals(23f,((EditText)editor.findViewById(R.id.note)).getTextSize()/editor.getResources().getDisplayMetrics().scaledDensity,.2f);}});
            tap("页面调节");shot("单篇字号与纯色圆点");tap("关闭页面调节");
        }finally{editor.getContentResolver().delete(other,null,null);}
    }
    public void testFontSizeMigrationRetainsOldAppearanceAndTime() throws Exception {
        SQLiteDatabase db=SQLiteDatabase.create(null);NotePadProvider.DatabaseHelper helper=new NotePadProvider.DatabaseHelper(editor);
        SharedPreferences preferences=NoteFeatures.preferences(editor);
        int old=preferences.getInt("font_index",1);boolean had=preferences.contains("font_index");
        try {
            preferences.edit().putInt("font_index",2).commit();
            db.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY,title TEXT,note TEXT,created INTEGER,modified INTEGER,pinned INTEGER,background INTEGER,category_id INTEGER,deleted_at INTEGER,importance INTEGER,paper_style INTEGER,font_color INTEGER)");
            db.execSQL("INSERT INTO notes VALUES(17,'标题','原正文',123,456,1,3,8,0,2,5,4)");
            helper.onUpgrade(db,8,9);
            Cursor c=db.rawQuery("SELECT font_size,font_color,modified,note FROM notes WHERE _id=17",null);
            try{assertTrue(c.moveToFirst());assertEquals(2,c.getInt(0));assertEquals(4,c.getInt(1));assertEquals(456,c.getLong(2));assertEquals("原正文",c.getString(3));}finally{c.close();}
        }finally{
            SharedPreferences.Editor restore=preferences.edit();if(had)restore.putInt("font_index",old);else restore.remove("font_index");restore.commit();
            db.close();helper.close();
        }
    }
    public void testSystemSavePickerAndCancelKeepDraft() throws Exception {
        tap("导出笔记");shot("两种导出格式");tap("导出为纯文本");SystemClock.sleep(500);
        AccessibilityNodeInfo root=null;long end=SystemClock.uptimeMillis()+7000;
        while(SystemClock.uptimeMillis()<end){root=getInstrumentation().getUiAutomation().getRootInActiveWindow();
            if(root!=null && !editor.getPackageName().contentEquals(root.getPackageName()))break;SystemClock.sleep(100);}
        try{assertNotNull(root);assertFalse("Must open system picker",editor.getPackageName().contentEquals(root.getPackageName()));shot("系统本地保存位置");}
        finally{getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);SystemClock.sleep(500);}
        main(new Runnable(){@Override public void run(){assertTrue(((EditText)editor.findViewById(R.id.note)).getText().toString().contains("末尾内容"));}});
    }
    private AccessibilityNodeInfo systemControl(AccessibilityNodeInfo n,boolean input) {
        if(n==null)return null;
        String text=n.getText()==null?"":n.getText().toString();
        if(input && "android.widget.EditText".contentEquals(n.getClassName()))return n;
        if(!input && n.isClickable() && ("save".equalsIgnoreCase(text) || "保存".equals(text)))return n;
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo r=systemControl(n.getChild(i),input);if(r!=null)return r;}return null;
    }
    private byte[] shell(String command) throws Exception {
        android.os.ParcelFileDescriptor fd=getInstrumentation().getUiAutomation().executeShellCommand(command);
        try(java.io.InputStream in=new android.os.ParcelFileDescriptor.AutoCloseInputStream(fd)){
            ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)b.write(buf,0,n);return b.toByteArray();
        }
    }
    public void testSaveBothFormatsThroughSystemPicker() throws Exception {
        String unique="codex-note-"+System.nanoTime();
        for(int format=0;format<NoteExport.LABELS.length;format++){
            String filename=unique+"."+NoteExport.EXTENSIONS[format];
            tap("导出笔记");tap(NoteExport.LABELS[format]);
            AccessibilityNodeInfo input=null;long end=SystemClock.uptimeMillis()+8000;
            while(input==null && SystemClock.uptimeMillis()<end){
                AccessibilityNodeInfo root=getInstrumentation().getUiAutomation().getRootInActiveWindow();
                if(root!=null && !editor.getPackageName().contentEquals(root.getPackageName()))input=systemControl(root,true);
                if(input==null)SystemClock.sleep(100);
            }
            assertNotNull("System filename input",input);Bundle args=new Bundle();args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,filename);
            assertTrue(input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args));getInstrumentation().waitForIdleSync();
            AccessibilityNodeInfo save=systemControl(getInstrumentation().getUiAutomation().getRootInActiveWindow(),false);
            assertNotNull("System Save button",save);assertTrue(save.performAction(AccessibilityNodeInfo.ACTION_CLICK));SystemClock.sleep(700);
            byte[] bytes=null;end=SystemClock.uptimeMillis()+8000;
            while(SystemClock.uptimeMillis()<end){
                byte[] size=shell("stat -c %s /sdcard/Download/"+filename);String text=new String(size,"UTF-8").trim();
                if(text.matches("[0-9]+") && Long.parseLong(text)>0){bytes=shell("cat /sdcard/Download/"+filename);break;}SystemClock.sleep(150);
            }
            assertNotNull("Export must be written to the selected local directory",bytes);assertTrue(bytes.length>10);
            File folder=new File(editor.getFilesDir(),"page_export_checks");folder.mkdirs();
            try(FileOutputStream out=new FileOutputStream(new File(folder,"system-save."+NoteExport.EXTENSIONS[format]))){out.write(bytes);}
            if(format==0){assertEquals((byte)0x89,bytes[0]);assertEquals('P',bytes[1]);}
            if(format==1)assertTrue(new String(bytes,"UTF-8").contains("末尾内容"));
            shell("rm /sdcard/Download/"+filename);SystemClock.sleep(350);
        }
    }
    @Override protected void tearDown() throws Exception {
        try{if(editor!=null)main(new Runnable(){@Override public void run(){editor.finish();}});
            getInstrumentation().getTargetContext().getContentResolver().delete(note,null,null);
            SharedPreferences.Editor p=NoteFeatures.preferences(getInstrumentation().getTargetContext()).edit();if(hadFont)p.putInt("font_index",oldFont);else p.remove("font_index");p.commit();
        }finally{super.tearDown();}
    }
}
