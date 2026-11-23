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

/** Isolated fixtures exercise the actual gestures, folder dialogs and note actions. */
public class NotePadFolderTest extends ActivityInstrumentationTestCase2<NotesList> {
    private NotesList list;
    private Activity editor;
    private String prefix;
    private final ArrayList<Uri> notes = new ArrayList<Uri>();
    private final ArrayList<Long> folders = new ArrayList<Long>();
    private long note;
    public NotePadFolderTest() {super(NotesList.class);}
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
        File dir=new File(list.getFilesDir(),"folder_checks");dir.mkdirs();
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
    public void testFourDirectActionsAndStyledImportance() throws Exception {
        swipeNoteLeft();
        main(new Runnable(){@Override public void run(){
            LinearLayout actions=(LinearLayout)list.getListView().getChildAt(0).findViewById(R.id.note_actions);
            assertEquals(4,actions.getChildCount());
            String[] labels={"置顶","移动","重要度","删除"};
            for(int i=0;i<labels.length;i++)assertEquals(labels[i],actions.getChildAt(i).getContentDescription());
        }});
        assertNull(node("更多"));shot("四个直接滑动操作");tap("重要度");shot("新版重要度面板");tap("非常重要");
        assertEquals(2,number("importance",false));
        swipeNoteLeft();tap("重要度");tap("普通");assertEquals(0,number("importance",false));
    }
    public void testMetadataChangesUpdateTimeAndRepeatedMoveDoesNot() throws Exception {
        long original=number("modified",false);
        swipeNoteLeft();tap("置顶");SystemClock.sleep(350);
        long pinnedTime=number("modified",false);assertTrue(pinnedTime>original);assertEquals(1,number("pinned",false));
        swipeNoteLeft();tap("取消置顶");SystemClock.sleep(350);
        assertTrue(number("modified",false)>pinnedTime);
        long destination=folder(prefix+"移动时间");long beforeMove=number("modified",false);
        swipeNoteLeft();tap("移动");tap(prefix+"移动时间");SystemClock.sleep(350);
        long movedTime=number("modified",false);assertTrue(movedTime>beforeMove);assertEquals(destination,number("category_id",false));
        swipeNoteLeft();tap("移动");tap(prefix+"移动时间");SystemClock.sleep(350);
        assertEquals("Moving to the current folder is not a modification",movedTime,number("modified",false));
    }
    public void testSharedFolderPickerAndNoCategoryInList() throws Exception {
        long id=folder(prefix+"目的地");update("category_id",id);
        final int[] visible={0};main(new Runnable(){@Override public void run(){visible[0]=list.getListView().getChildAt(0).findViewById(R.id.note_status).getVisibility();}});
        assertEquals(View.GONE,visible[0]);swipeNoteLeft();assertNull(node("标签"));assertNull(node("加锁"));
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
    public void testNoPasswordEntryAndBodySearchAndEditorResume() throws Exception {
        tap("切换笔记分类");SystemClock.sleep(450);assertNull(node("已加锁"));shot("移除加锁后的侧栏");tap("取消");SystemClock.sleep(500);
        swipeNoteLeft();assertNull(node("加锁"));assertNull(node("取消加锁"));
        search(prefix+"私密正文");assertEquals(1,list.getListAdapter().getCount());
        main(new Runnable(){@Override public void run(){
            String text=((android.widget.TextView)list.getListView().getChildAt(0).findViewById(R.id.note_preview)).getText().toString();
            assertTrue(text.contains("私密正文"));
        }});
        openEditor();assertNotNull(editor.findViewById(R.id.note));assertNull(node("请输入密码"));
        getInstrumentation().getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);SystemClock.sleep(300);
        main(new Runnable(){@Override public void run(){list.startActivity(new Intent(Intent.ACTION_EDIT,NoteFeatures.noteUri(note),list,NoteEditor.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));}});
        SystemClock.sleep(500);assertTrue(editor.findViewById(R.id.note).isShown());assertNull(node("请输入密码"));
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
