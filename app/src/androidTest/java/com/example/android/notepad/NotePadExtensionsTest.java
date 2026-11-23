package com.example.android.notepad;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.test.ActivityInstrumentationTestCase2;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.SearchView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Uses isolated migration databases and uniquely tagged rows; never clears user notes. */
public class NotePadExtensionsTest extends ActivityInstrumentationTestCase2<NotesList> {
    private NotesList list;
    private Activity editor;
    private ContentResolver resolver;
    private String prefix;
    private final ArrayList<Uri> notes = new ArrayList<Uri>();
    private final ArrayList<Uri> categories = new ArrayList<Uri>();
    private long a, b, c;
    private long recentDeletion;
    private int oldSort, oldFont, oldTodoColor;
    private boolean hadTodoColor;
    private boolean hadSort, hadFont;

    public NotePadExtensionsTest() { super(NotesList.class); }

    @Override protected void setUp() throws Exception {
        super.setUp();
        recentDeletion = System.currentTimeMillis() - 60000;
        resolver = getInstrumentation().getTargetContext().getContentResolver();
        prefix = "扩展" + (System.nanoTime() % 1000000000L);
        android.content.SharedPreferences prefs = getInstrumentation().getTargetContext().getSharedPreferences("NotesList", 0);
        hadSort = prefs.contains("sort_order"); oldSort = prefs.getInt("sort_order", 0);
        prefs.edit().putInt("sort_order", 0).commit();
        android.content.SharedPreferences appearance = NoteFeatures.preferences(getInstrumentation().getTargetContext());
        hadTodoColor = appearance.contains("todo_color"); oldTodoColor=appearance.getInt("todo_color",2);
        hadFont = appearance.contains("font_index"); oldFont = appearance.getInt("font_index", 1);
        a = insert("甲", 100, 300); b = insert("乙", 300, 200); c = insert("丙", 200, 100);
        list = getActivity(); search(prefix); awaitRows(a, b, c);
    }

    private long insert(String name, long created, long modified) {
        ContentValues values = new ContentValues();
        values.put("title", prefix + name); values.put("note", prefix + "正文\n第二行");
        values.put("created", 1609459200000L + created); values.put("modified", 1609459200000L + modified);
        Uri uri = resolver.insert(NotePad.Notes.CONTENT_URI, values); notes.add(uri);
        return ContentUris.parseId(uri);
    }

    private long category(String name) {
        ContentValues values = new ContentValues(); values.put("name", name);
        Uri uri = resolver.insert(NoteFeatures.CATEGORIES_URI, values); categories.add(uri);
        return ContentUris.parseId(uri);
    }

    private void update(long id, String key, long value) {
        ContentValues values = new ContentValues(); values.put(key, value);
        assertEquals(1, resolver.update(NoteFeatures.noteUri(id), values, null, null));
    }

    private long value(long id, String key, boolean trash) {
        Uri uri = trash ? NoteFeatures.TRASH_URI : NotePad.Notes.CONTENT_URI;
        Cursor cursor = resolver.query(uri, new String[] { key }, "_id=?", new String[] { "" + id }, null);
        try { assertTrue(cursor.moveToFirst()); return cursor.getLong(0); } finally { cursor.close(); }
    }

