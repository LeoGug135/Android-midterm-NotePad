package com.example.android.notepad;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.test.ActivityInstrumentationTestCase2;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ListView;
import android.widget.LinearLayout;
import android.widget.SearchView;
import java.util.ArrayList;
import java.io.File;
import java.io.FileOutputStream;

/** Isolated fixtures exercise the actual gestures, folder dialogs and password gate. */
public class NotePadFolderLockTest extends ActivityInstrumentationTestCase2<NotesList> {
    private NotesList list;
    private Activity editor;
    private String prefix;
    private final ArrayList<Uri> notes = new ArrayList<Uri>();
    private final ArrayList<Long> folders = new ArrayList<Long>();
    private long note;
    public NotePadFolderLockTest() {super(NotesList.class);}
    private void main(Runnable r) {getInstrumentation().runOnMainSync(r);getInstrumentation().waitForIdleSync();}
    @Override protected void setUp() throws Exception {
        super.setUp();prefix="夹测"+(System.nanoTime()%1000000000L);
        ContentValues values=new ContentValues();values.put("title",prefix);values.put("note",prefix+"私密正文");
        Uri uri=getInstrumentation().getTargetContext().getContentResolver().insert(NotePad.Notes.CONTENT_URI,values);
        notes.add(uri);note=ContentUris.parseId(uri);list=getActivity();search(prefix);
        long end=SystemClock.uptimeMillis()+5000;
        while(list.getListAdapter().getCount()!=1 && SystemClock.uptimeMillis()<end)SystemClock.sleep(40);
        SystemClock.sleep(300);
    }
    private void search(final String text) {main(new Runnable(){@Override public void run(){((SearchView)list.findViewById(R.id.search_notes)).setQuery(text,false);}});SystemClock.sleep(300);}
    private AccessibilityNodeInfo find(AccessibilityNodeInfo node,String label) {
        if(node==null)return null;
        if(node.isClickable() && node.isEnabled() && (label.contentEquals(node.getText()==null?"":node.getText())
                || label.contentEquals(node.getContentDescription()==null?"":node.getContentDescription())))return node;
        for(int i=0;i<node.getChildCount();i++){AccessibilityNodeInfo found=find(node.getChild(i),label);if(found!=null)return found;}
        return null;
    }
    private AccessibilityNodeInfo node(String label) {return find(getInstrumentation().getUiAutomation().getRootInActiveWindow(),label);}
    private void tap(String label) {
        AccessibilityNodeInfo target=null;long end=SystemClock.uptimeMillis()+7000;
        while(target==null && SystemClock.uptimeMillis()<end){target=node(label);if(target==null)SystemClock.sleep(60);}
        assertNotNull(label,target);assertTrue(label,target.performAction(AccessibilityNodeInfo.ACTION_CLICK));
        getInstrumentation().waitForIdleSync();SystemClock.sleep(180);
    }
    private void input(String description,String value) {
        AccessibilityNodeInfo target=null;long end=SystemClock.uptimeMillis()+6000;
        while(target==null && SystemClock.uptimeMillis()<end){target=node(description);if(target==null)SystemClock.sleep(80);}
        assertNotNull(description,target);
        Bundle args=new Bundle();args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);
        assertTrue(target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args));getInstrumentation().waitForIdleSync();
    }
    private void nameInput(String value) {
        AccessibilityNodeInfo root=getInstrumentation().getUiAutomation().getRootInActiveWindow();
        ArrayList<AccessibilityNodeInfo> fields=new ArrayList<AccessibilityNodeInfo>();collectFields(root,fields);
        assertEquals(1,fields.size());Bundle args=new Bundle();args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);
        assertTrue(fields.get(0).performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args));
    }
    private void collectFields(AccessibilityNodeInfo root,ArrayList<AccessibilityNodeInfo> result) {
        if(root==null)return;if("android.widget.EditText".contentEquals(root.getClassName()))result.add(root);
        for(int i=0;i<root.getChildCount();i++)collectFields(root.getChild(i),result);
    }
    private void longTap(String label) {
        SystemClock.sleep(550);AccessibilityNodeInfo target=node(label);assertNotNull(label,target);Rect r=new Rect();target.getBoundsInScreen(r);
        long down=SystemClock.uptimeMillis();event(down,0,r.centerX(),r.centerY());SystemClock.sleep(850);event(down,1,r.centerX(),r.centerY());SystemClock.sleep(200);
    }
    private void event(long down,int action,float x,float y) {getInstrumentation().sendPointerSync(MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,x,y,0));}
    private void shot(String name) throws Exception {
        SystemClock.sleep(700);
        File dir=new File(list.getFilesDir(),"folder_lock_checks");dir.mkdirs();
        android.graphics.Bitmap bitmap=getInstrumentation().getUiAutomation().takeScreenshot();
        FileOutputStream out=new FileOutputStream(new File(dir,name+".png"));
        try{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}finally{out.close();bitmap.recycle();}
    }
    private long folder(String name) {
        ContentValues values=new ContentValues();values.put("name",name);
        long id=ContentUris.parseId(list.getContentResolver().insert(NoteFeatures.CATEGORIES_URI,values));folders.add(id);return id;
    }
    private void update(String key,long value) {ContentValues values=new ContentValues();values.put(key,value);list.getContentResolver().update(NoteFeatures.noteUri(note),values,null,null);SystemClock.sleep(250);}
    private long number(String key,boolean trash) {
        Cursor c=list.getContentResolver().query(trash?NoteFeatures.TRASH_URI:NotePad.Notes.CONTENT_URI,new String[]{key},"_id=?",new String[]{""+note},null);
        try{assertTrue(c.moveToFirst());return c.getLong(0);}finally{c.close();}
    }
    public void testDrawerCreateRenameAndDeleteKeepNotes() throws Exception {
        tap("切换笔记分类");SystemClock.sleep(500);shot("左侧文件夹菜单");
        tap("新建文件夹");nameInput(prefix+"文件夹");tap("确定");SystemClock.sleep(400);
        long id=0;for(NoteFeatures.Category c:NoteFeatures.categories(list))if(c.name.equals(prefix+"文件夹"))id=c.id;
        assertTrue(id>0);folders.add(id);update("category_id",id);
        longTap(prefix+"文件夹");tap("重命名");nameInput(prefix+"改名");tap("确定");SystemClock.sleep(400);
        assertEquals(prefix+"改名",NoteFeatures.categoryName(list,id));
        longTap(prefix+"改名");tap("删除文件夹");tap("仅删除文件夹，保留笔记");tap("删除");SystemClock.sleep(400);
        assertEquals(0,number("category_id",false));assertEquals(0,number("deleted_at",false));tap("取消");
    }
    public void testDeleteFolderWithContentsMovesToTrash() throws Exception {
        long id=folder(prefix+"删除内容");update("category_id",id);
        tap("切换笔记分类");longTap(prefix+"删除内容");tap("删除文件夹");tap("同时删除文件夹和笔记");tap("删除");SystemClock.sleep(500);
        assertTrue(number("deleted_at",true)>0);assertEquals(0,number("category_id",true));
        assertEquals("未分类",NoteFeatures.categoryName(list,id));tap("取消");
    }
    private void swipeNoteLeft() {
        final Rect bounds=new Rect();main(new Runnable(){@Override public void run(){
            View row=list.getListView().getChildAt(0);int[]xy=new int[2];row.getLocationOnScreen(xy);bounds.set(xy[0],xy[1],xy[0]+row.getWidth(),xy[1]+row.getHeight());
        }});
        long down=SystemClock.uptimeMillis();float start=bounds.right-50,end=bounds.left+50;event(down,0,start,bounds.centerY());
        for(int i=1;i<=12;i++){SystemClock.sleep(20);event(down,2,start+(end-start)*i/12,bounds.centerY());}
        event(down,1,end,bounds.centerY());SystemClock.sleep(550);
    }
    public void testFiveDirectActionsAndStyledImportance() throws Exception {
        swipeNoteLeft();
        main(new Runnable(){@Override public void run(){
            LinearLayout actions=(LinearLayout)list.getListView().getChildAt(0).findViewById(R.id.note_actions);
            assertEquals(5,actions.getChildCount());
            String[] labels={"置顶","加锁","移动","重要度","删除"};
            for(int i=0;i<labels.length;i++)assertEquals(labels[i],actions.getChildAt(i).getContentDescription());
        }});
        assertNull(node("更多"));shot("五个直接滑动操作");tap("重要度");shot("新版重要度面板");tap("非常重要");
        assertEquals(2,number("importance",false));
        swipeNoteLeft();tap("重要度");tap("普通");assertEquals(0,number("importance",false));
    }
    public void testSharedFolderPickerAndNoCategoryInList() throws Exception {
        long id=folder(prefix+"目的地");update("category_id",id);
        final int[] visible={0};main(new Runnable(){@Override public void run(){visible[0]=list.getListView().getChildAt(0).findViewById(R.id.note_status).getVisibility();}});
        assertEquals(View.GONE,visible[0]);swipeNoteLeft();assertNull(node("标签"));assertNotNull(node("加锁"));
        tap("移动");shot("统一移动文件夹面板");assertNotNull(node(prefix+"目的地"));tap("取消");
        Instrumentation.ActivityMonitor monitor=getInstrumentation().addMonitor(NoteEditor.class.getName(),null,false);
        main(new Runnable(){@Override public void run(){list.startActivity(new Intent(Intent.ACTION_INSERT,NotePad.Notes.CONTENT_URI,list,NoteEditor.class));}});
        editor=getInstrumentation().waitForMonitorWithTimeout(monitor,6000);getInstrumentation().removeMonitor(monitor);assertNotNull(editor);
        main(new Runnable(){@Override public void run(){editor.findViewById(R.id.editor_category).performClick();}});
        assertNotNull(node(prefix+"目的地"));shot("编辑页共用文件夹面板");tap("取消");
    }
    private void openEditor() {
        Instrumentation.ActivityMonitor monitor=getInstrumentation().addMonitor(NoteEditor.class.getName(),null,false);
        main(new Runnable(){@Override public void run(){list.startActivity(new Intent(Intent.ACTION_EDIT,NoteFeatures.noteUri(note),list,NoteEditor.class));}});
        editor=getInstrumentation().waitForMonitorWithTimeout(monitor,6000);getInstrumentation().removeMonitor(monitor);assertNotNull(editor);
    }
    public void testPerNotePasswordAndEditorGateAndPreview() throws Exception {
        swipeNoteLeft();tap("加锁");input("请输入密码","abc-测试123");input("请再次输入密码","abc-测试123");tap("加锁");
        long end=SystemClock.uptimeMillis()+10000;while(!NoteLock.isLocked(list,NoteFeatures.noteUri(note))&&SystemClock.uptimeMillis()<end)SystemClock.sleep(80);
        assertTrue(NoteLock.isLocked(list,NoteFeatures.noteUri(note)));assertFalse(NoteLock.verify(list,NoteFeatures.noteUri(note),"wrong"));
        assertTrue(NoteLock.verify(list,NoteFeatures.noteUri(note),"abc-测试123"));
        android.os.ParcelFileDescriptor command=getInstrumentation().getUiAutomation().executeShellCommand(
                "content query --uri content://com.google.provider.NotePad/notes/"+note);
        java.io.FileInputStream stream=new java.io.FileInputStream(command.getFileDescriptor());
        java.io.ByteArrayOutputStream output=new java.io.ByteArrayOutputStream();byte[] buffer=new byte[1024];int read;
        try {while((read=stream.read(buffer))!=-1)output.write(buffer,0,read);}finally{stream.close();command.close();}
        assertFalse("External provider access must not expose a locked note",output.toString("UTF-8").contains("私密正文"));
        search(prefix+"私密正文");assertEquals(0,list.getListAdapter().getCount());search(prefix);
        final String[] preview={null};main(new Runnable(){@Override public void run(){preview[0]=((android.widget.TextView)list.getListView().getChildAt(0).findViewById(R.id.note_preview)).getText().toString();}});
        assertFalse(preview[0].contains("私密正文"));
        openEditor();assertNull(editor.findViewById(R.id.note));input("请输入密码","wrong");tap("确认");SystemClock.sleep(800);assertNull(editor.findViewById(R.id.note));
        input("请输入密码","abc-测试123");tap("确认");SystemClock.sleep(1500);assertNotNull(editor.findViewById(R.id.note));
        assertEquals(prefix+"私密正文",((android.widget.EditText)editor.findViewById(R.id.note)).getText().toString());
        getInstrumentation().getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);
        SystemClock.sleep(500);
        main(new Runnable(){@Override public void run(){list.startActivity(new Intent(Intent.ACTION_EDIT,NoteFeatures.noteUri(note),list,NoteEditor.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));}});
        SystemClock.sleep(500);assertFalse(editor.findViewById(R.id.note).isShown());
        input("请输入密码","abc-测试123");tap("确认");SystemClock.sleep(1500);assertTrue(editor.findViewById(R.id.note).isShown());
        main(new Runnable(){@Override public void run(){editor.finish();}});editor=null;SystemClock.sleep(400);
        openEditor();assertNull(editor.findViewById(R.id.note));tap("取消");editor=null;SystemClock.sleep(350);
        swipeNoteLeft();tap("取消加锁");assertTrue(NoteLock.isLocked(list,NoteFeatures.noteUri(note)));
        input("请输入密码","abc-测试123");tap("确认");SystemClock.sleep(1400);
        assertNull(node("请输入密码"));
        assertFalse(NoteLock.isLocked(list,NoteFeatures.noteUri(note)));
    }
    private android.app.Dialog currentDialog(Activity owner) throws Exception {
        java.lang.reflect.Field dialogsField=owner.getClass().getDeclaredField("mDialogs");dialogsField.setAccessible(true);
        Object manager=dialogsField.get(owner);
        java.lang.reflect.Field stackField=NoteDialogs.class.getDeclaredField("dialogs");stackField.setAccessible(true);
        for(Object value:(java.util.ArrayList<?>)stackField.get(manager)) {
            android.app.Dialog dialog=(android.app.Dialog)value;
            if(dialog.isShowing() && dialog.getWindow().getDecorView().findViewWithTag("password_feedback")!=null)return dialog;
        }
        throw new AssertionError("Password dialog not shown");
    }
    private void passwordSnapshot(final String name) throws Exception {
        final android.graphics.Bitmap[] image={null};
        main(new Runnable(){@Override public void run(){
            try {
                View root=currentDialog(editor==null?list:editor).getWindow().getDecorView();
                image[0]=android.graphics.Bitmap.createBitmap(root.getWidth(),root.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);
                root.draw(new android.graphics.Canvas(image[0]));
            }catch(Exception error){throw new RuntimeException(error);}
        }});
        File directory=new File(list.getFilesDir(),"folder_lock_checks");directory.mkdirs();
        FileOutputStream stream=new FileOutputStream(new File(directory,name+".png"));
        try{image[0].compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream);}finally{stream.close();image[0].recycle();}
    }
    public void testPasswordRulesBeforeConfirmationAndInlineError() throws Exception {
        assertFalse(NoteLock.validPassword("123"));assertTrue(NoteLock.validPassword("1234"));
        assertTrue(NoteLock.validPassword(new String(new char[128]).replace('\0','x')));
        assertFalse(NoteLock.validPassword(new String(new char[129]).replace('\0','x')));
        swipeNoteLeft();tap("加锁");SystemClock.sleep(500);passwordSnapshot("设置密码_格式预告");
        input("请输入密码","123");
        ArrayList<AccessibilityNodeInfo> fields=new ArrayList<AccessibilityNodeInfo>();collectFields(getInstrumentation().getUiAutomation().getRootInActiveWindow(),fields);
        assertEquals(2,fields.size());assertFalse(fields.get(1).isEnabled());assertNull(node("加锁"));
        final String[] tip={null};main(new Runnable(){@Override public void run(){
            try{tip[0]=((android.widget.TextView)currentDialog(list).getWindow().getDecorView().findViewWithTag("password_feedback")).getText().toString();}
            catch(Exception error){throw new RuntimeException(error);}
        }});assertTrue(tip[0].contains("当前为 3 个"));passwordSnapshot("设置密码_即时提示");
        input("请输入密码","abcd");input("请再次输入密码","abce");assertNull(node("加锁"));
        input("请再次输入密码","abcd");tap("加锁");SystemClock.sleep(1400);assertTrue(NoteLock.isLocked(list,NoteFeatures.noteUri(note)));
        openEditor();input("请输入密码","wrong");tap("确认");SystemClock.sleep(1100);passwordSnapshot("输入密码_内联错误");
        main(new Runnable(){@Override public void run(){
            try{
                View root=currentDialog(editor).getWindow().getDecorView();
                tip[0]=((android.widget.TextView)root.findViewWithTag("password_feedback")).getText().toString();
                ArrayList<android.widget.EditText> inputs=new ArrayList<android.widget.EditText>();collectViews(root,inputs);
                assertNull(inputs.get(0).getError());
            }catch(Exception error){throw new RuntimeException(error);}
        }});assertEquals("密码不正确，请重新输入",tip[0]);assertNull(editor.findViewById(R.id.note));
        tap("取消");editor=null;
    }
    private void collectViews(View root,ArrayList<android.widget.EditText> out) {
        if(root instanceof android.widget.EditText)out.add((android.widget.EditText)root);
        if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++)collectViews(((ViewGroup)root).getChildAt(i),out);
    }
    public void testReferenceSidebarLockedFilterAndVerifiedUnlock() throws Exception {
        list.getContentResolver().update(NoteFeatures.noteUri(note),NoteLock.create("abcd"),null,null);
        search(prefix);tap("切换笔记分类");SystemClock.sleep(500);assertNotNull(node("已加锁"));shot("参考样式侧栏");
        tap("已加锁");SystemClock.sleep(650);search(prefix);assertEquals(1,list.getListAdapter().getCount());assertEquals(note,list.getListAdapter().getItemId(0));
        Instrumentation.ActivityMonitor monitor=getInstrumentation().addMonitor(NotesList.class.getName(),null,false);
        main(new Runnable(){@Override public void run(){list.recreate();}});
        list=(NotesList)getInstrumentation().waitForMonitorWithTimeout(monitor,6000);getInstrumentation().removeMonitor(monitor);assertNotNull(list);SystemClock.sleep(500);
        assertEquals(1,list.getListAdapter().getCount());swipeNoteLeft();tap("取消加锁");
        assertTrue(NoteLock.isLocked(list,NoteFeatures.noteUri(note)));
        input("请输入密码","wrong");tap("确认");SystemClock.sleep(1400);
        assertTrue(NoteLock.isLocked(list,NoteFeatures.noteUri(note)));assertEquals(1,list.getListAdapter().getCount());
        tap("取消");SystemClock.sleep(350);assertTrue(NoteLock.isLocked(list,NoteFeatures.noteUri(note)));
        tap("取消加锁");
        getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);SystemClock.sleep(250);
        // A visible soft keyboard consumes the first back press; dismiss the dialog if still open.
        if(node("请输入密码")!=null)tap("取消");
        assertTrue(NoteLock.isLocked(list,NoteFeatures.noteUri(note)));
        tap("取消加锁");input("请输入密码","abcd");tap("确认");SystemClock.sleep(1400);
        assertFalse(NoteLock.isLocked(list,NoteFeatures.noteUri(note)));assertNull(node("请输入密码"));assertEquals(0,list.getListAdapter().getCount());
    }

    public void testV4UpgradePreservesNotesAndPasswordsAreSalted() throws Exception {
        SQLiteDatabase db=SQLiteDatabase.create(null);NotePadProvider.DatabaseHelper helper=new NotePadProvider.DatabaseHelper(list);
        try {
            db.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY,title TEXT,note TEXT)");db.execSQL("INSERT INTO notes VALUES(77,'旧标题','旧正文')");
            helper.onUpgrade(db,4,5);Cursor c=db.rawQuery("SELECT title,note,lock_hash,lock_salt FROM notes WHERE _id=77",null);
            try{assertTrue(c.moveToFirst());assertEquals("旧正文",c.getString(1));assertEquals("",c.getString(2));assertEquals("",c.getString(3));}finally{c.close();}
        }finally{db.close();helper.close();}
        ContentValues a=NoteLock.create("password"),b=NoteLock.create("password");
        assertFalse(a.getAsString("lock_salt").equals(b.getAsString("lock_salt")));
        assertFalse(a.getAsString("lock_hash").equals(b.getAsString("lock_hash")));
        assertFalse(a.getAsString("lock_hash").contains("password"));
    }
    private ListView tasks(){return (ListView)list.findViewById(R.id.todo_content).findViewWithTag("todo_list");}
    private void dragTask(final long id,float fraction,boolean cancel) {
        final View[] row={null};final Rect bounds=new Rect();main(new Runnable(){@Override public void run(){
            ListView target=tasks();for(int i=0;i<target.getChildCount();i++)if(target.getAdapter().getItemId(target.getFirstVisiblePosition()+i)==id){
                row[0]=target.getChildAt(i);View card=row[0].findViewWithTag("todo_card");int[]xy=new int[2];card.getLocationOnScreen(xy);bounds.set(xy[0],xy[1],xy[0]+card.getWidth(),xy[1]+card.getHeight());
            }
        }});assertNotNull(row[0]);final float delta=bounds.width()*fraction;float start=bounds.left+15;
        long down=SystemClock.uptimeMillis();event(down,0,start,bounds.centerY());
        for(int i=1;i<=15;i++){SystemClock.sleep(20);event(down,2,start+delta*i/15,bounds.centerY());}
        final float[] actual={0};main(new Runnable(){@Override public void run(){actual[0]=row[0].findViewWithTag("todo_content").getTranslationX();}});
        assertEquals("Card must follow the finger",delta,actual[0],4f);
        event(down,cancel?3:1,start+delta,bounds.centerY());SystemClock.sleep(600);
    }
    public void testLongRightSwipeThresholdAndTracking() throws Exception {
        TodoStore store=new TodoStore(list);String title=prefix+"长滑动";long id=store.add(title,3);tap("待办");
        try {
            dragTask(id,.45f,false);assertFalse(done(store,id));
            dragTask(id,.72f,true);assertFalse(done(store,id));
            dragTask(id,.72f,false);assertTrue(done(store,id));
            dragTask(id,.45f,false);assertTrue(done(store,id));
            dragTask(id,.72f,false);assertFalse(done(store,id));
        }finally{store.delete(id);store.close();}
    }
    private boolean done(TodoStore store,long id){for(TodoStore.Item i:store.items())if(i.id==id)return i.done;throw new AssertionError();}
    @Override protected void tearDown() throws Exception {
        if(editor!=null)main(new Runnable(){@Override public void run(){editor.finish();}});
        for(Uri uri:notes)getInstrumentation().getTargetContext().getContentResolver().delete(uri,null,null);
        for(NoteFeatures.Category c:NoteFeatures.categories(getInstrumentation().getTargetContext()))
            if(c.name.startsWith(prefix))getInstrumentation().getTargetContext().getContentResolver().delete(ContentUris.withAppendedId(NoteFeatures.CATEGORIES_URI,c.id),null,null);
        TodoStore store=new TodoStore(getInstrumentation().getTargetContext());
        try{for(TodoStore.Item i:store.items())if(i.text.startsWith(prefix))store.delete(i.id);}finally{store.close();}
        super.tearDown();
    }
}