    private void main(Runnable action) { getInstrumentation().runOnMainSync(action); getInstrumentation().waitForIdleSync(); }
    private void search(final String query) {
        main(new Runnable() { @Override public void run() {
            ((SearchView) list.findViewById(R.id.search_notes)).setQuery(query, false);
        }});
    }
    private List<Long> rows() {
        final ArrayList<Long> ids = new ArrayList<Long>();
        main(new Runnable() { @Override public void run() {
            for (int i = 0; i < list.getListAdapter().getCount(); i++) ids.add(list.getListAdapter().getItemId(i));
        }});
        return ids;
    }
    private void awaitRows(long... ids) {
        ArrayList<Long> expected = new ArrayList<Long>(); for (long id : ids) expected.add(id);
        long end = SystemClock.uptimeMillis() + 8000;
        do { if (expected.equals(rows())) return; SystemClock.sleep(60); } while (SystemClock.uptimeMillis() < end);
        assertEquals(expected, rows());
    }
    private void click(final int id) {
        main(new Runnable() { @Override public void run() { assertTrue(list.findViewById(id).performClick()); }});
    }
    private AccessibilityNodeInfo find(AccessibilityNodeInfo root, String label, boolean description) {
        if (root == null) return null;
        CharSequence value = description ? root.getContentDescription() : root.getText();
        if ((label.contentEquals(value == null ? "" : value)
                || (!description && label.contentEquals(root.getContentDescription() == null
                        ? "" : root.getContentDescription()))) && root.isClickable()) return root;
        for (int i = 0; i < root.getChildCount(); i++) {
            AccessibilityNodeInfo result = find(root.getChild(i), label, description);
            if (result != null) return result;
        }
        return null;
    }
    private void tap(String label) { tap(label, false); }
    private void tap(String label, boolean description) {
        long end = SystemClock.uptimeMillis() + 8000;
        do {
            AccessibilityNodeInfo target = find(getInstrumentation().getUiAutomation().getRootInActiveWindow(), label, description);
            if (target != null) {
                assertTrue(target.performAction(AccessibilityNodeInfo.ACTION_CLICK));
                getInstrumentation().waitForIdleSync(); SystemClock.sleep(120); return;
            }
            SystemClock.sleep(80);
        } while (SystemClock.uptimeMillis() < end);
        fail("Missing action " + label);
    }
    private void scope(String name) {
        if ("最近删除".equals(name)) { tap("最近删除", true); return; }
        tap("笔记", true); tap("切换笔记分类", true); tap(name);
    }
    private void longTap(String label) {
        SystemClock.sleep(500);
        AccessibilityNodeInfo target = find(getInstrumentation().getUiAutomation().getRootInActiveWindow(), label, false);
        assertNotNull("Missing category " + label, target);
        Rect area = new Rect(); target.getBoundsInScreen(area);
        long down = SystemClock.uptimeMillis();
        getInstrumentation().sendPointerSync(MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, area.centerX(), area.centerY(), 0));
        SystemClock.sleep(800);
        getInstrumentation().sendPointerSync(MotionEvent.obtain(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, area.centerX(), area.centerY(), 0));
        getInstrumentation().waitForIdleSync(); SystemClock.sleep(120);
    }
    private void select(final int position) {
        main(new Runnable() { @Override public void run() {
            View row = list.getListAdapter().getView(position, null, list.getListView());
            list.getListView().getOnItemLongClickListener().onItemLongClick(list.getListView(), row,
                    position, list.getListAdapter().getItemId(position));
        }});
    }
    private void swipeFirst(boolean left) {
        final Rect bounds = new Rect();
        main(new Runnable() { @Override public void run() {
            View row = list.getListView().getChildAt(0);
            int[] location = new int[2]; row.getLocationOnScreen(location);
            bounds.set(location[0], location[1], location[0] + row.getWidth(), location[1] + row.getHeight());
        }});
        float start = left ? bounds.right - 60 : bounds.left + 60;
        float end = left ? bounds.left + 60 : bounds.right - 60;
        long down = SystemClock.uptimeMillis();
        getInstrumentation().sendPointerSync(MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, start, bounds.top + 75, 0));
        for (int i = 1; i <= 12; i++) {
            SystemClock.sleep(20);
            getInstrumentation().sendPointerSync(MotionEvent.obtain(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE,
                    start + (end - start) * i / 12, bounds.top + 75, 0));
        }
        getInstrumentation().sendPointerSync(MotionEvent.obtain(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP,
                end, bounds.top + 75, 0));
        getInstrumentation().waitForIdleSync(); SystemClock.sleep(540);
    }
    private void screenshot(String name) throws Exception {
        SystemClock.sleep(250);
        Bitmap image = getInstrumentation().getUiAutomation().takeScreenshot();
        File directory = new File(getInstrumentation().getTargetContext().getFilesDir(), "extension_checks");
        directory.mkdirs();
        FileOutputStream output = new FileOutputStream(new File(directory, name + ".png"));
        try { image.compress(Bitmap.CompressFormat.PNG, 100, output); }
        finally { output.close(); image.recycle(); }
    }

    private AccessibilityNodeInfo editable(AccessibilityNodeInfo node) {
        if (node == null) return null;
        if ("android.widget.EditText".contentEquals(node.getClassName())) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo found = editable(node.getChild(i));
            if (found != null) return found;
        }
        return null;
    }

    private void enterCategoryName(String name) {
        AccessibilityNodeInfo input = editable(getInstrumentation().getUiAutomation().getRootInActiveWindow());
        assertNotNull(input);
        Bundle arguments = new Bundle();
        arguments.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, name);
        assertTrue(input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments));
        getInstrumentation().waitForIdleSync();
    }

    public void testCategoryCreateBulkMoveAndLongPressDeleteFromPicker() throws Exception {
        String name = prefix + "学习";
        select(0); click(R.id.move_selected); tap("新建文件夹");
        screenshot("居中分类输入弹窗"); enterCategoryName(name); tap("确定");
        long categoryId = 0;
        for (NoteFeatures.Category category : NoteFeatures.categories(getInstrumentation().getTargetContext())) {
            if (name.equals(category.name)) {
                categoryId = category.id;
                categories.add(ContentUris.withAppendedId(NoteFeatures.CATEGORIES_URI, categoryId));
            }
        }
        assertTrue(categoryId > 0); awaitRows(a, b, c);
        select(0); click(R.id.select_all); click(R.id.move_selected); tap(name);
        assertEquals(categoryId, value(a, "category_id", false));
        assertEquals(categoryId, value(b, "category_id", false));
        assertEquals(categoryId, value(c, "category_id", false));
        scope(name); awaitRows(a, b, c); search(prefix); awaitRows(a, b, c);
        screenshot("分类筛选与笔记数量");
        select(0); click(R.id.move_selected);
        screenshot("简化分类选择");
        assertNull(find(getInstrumentation().getUiAutomation().getRootInActiveWindow(), "＋ 新建分类", false));
        longTap(name); tap("取消");
        assertEquals(categoryId, value(a, "category_id", false));
        longTap(name); screenshot("长按删除分类确认"); tap("删除文件夹"); tap("仅删除文件夹，保留笔记"); tap("删除");
        tap("取消");
        awaitRows(a, b, c);
        assertEquals(0, value(a, "category_id", false));
        assertEquals(0, value(b, "category_id", false));
        assertEquals(0, value(c, "category_id", false));
        assertEquals(1609459200300L, value(a, "modified", false));
    }

    public void testCategoryScopesLongPressDeleteAndProtectedEntries() throws Exception {
        long id = category(prefix + "分类"); update(a, "category_id", id); update(b, "category_id", id);
        update(b, "deleted_at", recentDeletion); awaitRows(a, c);
        scope(prefix + "分类"); search(prefix); awaitRows(a);
        tap("切换笔记分类", true);
        screenshot("不含管理入口的分类切换");
        assertNull(find(getInstrumentation().getUiAutomation().getRootInActiveWindow(), "最近删除", false));
        assertNull(find(getInstrumentation().getUiAutomation().getRootInActiveWindow(), "管理分类", false));
        for (String builtin : new String[] {"全部", "未分类"}) {
            longTap(builtin);
            screenshot("长按系统分类_" + builtin);
            assertNull(find(getInstrumentation().getUiAutomation().getRootInActiveWindow(), "删除分类", false));
        }
        longTap(prefix + "分类"); screenshot("切换列表长按分类后"); tap("取消");
        assertEquals(id, value(a, "category_id", false));
        longTap(prefix + "分类"); tap("删除文件夹"); tap("仅删除文件夹，保留笔记"); tap("删除"); awaitRows(a, c);
        assertEquals(0, value(a, "category_id", false)); assertEquals(0, value(b, "category_id", true));
        assertEquals(recentDeletion, value(b, "deleted_at", true));
        assertEquals(1609459200300L, value(a, "modified", false));
    }

    private View recycledSearchRow;
    private void assertHighlights(final long id, final String query, final int titleCount, final int bodyCount) {
        final int[] counts = {-1, -1};
        final String[] displayed = {"", ""};
        long deadline = SystemClock.uptimeMillis() + 8000;
        do {
            main(new Runnable() { @Override public void run() {
                for (int position = 0; position < list.getListAdapter().getCount(); position++) {
                    if (list.getListAdapter().getItemId(position) != id) continue;
                    recycledSearchRow = list.getListAdapter().getView(position, recycledSearchRow, list.getListView());
                    int[] fields = {android.R.id.text1, R.id.note_preview};
                    for (int i = 0; i < fields.length; i++) {
                        CharSequence text = ((TextView) recycledSearchRow.findViewById(fields[i])).getText();
                        displayed[i] = text.toString(); counts[i] = 0;
                        if (!(text instanceof android.text.Spanned)) continue;
                        android.text.Spanned styled = (android.text.Spanned) text;
                        android.text.style.ForegroundColorSpan[] spans = styled.getSpans(0, text.length(), android.text.style.ForegroundColorSpan.class);
                        for (android.text.style.ForegroundColorSpan span : spans) {
                            String match = text.subSequence(styled.getSpanStart(span), styled.getSpanEnd(span)).toString();
                            if (query == null || !query.equalsIgnoreCase(match) || span.getForegroundColor() != 0xFFD4AA00) {
                                counts[i] = -999; break;
                            }
                            counts[i]++;
                        }
                    }
                }
            }});
            if (counts[0] == titleCount && counts[1] == bodyCount) return;
            SystemClock.sleep(60);
        } while (SystemClock.uptimeMillis() < deadline);
        assertEquals("Title: " + displayed[0], titleCount, counts[0]);
        assertEquals("Body: " + displayed[1], bodyCount, counts[1]);
    }

    public void testSearchHighlightsRepeatedTitleAndDeepBodyAndClearsRecycledRows() throws Exception {
        StringBuilder body = new StringBuilder(prefix + "正文 ");
        for (int i = 0; i < 100; i++) body.append("前文内容 ");
        body.append("figure 和 FIGURE，中文匹配中文，特殊字符 %_ 仍是原文。");
        final String original = body.toString();
        ContentValues values = new ContentValues(); values.put("title", prefix + " FiGuRe figure 中文");
        values.put("note", original); resolver.update(NoteFeatures.noteUri(a), values, null, null);
        search("figure"); awaitRows(a); assertHighlights(a, "figure", 2, 2);
        screenshot("标题正文黄色搜索标记");
        search("中文"); awaitRows(a); assertHighlights(a, "中文", 1, 2);
        search("%_"); awaitRows(a); assertHighlights(a, "%_", 0, 1);
        search("not-found-" + prefix); awaitRows();
        search(""); assertHighlights(a, null, 0, 0);
        Cursor cursor = resolver.query(NoteFeatures.noteUri(a), new String[]{"note","modified"}, null, null, null);
        try { assertTrue(cursor.moveToFirst()); assertEquals(original, cursor.getString(0)); assertEquals(1609459200300L, cursor.getLong(1)); }
        finally { cursor.close(); }
        search(prefix); awaitRows(a, b, c);
    }

    public void testUntitledSearchShowsDeepBodyMatchAndCategorySearchStaysScoped() throws Exception {
        ContentValues values = new ContentValues(); values.put("title", "");
        StringBuilder body = new StringBuilder(prefix + "无标题首行\n");
        for (int i = 0; i < 80; i++) body.append("其他段落 ");
        body.append("关键词测试"); values.put("note", body.toString());
        resolver.update(NoteFeatures.noteUri(a), values, null, null);
        long group = category(prefix + "筛选"); update(a, "category_id", group);
        scope(prefix + "筛选"); search("关键词"); awaitRows(a);
        assertHighlights(a, "关键词", 0, 1);
        search("丙"); awaitRows();
        search("关键词"); awaitRows(a); assertHighlights(a, "关键词", 0, 1);
        StringBuilder longTitle = new StringBuilder(prefix);
        for (int i = 0; i < 60; i++) longTitle.append("很长的标题");
        longTitle.append("关键词");
        ContentValues title = new ContentValues(); title.put("title", longTitle.toString());
        resolver.update(NoteFeatures.noteUri(a), title, null, null);
        assertHighlights(a, "关键词", 1, 1);
        screenshot("长标题命中词保持可见");
    }

    public void testEditorDeletingCurrentCategoryDoesNotSaveOrphanedCategory() throws Exception {
        final long id = category(prefix + "编辑分类"); update(a, "category_id", id);
        Intent intent = new Intent(Intent.ACTION_EDIT, NoteFeatures.noteUri(a),
                getInstrumentation().getTargetContext(), NoteEditor.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        editor = getInstrumentation().startActivitySync(intent); getInstrumentation().waitForIdleSync();
        main(new Runnable() { @Override public void run() { editor.findViewById(R.id.editor_category).performClick(); }});
        longTap(prefix + "编辑分类"); tap("删除文件夹"); tap("仅删除文件夹，保留笔记"); tap("删除"); tap("取消");
        main(new Runnable() { @Override public void run() { editor.onBackPressed(); }});
        assertEquals(0, value(a, "category_id", false));
        assertEquals(1609459200300L, value(a, "modified", false));
    }

    public void testMigrationPreservesLegacyNotesAndDefaults() {
        SQLiteDatabase db = SQLiteDatabase.create(null);
        NotePadProvider.DatabaseHelper helper = new NotePadProvider.DatabaseHelper(getInstrumentation().getTargetContext());
        try {
            db.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY,title TEXT,note TEXT,created INTEGER,modified INTEGER)");
            db.execSQL("INSERT INTO notes VALUES (17,'旧标题','中文正文',123,456)");
            helper.onUpgrade(db, 2, 3);
            Cursor cursor = db.rawQuery("SELECT * FROM notes WHERE _id=17", null);
            try {
                assertTrue(cursor.moveToFirst()); assertEquals("旧标题", cursor.getString(cursor.getColumnIndexOrThrow("title")));
                assertEquals("中文正文", cursor.getString(cursor.getColumnIndexOrThrow("note")));
                assertEquals(123, cursor.getLong(cursor.getColumnIndexOrThrow("created")));
                assertEquals(456, cursor.getLong(cursor.getColumnIndexOrThrow("modified")));
                for (String column : Arrays.asList("pinned", "background", "category_id", "deleted_at"))
                    assertEquals(0, cursor.getLong(cursor.getColumnIndexOrThrow(column)));
            } finally { cursor.close(); }
            ContentValues category = new ContentValues(); category.put("name", "学习");
            assertTrue(db.insertOrThrow("categories", null, category) > 0);
        } finally { helper.close(); db.close(); }
    }

    public void testPinnedGroupsFollowAllFourSortOrders() throws Exception {
        update(a, "background", 4); update(b, "background", 1); update(c, "background", 3);
        update(a, "pinned", 1); update(c, "pinned", 1); awaitRows(a, c, b);
        main(new Runnable() { @Override public void run() {
            for (int i = 0; i < 3; i++) {
                View row = list.getListAdapter().getView(i, null, list.getListView());
                android.graphics.drawable.Drawable drawable = row.findViewById(R.id.note_card).getBackground();
                Rect bounds = new Rect(drawable.getBounds());
                Bitmap pixels = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
                drawable.setBounds(0, 0, 100, 100); drawable.draw(new android.graphics.Canvas(pixels));
                assertEquals(i < 2 ? 0xFFFFF6B8 : 0xFFFFFFFF, pixels.getPixel(50, 50));
                drawable.setBounds(bounds); pixels.recycle();
            }
        }});
        String[] options = { "按修改时间：旧到新", "按创建时间：新到旧", "按创建时间：旧到新", "按修改时间：新到旧" };
        long[][] expected = { {c, a, b}, {c, a, b}, {a, c, b}, {a, c, b} };
        for (int i = 0; i < options.length; i++) {
            getInstrumentation().invokeMenuActionSync(list, R.id.menu_sort, 0); tap(options[i]); awaitRows(expected[i]);
        }
        assertEquals(1609459200300L, value(a, "modified", false));
        swipeFirst(true); tap("取消置顶", true); awaitRows(c, a, b);
        screenshot("置顶与卡片列表");
    }

    public void testRealSwipeClassifyMoreMoveAndCategoryFilter() throws Exception {
        long id = category(prefix + "学习");
        final int[] before = new int[2];
        main(new Runnable() { @Override public void run() {
            before[0] = list.getListView().getChildAt(0).getHeight();
            before[1] = list.getListView().getChildAt(1).getTop();
        }});
        swipeFirst(true);
        main(new Runnable() { @Override public void run() {
            View row = list.getListView().getChildAt(0);
            assertEquals("Opening actions must not increase row height", before[0], row.getHeight());
            assertEquals("Opening actions must not move the next note", before[1], list.getListView().getChildAt(1).getTop());
            assertEquals(row.findViewById(R.id.note_card).getTop(), row.findViewById(R.id.note_actions).getTop());
            assertEquals(View.VISIBLE, row.findViewById(R.id.note_actions).getVisibility());
            assertEquals(View.INVISIBLE, row.findViewById(R.id.note_card).getVisibility());
        }});
        screenshot("左滑覆盖当前笔记");
        swipeFirst(false);
        main(new Runnable() { @Override public void run() {
            View row = list.getListView().getChildAt(0);
            assertEquals(View.GONE, row.findViewById(R.id.note_actions).getVisibility());
            assertEquals(View.VISIBLE, row.findViewById(R.id.note_card).getVisibility());
        }});
        swipeFirst(true);
        tap("移动"); tap(prefix + "学习");
        assertEquals(id, value(a, "category_id", false));
        awaitRows(a, b, c);
        swipeFirst(true); tap("移动"); tap("未分类");
        assertEquals(0, value(a, "category_id", false));
        update(a, "category_id", id); update(c, "category_id", id);
        scope(prefix + "学习"); awaitRows(a, c);
        search(prefix + "丙"); awaitRows(c);
        Instrumentation.ActivityMonitor monitor = getInstrumentation().addMonitor(NotesList.class.getName(), null, false);
        main(new Runnable() { @Override public void run() { list.recreate(); }});
        list = (NotesList) getInstrumentation().waitForMonitorWithTimeout(monitor, 8000);
        getInstrumentation().removeMonitor(monitor); assertNotNull(list);
        awaitRows(c);
    }

    public void testTrashBatchRestoreAndPermanentDeleteAreScoped() throws Exception {
        select(0); click(R.id.select_all); click(R.id.delete_selected); tap("删除"); awaitRows();
        assertTrue(value(a, "deleted_at", true) > 0);
        assertEquals(1609459200300L, value(a, "modified", true));
        scope("最近删除"); search(prefix); awaitRows(c, b, a);
        screenshot("最近删除列表");
        select(0); click(R.id.select_all); click(R.id.restore_selected); awaitRows();
        scope("全部"); search(prefix); awaitRows(a, b, c);
        select(0); click(R.id.delete_selected); tap("删除"); awaitRows(b, c);
        scope("最近删除"); search(prefix); awaitRows(a);
        select(0); click(R.id.delete_selected); tap("取消"); awaitRows(a);
        click(R.id.delete_selected); tap("彻底删除"); awaitRows();
        Cursor cursor = resolver.query(NoteFeatures.TRASH_URI, null, "_id=?", new String[] { ""+a }, null);
        try { assertEquals(0, cursor.getCount()); } finally { cursor.close(); }
        assertEquals(1609459200200L, value(b, "modified", false));
    }

    public void testCategoryRenameDeletePreservesActiveAndDeletedNotes() {
        long id = category(prefix + "分类");
        update(a, "category_id", id); update(b, "category_id", id);
        update(b, "deleted_at", recentDeletion);
        ContentValues name = new ContentValues(); name.put("name", prefix + "更名");
        Uri uri = ContentUris.withAppendedId(NoteFeatures.CATEGORIES_URI, id);
        assertEquals(1, resolver.update(uri, name, null, null));
        assertEquals(prefix + "更名", NoteFeatures.categoryName(getInstrumentation().getTargetContext(), id));
        assertEquals(1, resolver.delete(uri, null, null));
        assertEquals(0, value(a, "category_id", false)); assertEquals(0, value(b, "category_id", true));
        assertEquals(recentDeletion, value(b, "deleted_at", true));
        assertEquals(1609459200300L, value(a, "modified", false));
    }

    public void testBackgroundFontPersistenceAndUpdatedTime() throws Exception {
        final Intent intent = new Intent(Intent.ACTION_EDIT, NoteFeatures.noteUri(a),
                getInstrumentation().getTargetContext(), NoteEditor.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        editor = getInstrumentation().startActivitySync(intent);
        getInstrumentation().waitForIdleSync();
        tap("页面调节", true); tap("纸张颜色：浅黄", true); tap("字号：大", true);
        screenshot("页面调节面板"); tap("关闭页面调节", true);
        main(new Runnable() { @Override public void run() { editor.onBackPressed(); }});
        assertEquals(1, value(a, "background", false)); assertTrue(value(a, "modified", false)>1609459200300L);
        final long savedTime = value(a, "modified", false);
        editor = getInstrumentation().startActivitySync(intent); getInstrumentation().waitForIdleSync();
        main(new Runnable() { @Override public void run() {
            assertEquals(NoteFeatures.COLORS[1], NoteFeatures.color(((NotePaper) editor.findViewById(R.id.editor_paper).getBackground()).background));
            float sp = ((EditText) editor.findViewById(R.id.note)).getTextSize()
                    / editor.getResources().getDisplayMetrics().scaledDensity;
            assertEquals(20f, sp, 0.2f);
        }});
        screenshot("浅黄笔记编辑页");
        Instrumentation.ActivityMonitor monitor = getInstrumentation().addMonitor(NoteEditor.class.getName(), null, false);
        main(new Runnable() { @Override public void run() { editor.recreate(); }});
        Activity recreated = getInstrumentation().waitForMonitorWithTimeout(monitor, 8000);
        getInstrumentation().removeMonitor(monitor); assertNotNull(recreated); editor = recreated;
        getInstrumentation().waitForIdleSync();
        main(new Runnable() { @Override public void run() {
            assertEquals(NoteFeatures.COLORS[1], NoteFeatures.color(((NotePaper) editor.findViewById(R.id.editor_paper).getBackground()).background));
            editor.onBackPressed();
        }});
        assertEquals(savedTime, value(a, "modified", false));
    }

    private void openImportance() {
        swipeFirst(true); tap("重要度");
    }

    private void assertImportanceBadge(final int position, final String label) {
        final int[] visibility = { -1 };
        final String[] text = { null };
        int expected = label == null ? View.GONE : View.VISIBLE;
        long deadline = SystemClock.uptimeMillis() + 8000;
        do {
            main(new Runnable() { @Override public void run() {
                if (position >= list.getListAdapter().getCount()) return;
                View row = list.getListAdapter().getView(position, null, list.getListView());
                TextView badge = (TextView) row.findViewById(R.id.note_importance);
                visibility[0] = badge.getVisibility(); text[0] = badge.getText().toString();
            }});
            if (visibility[0] == expected && (label == null || label.equals(text[0]))) return;
            SystemClock.sleep(60);
        } while (SystemClock.uptimeMillis() < deadline);
        assertEquals(expected, visibility[0]);
        if (label != null) assertEquals(label, text[0]);
    }

    public void testImportanceMorePickerSaveCancelResetAndRecreate() throws Exception {
        assertEquals(0, value(a, "importance", false)); assertImportanceBadge(0, null);
        openImportance(); screenshot("重要度设置面板"); tap("非常重要"); awaitRows(a, b, c);
        assertEquals(2, value(a, "importance", false)); assertImportanceBadge(0, "!! 非常重要");
        assertTrue(value(a, "modified", false)>1609459200300L);
        update(b, "importance", 1); awaitRows(a, b, c);
        assertImportanceBadge(1, "! 重要"); assertImportanceBadge(2, null);
        screenshot("三级重要度列表");
        openImportance();
        AccessibilityNodeInfo selected = find(getInstrumentation().getUiAutomation().getRootInActiveWindow(), "非常重要", false);
        assertNotNull(selected); assertTrue("Current importance must be checked", selected.isSelected());
        tap("关闭重要度", true);
        assertEquals(2, value(a, "importance", false));
        main(new Runnable() { @Override public void run() { list.onBackPressed(); }});
        Instrumentation.ActivityMonitor monitor = getInstrumentation().addMonitor(NotesList.class.getName(), null, false);
        main(new Runnable() { @Override public void run() { list.recreate(); }});
        list = (NotesList) getInstrumentation().waitForMonitorWithTimeout(monitor, 8000);
        getInstrumentation().removeMonitor(monitor); assertNotNull(list); awaitRows(a, b, c);
        assertImportanceBadge(0, "!! 非常重要");
        openImportance(); tap("重要"); awaitRows(a, b, c);
        assertEquals(1, value(a, "importance", false)); assertImportanceBadge(0, "! 重要");
        openImportance(); tap("普通"); awaitRows(a, b, c);
        assertEquals(0, value(a, "importance", false)); assertImportanceBadge(0, null);
        assertTrue(value(a, "modified", false)>1609459200300L);
    }

    public void testImportanceSortKeepsPinsFirstAndSurvivesFilterTrashRestore() throws Exception {
        update(b, "importance", 1); update(c, "importance", 2); update(a, "pinned", 1);
        // Importance does not change the existing time sort unless the user chooses it.
        awaitRows(a, b, c);
        getInstrumentation().invokeMenuActionSync(list, R.id.menu_sort, 0); tap("按重要度：高到低");
        awaitRows(a, c, b); assertEquals(4, list.getPreferences(0).getInt("sort_order", -1));
        update(b, "pinned", 1); awaitRows(b, a, c);
        update(b, "pinned", 0); awaitRows(a, c, b);
        long group = category(prefix + "重要度分类"); update(a, "category_id", group); update(c, "category_id", group);
        scope(prefix + "重要度分类"); search(prefix); awaitRows(a, c);
        search(prefix + "丙"); awaitRows(c); assertImportanceBadge(0, "!! 非常重要");
        Instrumentation.ActivityMonitor monitor = getInstrumentation().addMonitor(NotesList.class.getName(), null, false);
        main(new Runnable() { @Override public void run() { list.recreate(); }});
        list = (NotesList) getInstrumentation().waitForMonitorWithTimeout(monitor, 8000);
        getInstrumentation().removeMonitor(monitor); assertNotNull(list); awaitRows(c);
        select(0); click(R.id.delete_selected); tap("删除"); awaitRows();
        scope("最近删除"); search(prefix); awaitRows(c);
        assertEquals(2, value(c, "importance", true)); assertImportanceBadge(0, "!! 非常重要");
        select(0); click(R.id.restore_selected); awaitRows();
        scope("全部"); search(prefix); awaitRows(a, c, b);
        assertEquals(2, value(c, "importance", false));
        assertEquals(1609459200100L, value(c, "modified", false));
        getInstrumentation().invokeMenuActionSync(list, R.id.menu_sort, 0); tap("按修改时间：新到旧");
        awaitRows(a, b, c);
    }

    public void testImportanceMigrationFromV2AndV3PreservesMetadataAndCategories() {
        for (int oldVersion : new int[] { 2, 3 }) {
            SQLiteDatabase db = SQLiteDatabase.create(null);
            NotePadProvider.DatabaseHelper helper = new NotePadProvider.DatabaseHelper(getInstrumentation().getTargetContext());
            try {
                db.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY,title TEXT,note TEXT,created INTEGER,modified INTEGER)");
                db.execSQL("INSERT INTO notes VALUES (17,'旧标题','中文正文',123,456)");
                if (oldVersion == 3) {
                    db.execSQL("ALTER TABLE notes ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0");
                    db.execSQL("ALTER TABLE notes ADD COLUMN background INTEGER NOT NULL DEFAULT 0");
                    db.execSQL("ALTER TABLE notes ADD COLUMN category_id INTEGER NOT NULL DEFAULT 0");
                    db.execSQL("ALTER TABLE notes ADD COLUMN deleted_at INTEGER NOT NULL DEFAULT 0");
                    db.execSQL("UPDATE notes SET pinned=1,background=4,category_id=7,deleted_at=9000");
                    db.execSQL("CREATE TABLE categories (_id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL UNIQUE)");
                    db.execSQL("INSERT INTO categories VALUES (7,'保留分类')");
                }
                helper.onUpgrade(db, oldVersion, 4);
                Cursor cursor = db.rawQuery("SELECT * FROM notes WHERE _id=17", null);
                try {
                    assertTrue(cursor.moveToFirst()); assertEquals("旧标题", cursor.getString(cursor.getColumnIndexOrThrow("title")));
                    assertEquals("中文正文", cursor.getString(cursor.getColumnIndexOrThrow("note")));
                    assertEquals(123, cursor.getLong(cursor.getColumnIndexOrThrow("created")));
                    assertEquals(456, cursor.getLong(cursor.getColumnIndexOrThrow("modified")));
                    assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("importance")));
                    if (oldVersion == 3) {
                        assertEquals(1, cursor.getInt(cursor.getColumnIndexOrThrow("pinned")));
                        assertEquals(4, cursor.getInt(cursor.getColumnIndexOrThrow("background")));
                        assertEquals(7, cursor.getInt(cursor.getColumnIndexOrThrow("category_id")));
                        assertEquals(9000, cursor.getLong(cursor.getColumnIndexOrThrow("deleted_at")));
                    }
                } finally { cursor.close(); }
                if (oldVersion == 3) {
                    Cursor category = db.rawQuery("SELECT name FROM categories WHERE _id=7", null);
                    try { assertTrue(category.moveToFirst()); assertEquals("保留分类", category.getString(0)); }
                    finally { category.close(); }
                }
            } finally { helper.close(); db.close(); }
        }
    }

    public void testImportanceRejectsInvalidWritesWithoutChangingNotes() {
        for (String invalid : new String[] { null, "-1", "3", "1.5", "abc" }) {
            ContentValues values = new ContentValues();
            if (invalid == null) values.putNull("importance"); else values.put("importance", invalid);
            try { resolver.update(NoteFeatures.noteUri(a), values, null, null); fail("Accepted invalid importance: " + invalid); }
            catch (IllegalArgumentException expected) { }
            try {
                Uri inserted = resolver.insert(NotePad.Notes.CONTENT_URI, values);
                if (inserted != null) notes.add(inserted);
                fail("Inserted invalid importance: " + invalid);
            } catch (IllegalArgumentException expected) { }
        }
        assertEquals(0, value(a, "importance", false));
        assertEquals(1609459200300L, value(a, "modified", false));
    }


    private void assertNavigation(final int selected) {
        final int[] state = new int[3];
        main(new Runnable() { @Override public void run() {
            ViewGroup nav = (ViewGroup) list.findViewById(R.id.bottom_navigation);
            for (int i = 0; i < 3; i++) state[i] = nav.getChildAt(i).isSelected() ? 1 : 0;
        }});
        for (int i = 0; i < 3; i++) assertEquals(i == selected ? 1 : 0, state[i]);
    }

    public void testBottomNavigationAndTrashRecreation() throws Exception {
        assertNavigation(0); screenshot("底部导航_笔记");
        tap("切换笔记分类", true);
        assertNull(find(getInstrumentation().getUiAutomation().getRootInActiveWindow(), "最近删除", false));
        tap("取消");
        update(a, "deleted_at", recentDeletion); awaitRows(b, c);
        tap("最近删除", true); search(prefix); awaitRows(a); assertNavigation(2);
        screenshot("底部导航_最近删除");
        Instrumentation.ActivityMonitor monitor = getInstrumentation().addMonitor(NotesList.class.getName(), null, false);
        main(new Runnable() { @Override public void run() { list.recreate(); }});
        list = (NotesList) getInstrumentation().waitForMonitorWithTimeout(monitor, 8000);
        getInstrumentation().removeMonitor(monitor); assertNotNull(list); awaitRows(a); assertNavigation(2);
        select(0); click(R.id.restore_selected); awaitRows();
        tap("笔记", true); search(prefix); awaitRows(a, b, c); assertNavigation(0);
        select(0);
        final int[] visibility = {-1};
        main(new Runnable() { @Override public void run() {
            visibility[0] = list.findViewById(R.id.bottom_navigation).getVisibility();
        }});
        assertEquals(View.GONE, visibility[0]); click(R.id.cancel_selection); assertNavigation(0);
    }

    private AccessibilityNodeInfo taskInput(AccessibilityNodeInfo root) {
        if (root == null) return null;
        if ("android.widget.EditText".contentEquals(root.getClassName())) return root;
        for (int i = 0; i < root.getChildCount(); i++) {
            AccessibilityNodeInfo input = taskInput(root.getChild(i)); if (input != null) return input;
        }
        return null;
    }
    private void enterTask(String text) {
        AccessibilityNodeInfo input = taskInput(getInstrumentation().getUiAutomation().getRootInActiveWindow());
        assertNotNull(input);
        Bundle args = new Bundle(); args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        assertTrue(input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args));
        getInstrumentation().waitForIdleSync();
    }
    private TodoStore.Item task(String title) {
        TodoStore store = new TodoStore(getInstrumentation().getTargetContext());
        try { for (TodoStore.Item item : store.items()) if (title.equals(item.text)) return item; }
        finally { store.close(); }
        return null;
    }

    public void testTodoCreateCompleteEditPersistAndDelete() throws Exception {
        final String title = prefix + "准备实验报告";
        tap("待办", true); assertNavigation(1);
        final int[] visible = {-1, -1};
        main(new Runnable() { @Override public void run() {
            visible[0] = list.findViewById(R.id.notes_content).getVisibility();
            visible[1] = list.findViewById(R.id.search_notes).getVisibility();
        }});
        assertEquals(View.GONE, visible[0]); assertEquals(View.GONE, visible[1]);
        getInstrumentation().invokeMenuActionSync(list, R.id.menu_add, 0);
        tap("保存"); assertNotNull(taskInput(getInstrumentation().getUiAutomation().getRootInActiveWindow()));
        enterTask(title); tap("保存");
        assertNotNull(task(title)); assertFalse(task(title).done);
        tap("完成待办：" + title, true); assertTrue(task(title).done);
        screenshot("底部导航_待办");
        Instrumentation.ActivityMonitor monitor = getInstrumentation().addMonitor(NotesList.class.getName(), null, false);
        main(new Runnable() { @Override public void run() { list.recreate(); }});
        list = (NotesList) getInstrumentation().waitForMonitorWithTimeout(monitor, 8000);
        getInstrumentation().removeMonitor(monitor); assertNotNull(list); assertNavigation(1);
        tap("标为未完成：" + title, true); assertFalse(task(title).done);
        tap(title + "，未完成，点击编辑，长按删除", true);
        enterTask(title + "已修改"); tap("保存"); assertNull(task(title)); assertNotNull(task(title + "已修改"));
        tap("最近删除", true); assertNavigation(2);
        tap("待办", true); assertNavigation(1); assertNotNull(task(title + "已修改"));
        longTap(title + "已修改，未完成，点击编辑，长按删除"); tap("取消");
        assertNotNull(task(title + "已修改"));
        longTap(title + "已修改，未完成，点击编辑，长按删除"); tap("删除");
        assertNull(task(title + "已修改"));
        main(new Runnable() { @Override public void run() { list.onBackPressed(); }});
        assertNavigation(0); search(prefix); awaitRows(a, b, c);
    }


    public void testThirtyDayRetentionBoundaryAndRestoredNotesAreProtected() {
        SQLiteDatabase db = SQLiteDatabase.create(null);
        long now = 1800000000000L;
        try {
            db.execSQL("CREATE TABLE notes (_id INTEGER PRIMARY KEY,deleted_at INTEGER,title TEXT)");
            db.execSQL("INSERT INTO notes VALUES (1,0,'active')");
            db.execSQL("INSERT INTO notes VALUES (2,?,'expired')", new Object[] {now-TrashRetention.RETENTION});
            db.execSQL("INSERT INTO notes VALUES (3,?,'still retained')", new Object[] {now-TrashRetention.RETENTION+1});
            db.execSQL("INSERT INTO notes VALUES (4,?,'older')", new Object[] {now-TrashRetention.RETENTION-1});
            db.execSQL("INSERT INTO notes VALUES (5,?,'future')", new Object[] {now+1000});
            assertEquals(2,TrashRetention.purge(db,now));
            assertEquals(0,TrashRetention.purge(db,now));
            Cursor rows=db.rawQuery("SELECT _id FROM notes ORDER BY _id",null);
            try { assertEquals(3,rows.getCount()); rows.moveToFirst(); assertEquals(1,rows.getInt(0));
                rows.moveToNext(); assertEquals(3,rows.getInt(0)); rows.moveToNext(); assertEquals(5,rows.getInt(0)); }
            finally { rows.close(); }
            db.execSQL("UPDATE notes SET deleted_at=0 WHERE _id=3");
            assertEquals(0,TrashRetention.purge(db,now+1000));
            assertEquals(30,TrashRetention.remainingDays(now,now));
            assertEquals(30,TrashRetention.remainingDays(now+1000,now));
            assertEquals(29,TrashRetention.remainingDays(now-TrashRetention.DAY,now));
            assertEquals(1,TrashRetention.remainingDays(now-TrashRetention.RETENTION+1,now));
            assertEquals(0,TrashRetention.remainingDays(now-TrashRetention.RETENTION,now));
        } finally { db.close(); }
    }

    public void testProviderAutoPurgeAndTimestampBadgeRemainingDays() throws Exception {
        ContentValues values=new ContentValues();
        values.put("title",prefix+"过期"); values.put("note","expired");
        values.put("deleted_at",System.currentTimeMillis()-31*TrashRetention.DAY);
        Uri expired=resolver.insert(NotePad.Notes.CONTENT_URI,values); notes.add(expired);
        resolver.call(NotePad.Notes.CONTENT_URI,"purgeExpiredTrash",null,null);
        Cursor check=resolver.query(NoteFeatures.TRASH_URI,null,"_id=?",new String[]{""+ContentUris.parseId(expired)},null);
        try { assertEquals(0,check.getCount()); } finally { check.close(); }
        final boolean[] badge={false};
        main(new Runnable(){@Override public void run(){
            View row=list.getListAdapter().getView(0,null,list.getListView());
            badge[0]=row.findViewById(android.R.id.text2).getBackground()!=null
                && row.findViewById(R.id.trash_remaining).getVisibility()==View.GONE;
        }}); assertTrue(badge[0]); screenshot("浅灰时间标签_笔记");
        update(a,"deleted_at",System.currentTimeMillis()-2*TrashRetention.DAY); awaitRows(b,c);
        scope("最近删除"); search(prefix); awaitRows(a);
        final String[] remaining={null};
        main(new Runnable(){@Override public void run(){
            View row=list.getListAdapter().getView(0,null,list.getListView());
            remaining[0]=((TextView)row.findViewById(R.id.trash_remaining)).getText().toString();
        }}); assertEquals("剩余 28 天",remaining[0]); screenshot("浅灰时间标签_最近删除");
        select(0); click(R.id.restore_selected); awaitRows();
        scope("全部"); search(prefix); awaitRows(a,b,c);
    }

    public void testTodoColorMigrationKeepsLegacyFields() {
        SQLiteDatabase db=SQLiteDatabase.create(null);
        TodoStore helper=new TodoStore(getInstrumentation().getTargetContext());
        try {
            db.execSQL("CREATE TABLE todos (_id INTEGER PRIMARY KEY,text TEXT NOT NULL,done INTEGER NOT NULL DEFAULT 0,created INTEGER NOT NULL)");
            db.execSQL("INSERT INTO todos VALUES (7,'旧待办',1,123)"); helper.onUpgrade(db,1,2);
            Cursor row=db.rawQuery("SELECT * FROM todos",null);
            try { assertTrue(row.moveToFirst()); assertEquals("旧待办",row.getString(row.getColumnIndexOrThrow("text")));
                assertEquals(1,row.getInt(row.getColumnIndexOrThrow("done")));
                assertEquals(123,row.getLong(row.getColumnIndexOrThrow("created")));
                assertEquals(0,row.getInt(row.getColumnIndexOrThrow("color"))); }
            finally { row.close(); }
        } finally { db.close(); helper.close(); }
    }

    private android.widget.ListView todoList() {
        return (android.widget.ListView) list.findViewById(R.id.todo_content).findViewWithTag("todo_list");
    }
    private void swipeTodo(final long id, boolean right) {
        final Rect bounds=new Rect();
        main(new Runnable(){@Override public void run(){
            android.widget.ListView tasks=todoList();
            for(int i=0;i<tasks.getChildCount();i++) {
                int position=tasks.getFirstVisiblePosition()+i;
                if(tasks.getAdapter().getItemId(position)==id) {
                    View row=tasks.getChildAt(i).findViewWithTag("todo_card");
                    int[] xy=new int[2];row.getLocationOnScreen(xy);
                    bounds.set(xy[0],xy[1],xy[0]+row.getWidth(),xy[1]+row.getHeight());
                }
            }
        }}); assertTrue(bounds.width()>0);
        float start=bounds.left+bounds.width()*(right?.10f:.75f);
        float end=bounds.left+bounds.width()*(right?.90f:.25f);
        long down=SystemClock.uptimeMillis();
        getInstrumentation().sendPointerSync(MotionEvent.obtain(down,down,MotionEvent.ACTION_DOWN,start,bounds.centerY(),0));
        for(int i=1;i<=8;i++) {
            SystemClock.sleep(20);getInstrumentation().sendPointerSync(MotionEvent.obtain(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_MOVE,start+(end-start)*i/8,bounds.centerY(),0));
        }
        getInstrumentation().sendPointerSync(MotionEvent.obtain(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,end,bounds.centerY(),0));
        getInstrumentation().waitForIdleSync();SystemClock.sleep(540);
    }
    private void assertTodoCard(final long id,final boolean done,final int color) {
        final Bitmap[] image={null};
        final int[] actionCount={-1};
        main(new Runnable(){@Override public void run(){
            android.widget.ListView tasks=todoList();
            for(int i=0;i<tasks.getAdapter().getCount();i++)if(tasks.getAdapter().getItemId(i)==id){
                View row=tasks.getAdapter().getView(i,null,tasks); View card=row.findViewWithTag("todo_card");
                image[0]=Bitmap.createBitmap(4,4,Bitmap.Config.ARGB_8888);
                android.graphics.drawable.Drawable bg=card.getBackground();bg.setBounds(0,0,4,4);bg.draw(new android.graphics.Canvas(image[0]));
                actionCount[0]=((ViewGroup)row.findViewWithTag("todo_actions")).getChildCount();
            }
        }});
        assertNotNull(image[0]);assertEquals(done?TodoPanel.DONE_COLOR:TodoPanel.taskColor(color),image[0].getPixel(2,2));
        image[0].recycle();assertEquals(done?1:2,actionCount[0]);
    }

    private void touchTodoControl(String description) {
        SystemClock.sleep(700);
        AccessibilityNodeInfo node=find(getInstrumentation().getUiAutomation().getRootInActiveWindow(),description,false);
        assertNotNull(description,node);
        Rect bounds=new Rect(); node.getBoundsInScreen(bounds); assertTrue(bounds.height()>0);
        long down=SystemClock.uptimeMillis();
        getInstrumentation().sendPointerSync(MotionEvent.obtain(down,down,MotionEvent.ACTION_DOWN,bounds.centerX(),bounds.centerY(),0));
        getInstrumentation().sendPointerSync(MotionEvent.obtain(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,bounds.centerX(),bounds.centerY(),0));
        getInstrumentation().waitForIdleSync();SystemClock.sleep(200);
    }

    public void testTodoColorSwipeCompletionPersistenceAndDelete() throws Exception {
        String title=prefix+"彩色待办";
        tap("待办",true);tap("新建待办",true);enterTask(title);
        touchTodoControl("待办颜色：浅蓝");
        assertTrue(find(getInstrumentation().getUiAutomation().getRootInActiveWindow(),"待办颜色：浅蓝",true).isSelected());
        screenshot("待办新建与调色板");touchTodoControl("保存");
        TodoStore.Item item=task(title);assertNotNull(item);assertEquals(3,item.color);assertTodoCard(item.id,false,3);
        swipeTodo(item.id,false);screenshot("未完成待办滑动操作");tap("颜色",true);tap("待办颜色：浅粉",true);
        assertEquals(4,task(title).color);assertTodoCard(item.id,false,4);
        tap("完成待办："+title,true);assertTrue(task(title).done);assertTodoCard(item.id,true,4);
        screenshot("待办完成后灰色卡片");swipeTodo(item.id,false);
        assertNull(find(getInstrumentation().getUiAutomation().getRootInActiveWindow(),"颜色",true));
        screenshot("已完成待办只有删除");tap("删除",true);tap("取消");assertNotNull(task(title));
        main(new Runnable(){@Override public void run(){list.onBackPressed();}});
        tap("标为未完成："+title,true);assertTodoCard(item.id,false,4);
        Instrumentation.ActivityMonitor monitor=getInstrumentation().addMonitor(NotesList.class.getName(),null,false);
        main(new Runnable(){@Override public void run(){list.recreate();}});
        list=(NotesList)getInstrumentation().waitForMonitorWithTimeout(monitor,8000);getInstrumentation().removeMonitor(monitor);
        assertNotNull(list);assertEquals(4,task(title).color);assertTodoCard(item.id,false,4);
        swipeTodo(item.id,false);tap("删除",true);tap("删除");assertNull(task(title));
    }

    private long beijing(String value) throws Exception {
        java.text.SimpleDateFormat format=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",java.util.Locale.CHINA);
        format.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Shanghai"));
        return format.parse(value).getTime();
    }

    public void testFullTimestampsAndBeijingYearBoundary() throws Exception {
        java.util.TimeZone previous=java.util.TimeZone.getDefault();
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/New_York"));
            long now=beijing("2026-01-01 00:10");
            assertEquals("2026年01月01日 00:00",NoteDate.format(beijing("2026-01-01 00:00"),now));
            assertEquals("2025年12月31日 23:59",NoteDate.format(beijing("2025-12-31 23:59"),now));
            assertEquals("2024年02月29日 12:00",NoteDate.format(beijing("2024-02-29 12:00"),now));
            assertEquals("2026年11月05日 14:20",NoteDate.format(beijing("2026-11-05 14:20"),beijing("2026-11-21 08:00")));
        } finally { java.util.TimeZone.setDefault(previous); }
        // Existing list fixtures are in 2021: verify the actual row includes the complete date and time.
        main(new Runnable(){@Override public void run(){
            View row=list.getListAdapter().getView(0,null,list.getListView());
            assertEquals("2021年01月01日 08:00",((TextView)row.findViewById(android.R.id.text2)).getText().toString());
        }});
        screenshot("跨年笔记完整时间戳");
        update(a,"modified",System.currentTimeMillis());
        search(prefix+"甲");awaitRows(a);
        final String expected=new java.text.SimpleDateFormat("yyyy年MM月dd日 HH:mm",java.util.Locale.CHINA) {{setTimeZone(java.util.TimeZone.getTimeZone("Asia/Shanghai"));}}.format(new java.util.Date());
        main(new Runnable(){@Override public void run(){
            View row=list.getListAdapter().getView(0,null,list.getListView());
            assertEquals(expected,((TextView)row.findViewById(android.R.id.text2)).getText().toString());
        }});
        update(a,"deleted_at",System.currentTimeMillis());scope("最近删除");search(prefix);awaitRows(a);
        main(new Runnable(){@Override public void run(){
            View row=list.getListAdapter().getView(0,null,list.getListView());
            assertEquals(expected,((TextView)row.findViewById(android.R.id.text2)).getText().toString());
        }});
        screenshot("最近删除完整时间戳");
    }

    private void dragPartially(final boolean todo, final long id, int dp, boolean cancel) throws Exception {
        final Rect bounds=new Rect(); final View[] row={null};
        main(new Runnable(){@Override public void run(){
            android.widget.ListView target=todo?todoList():list.getListView();
            for(int i=0;i<target.getChildCount();i++) {
                int pos=target.getFirstVisiblePosition()+i;
                if(target.getAdapter().getItemId(pos)==id){
                    row[0]=target.getChildAt(i);int[] xy=new int[2];row[0].getLocationOnScreen(xy);
                    bounds.set(xy[0],xy[1],xy[0]+row[0].getWidth(),xy[1]+row[0].getHeight());
                }
            }
        }});assertNotNull(row[0]);
        float start=bounds.centerX(),end=start+NoteFeatures.dp(list,Math.abs(dp))*(dp<0?-1:1);
        long down=SystemClock.uptimeMillis();
        getInstrumentation().sendPointerSync(MotionEvent.obtain(down,down,MotionEvent.ACTION_DOWN,start,bounds.centerY(),0));
        for(int i=1;i<=6;i++) {
            SystemClock.sleep(20);
            getInstrumentation().sendPointerSync(MotionEvent.obtain(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_MOVE,start+(end-start)*i/6,bounds.centerY(),0));
        }
        main(new Runnable(){@Override public void run(){
            float progress=RowReveal.from(row[0]).progress();
            assertTrue("Gesture must update the row before release",Math.abs(progress)>.01f && Math.abs(progress)<1);
            View actions=todo?row[0].findViewWithTag("todo_actions"):row[0].findViewById(R.id.note_actions);
            if(progress>0)assertTrue("Actions must fade progressively",actions.getAlpha()>0 && actions.getAlpha()<1);
        }});
        screenshot(todo?"待办滑动中间帧":"笔记滑动中间帧");
        getInstrumentation().sendPointerSync(MotionEvent.obtain(down,SystemClock.uptimeMillis(),cancel?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP,end,bounds.centerY(),0));
        SystemClock.sleep(540);getInstrumentation().waitForIdleSync();
        main(new Runnable(){@Override public void run(){assertEquals(0f,RowReveal.from(row[0]).progress(),.001f);}});
    }

    public void testTodoDirectionalSwipeAndCancelledDrag() throws Exception {
        final String title=prefix+"方向手势";
        TodoStore store=new TodoStore(getInstrumentation().getTargetContext());
        final long id;
        try {id=store.add(title,4);}finally{store.close();}
        tap("待办",true);
        dragPartially(true,id,-30,true);assertFalse(task(title).done);
        dragPartially(true,id,30,false);assertFalse(task(title).done);
        swipeTodo(id,false);assertFalse(task(title).done);
        assertNotNull(find(getInstrumentation().getUiAutomation().getRootInActiveWindow(),"颜色",true));
        swipeTodo(id,true);assertTrue(task(title).done);assertTodoCard(id,true,4);
        assertNull(find(getInstrumentation().getUiAutomation().getRootInActiveWindow(),"颜色",true));
        swipeTodo(id,true);assertFalse(task(title).done);assertTodoCard(id,false,4);
        tap("完成待办："+title,true);assertTrue(task(title).done);SystemClock.sleep(540);
        swipeTodo(id,true);assertFalse(task(title).done);assertTodoCard(id,false,4);
        Instrumentation.ActivityMonitor monitor=getInstrumentation().addMonitor(NotesList.class.getName(),null,false);
        main(new Runnable(){@Override public void run(){list.recreate();}});
        list=(NotesList)getInstrumentation().waitForMonitorWithTimeout(monitor,8000);getInstrumentation().removeMonitor(monitor);
        assertNotNull(list);assertFalse(task(title).done);assertEquals(4,task(title).color);
    }

    public void testNoteSwipeFollowsFingerAndCancelledDrag() throws Exception {
        dragPartially(false,a,-35,true);
        swipeFirst(true);SystemClock.sleep(540);
        assertNotNull(find(getInstrumentation().getUiAutomation().getRootInActiveWindow(),"置顶",true));
        swipeFirst(false);SystemClock.sleep(540);
        assertNull(find(getInstrumentation().getUiAutomation().getRootInActiveWindow(),"置顶",true));
        main(new Runnable(){@Override public void run(){
            View row=list.getListView().getChildAt(0);
            assertEquals(0f,RowReveal.from(row).progress(),.001f);
            assertEquals(1f,row.findViewById(R.id.note_card).getAlpha(),.001f);
        }});
    }

    @Override protected void tearDown() throws Exception {
        TodoStore taskStore = new TodoStore(getInstrumentation().getTargetContext());
        try { for (TodoStore.Item item : taskStore.items())
            if (item.text.startsWith(prefix)) taskStore.delete(item.id); }
        finally { taskStore.close(); }

        if (editor != null && !editor.isFinishing()) main(new Runnable() {
            @Override public void run() { editor.finish(); }
        });
        for (Uri uri : notes) resolver.delete(uri, null, null);
        for (Uri uri : categories) resolver.delete(uri, null, null);
        android.content.SharedPreferences.Editor sort = getInstrumentation().getTargetContext()
                .getSharedPreferences("NotesList", 0).edit();
        if (hadSort) sort.putInt("sort_order", oldSort); else sort.remove("sort_order"); sort.commit();
        android.content.SharedPreferences.Editor font = NoteFeatures.preferences(getInstrumentation().getTargetContext()).edit();
        if (hadTodoColor) font.putInt("todo_color",oldTodoColor); else font.remove("todo_color");
        if (hadFont) font.putInt("font_index", oldFont); else font.remove("font_index"); font.commit();
        super.tearDown();
    }
}
