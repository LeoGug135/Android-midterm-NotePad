package com.example.android.notepad;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.text.InputFilter;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.AdapterView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;

/** Small, lifecycle-owned sheets; category changes use the provider's transaction. */
final class NoteDialogs {
    interface Choice { void select(int index); }
    interface CategoryChoice { void select(long id); }
    private final Activity activity;
    private Dialog activeDrawer;
    private android.animation.ObjectAnimator pageSlide;
    private View shiftedPage;
    private final ArrayList<Dialog> dialogs = new ArrayList<Dialog>();

    NoteDialogs(Activity activity) { this.activity = activity; }

    void show(AlertDialog dialog) {
        show(dialog, false);
    }

    private void show(AlertDialog dialog, boolean centered) {
        dialogs.add(dialog);
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface value) { dialogs.remove(value); }
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            if (centered) {
                window.setBackgroundDrawable(NoteFeatures.rounded(activity, 0xFFFFFFFF, 22));
                window.setGravity(Gravity.CENTER);
                int width = Math.min(NoteFeatures.dp(activity, 360),
                        activity.getResources().getDisplayMetrics().widthPixels - NoteFeatures.dp(activity, 48));
                window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
            } else {
                window.setBackgroundDrawableResource(R.drawable.sort_sheet_background);
                window.setGravity(Gravity.BOTTOM);
                window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            }
        }
    }

    void items(String title, String[] names, final Choice callback) {
        show(new AlertDialog.Builder(activity).setTitle(title)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) { callback.select(which); }
                }).setNegativeButton("取消", null).create());
    }

    void importancePicker(int current, final Choice callback) {
        final NoteSheets sheet = new NoteSheets(activity, "重要度");
        sheet.caption("为笔记标记重要程度，可在排序中优先显示");
        String[] labels = activity.getResources().getStringArray(R.array.note_importance_levels);
        String[] details = {"日常记录，轻松整理", "值得关注，稍后处理", "重点事项，优先查看"};
        int[] colors = {0xFF93979C, 0xFFD1AC27, 0xFFE58E79};
        for (int i = 0; i < labels.length; i++) {
            final int level = i;
            sheet.choice(labels[i], details[i], "importance", current == i, colors[i], new Runnable() {
                @Override public void run() { sheet.dialog.dismiss(); callback.select(level); }
            });
        }
        sheet.show(this);
    }

    void showSheet(Dialog dialog, View body) {
        android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
        scroll.setFillViewport(false); scroll.addView(body);
        int width = activity.getResources().getDisplayMetrics().widthPixels;
        body.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int height = Math.min(body.getMeasuredHeight(), activity.getResources().getDisplayMetrics().heightPixels - dp(80));
        present(dialog, scroll, -1, Math.max(dp(100), height), Gravity.BOTTOM);
    }

    void editCategory(final NoteFeatures.Category category, final CategoryChoice callback) {
        final EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setHint("请输入文件夹名称");
        input.setTextSize(16);
        input.setTextColor(0xFF25282D);
        input.setHintTextColor(0xFF999DA3);
        input.setPadding(NoteFeatures.dp(activity, 14), NoteFeatures.dp(activity, 12),
                NoteFeatures.dp(activity, 14), NoteFeatures.dp(activity, 12));
        input.setBackgroundDrawable(NoteFeatures.rounded(activity, 0xFFF5F6F8, 12));
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        input.setFilters(new InputFilter[] { new InputFilter.LengthFilter(20) });
        if (category != null) { input.setText(category.name); input.selectAll(); }
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        int inset = NoteFeatures.dp(activity, 24);
        content.setPadding(inset, 0, inset, NoteFeatures.dp(activity, 4));
        content.addView(input, new LinearLayout.LayoutParams(-1, -2));
        TextView hint = new TextView(activity);
        hint.setText("最多 20 个字符"); hint.setTextSize(12); hint.setTextColor(0xFF8A8F96);
        hint.setPadding(NoteFeatures.dp(activity, 2), NoteFeatures.dp(activity, 9), 0, 0);
        content.addView(hint);
        TextView title = new TextView(activity);
        title.setText(category == null ? "新建文件夹" : "重命名文件夹");
        title.setTextSize(20); title.setTypeface(null, 1); title.setTextColor(0xFF25282D);
        title.setPadding(inset, NoteFeatures.dp(activity, 22), inset, NoteFeatures.dp(activity, 18));
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setCustomTitle(title).setView(content)
                .setNegativeButton("取消", null).setPositiveButton("确定", null).create();
        show(dialog, true);
        input.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                String name = input.getText().toString().trim();
                if (name.length() == 0 || "未分类".equals(name) || "全部".equals(name)
                        || "最近删除".equals(name)) { input.setError("请使用其他分类名称"); return; }
                for (NoteFeatures.Category value : NoteFeatures.categories(activity)) {
                    if (name.equals(value.name) && (category == null || category.id != value.id)) {
                        input.setError("该分类已存在"); return;
                    }
                }
                try {
                    ContentValues values = new ContentValues(); values.put("name", name);
                    long id;
                    if (category == null) id = ContentUris.parseId(activity.getContentResolver()
                            .insert(NoteFeatures.CATEGORIES_URI, values));
                    else {
                        id = category.id;
                        if (activity.getContentResolver().update(ContentUris.withAppendedId(
                                NoteFeatures.CATEGORIES_URI, id), values, null, null) == 0) {
                            input.setError("分类已不存在，请重新选择"); return;
                        }
                    }
                    dialog.dismiss();
                    callback.select(id);
                } catch (RuntimeException error) { input.setError("保存失败，请检查名称后重试"); }
            }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView view, int action, android.view.KeyEvent event) {
                if (action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                    return true;
                }
                return false;
            }
        });
    }

    /** Both the editor and the list use this exact folder picker. */
    void categoryPicker(final long current, final CategoryChoice callback) {
        hideKeyboard();
        final Dialog dialog = new Dialog(activity); dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout body = panel();
        body.addView(folderHeader("移动到文件夹", new Runnable() {
            @Override public void run() {
                dialog.dismiss(); editCategory(null, callback);
            }
        }));
        android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
        LinearLayout grid = new LinearLayout(activity); grid.setOrientation(LinearLayout.VERTICAL);
        final ArrayList<NoteFeatures.Category> folders = NoteFeatures.categories(activity);
        folders.add(0, new NoteFeatures.Category(0, "未分类"));
        for (int i = 0; i < folders.size(); i += 3) {
            LinearLayout row = new LinearLayout(activity);
            for (int j = i; j < i + 3; j++) {
                if (j >= folders.size()) { row.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1)); continue; }
                final NoteFeatures.Category folder = folders.get(j);
                LinearLayout cell = folderCell(folder.name, folder.id == current, folderCount(folder.id));
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View view) { dialog.dismiss(); callback.select(folder.id); }
                });
                if (folder.id > 0) cell.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View view) {
                        folderActions(folder, new Runnable() {
                            @Override public void run() {
                                dialog.dismiss();
                                long next = current;
                                if (current > 0 && "未分类".equals(NoteFeatures.categoryName(activity, current))) { next = 0; callback.select(0); }
                                categoryPicker(next, callback);
                            }
                        }); return true;
                    }
                });
                row.addView(cell, new LinearLayout.LayoutParams(0, NoteFeatures.dp(activity, 116), 1));
            }
            grid.addView(row);
        }
        scroll.addView(grid); body.addView(scroll, new LinearLayout.LayoutParams(-1,
                Math.min(NoteFeatures.dp(activity, ((folders.size() + 2) / 3) * 116),
                        activity.getResources().getDisplayMetrics().heightPixels / 2)));
        body.addView(cancelButton(dialog));
        present(dialog, body, -1, -2, Gravity.BOTTOM);
    }

    void categoryScopes(final long current, final CategoryChoice callback, final Runnable changed) {
        hideKeyboard();
        final Dialog drawer = new Dialog(activity); drawer.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout body = new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL);
        body.setBackgroundColor(0xFFF2F2F5); body.setPadding(dp(22), dp(20), dp(22), dp(12));
        TextView heading = text("笔记", 25, 0xFF24262A); heading.setTypeface(null, 1);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(-1, dp(62));
        heading.setGravity(Gravity.CENTER_VERTICAL); body.addView(heading, headingParams);
        android.widget.ScrollView scroll = new android.widget.ScrollView(activity); scroll.setFillViewport(true);
        StateListDrawable scrollBackground = new StateListDrawable();
        scrollBackground.addState(new int[]{android.R.attr.state_focused}, new android.graphics.drawable.ColorDrawable(0x00000000));
        scrollBackground.addState(new int[]{}, new android.graphics.drawable.ColorDrawable(0x00000000));
        scroll.setBackgroundDrawable(scrollBackground);
        LinearLayout content = new LinearLayout(activity); content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content); body.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout builtins = drawerGroup();
        addDrawerRow(builtins, new NoteFeatures.Category(-1, "全部"), current, drawer, callback, changed);
        addDrawerRow(builtins, new NoteFeatures.Category(0, "未分类"), current, drawer, callback, changed);
        content.addView(builtins, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout ownHeader = folderHeader("我的文件夹", new Runnable() {
            @Override public void run() {
                editCategory(null, new CategoryChoice() {
                    @Override public void select(long id) { drawer.dismiss(); changed.run(); categoryScopes(current, callback, changed); }
                });
            }
        });
        ownHeader.setPadding(dp(2), dp(16), 0, dp(6));
        ((TextView)ownHeader.getChildAt(0)).setTextSize(17);
        ((TextView)ownHeader.getChildAt(0)).setTextColor(0xFF74777D);
        content.addView(ownHeader, new LinearLayout.LayoutParams(-1, -2));
        ArrayList<NoteFeatures.Category> folders = NoteFeatures.categories(activity);
        if (folders.isEmpty()) {
            LinearLayout empty = new LinearLayout(activity); empty.setOrientation(LinearLayout.VERTICAL); empty.setGravity(Gravity.CENTER);
            NoteIconView illustration = new NoteIconView(activity); illustration.setKind("folder"); illustration.setTint(0xFFD5D5D8);
            illustration.setBackgroundDrawable(NoteFeatures.rounded(activity, 0xFFE9E9ED, 20));
            empty.addView(illustration, new LinearLayout.LayoutParams(dp(70), dp(64)));
            TextView label = text("无文件夹", 18, 0xFFB2B3B8); label.setGravity(Gravity.CENTER); label.setPadding(0, dp(16), 0, 0); empty.addView(label);
            LinearLayout.LayoutParams emptyParams = new LinearLayout.LayoutParams(-1, dp(240)); emptyParams.topMargin = dp(12);
            content.addView(empty, emptyParams);
        } else {
            LinearLayout own = drawerGroup();
            for (NoteFeatures.Category folder : folders) addDrawerRow(own, folder, current, drawer, callback, changed);
            content.addView(own, new LinearLayout.LayoutParams(-1, -2));
        }
        // System back, the close label, or tapping the exposed page dismisses the sidebar.
        TextView close = cancelButton(drawer); close.setTextSize(14); close.setAlpha(.7f); body.addView(close);
        int width = Math.min(dp(340), (int)(activity.getResources().getDisplayMetrics().widthPixels * .77f));
        present(drawer, body, width, -1, Gravity.LEFT | Gravity.TOP);
        android.animation.ObjectAnimator slide = android.animation.ObjectAnimator.ofFloat(body, "translationX", -width, 0);
        slide.setDuration(380); slide.setInterpolator(new android.view.animation.DecelerateInterpolator()); slide.start();
    }

    private int dp(int value) { return NoteFeatures.dp(activity, value); }
    private LinearLayout drawerGroup() {
        LinearLayout group = new LinearLayout(activity); group.setOrientation(LinearLayout.VERTICAL);
        group.setBackgroundDrawable(NoteFeatures.rounded(activity, 0xFFFFFFFF, 18));
        if (Build.VERSION.SDK_INT >= 21) group.setClipToOutline(true);
        return group;
    }
    private void addDrawerRow(LinearLayout group, final NoteFeatures.Category folder, final long current,
                              final Dialog drawer, final CategoryChoice callback, final Runnable changed) {
        if (group.getChildCount() > 0) {
            View line = new View(activity); line.setBackgroundColor(0xFFEEEFF1);
            LinearLayout.LayoutParams separator = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1)));
            separator.leftMargin = dp(56); group.addView(line, separator);
        }
        LinearLayout row = new LinearLayout(activity); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(14), 0, dp(12), 0);
        row.setContentDescription(folder.name); row.setClickable(true);
        android.graphics.drawable.StateListDrawable background = new android.graphics.drawable.StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused}, NoteFeatures.rounded(activity, current==folder.id?0xFFFFF9E7:0xFFFFFFFF,0));
        background.addState(new int[]{}, NoteFeatures.rounded(activity, current==folder.id?0xFFFFF9E7:0xFFFFFFFF,0));
        row.setBackgroundDrawable(background);
        NoteIconView icon = new NoteIconView(activity);
        icon.setKind(folder.id == -1 ? "note_badge" : folder.id == 0 ? "unclassified" : "folder");
        icon.setTint(folder.id == 0 ? 0xFF288FD7 : 0xFFD6AF24);
        icon.setBackgroundDrawable(NoteFeatures.rounded(activity, folder.id == 0 ? 0xFFE8F1FC : 0xFFFFF3BB, 7));
        row.addView(icon, new LinearLayout.LayoutParams(dp(29), dp(29)));
        TextView name = text(folder.name, 18, 0xFF303237); name.setSingleLine(true); name.setEllipsize(android.text.TextUtils.TruncateAt.END); name.setPadding(dp(13), 0, dp(8), 0);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(text(String.valueOf(folderCount(folder.id)), 15, 0xFFADB0B6));
        TextView arrow = text("›", 26, 0xFFCFD1D5); arrow.setPadding(dp(11), 0, 0, 0); row.addView(arrow);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { drawer.dismiss(); callback.select(folder.id); }
        });
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View view) {
                if(folder.id > 0) folderActions(folder, new Runnable() {
                    @Override public void run() { drawer.dismiss(); changed.run(); categoryScopes(current, callback, changed); }
                });
                return true;
            }
        });
        group.addView(row, new LinearLayout.LayoutParams(-1, dp(66)));
    }

    private void folderActions(final NoteFeatures.Category folder, final Runnable changed) {
        final NoteSheets sheet = new NoteSheets(activity, folder.name);
        sheet.choice("重命名", "修改文件夹名称，保留其中的笔记", "folder", false, 0xFFD0AC27, new Runnable() {
            @Override public void run() {
                sheet.dialog.dismiss();
                editCategory(folder, new CategoryChoice() {
                    @Override public void select(long id) { changed.run(); }
                });
            }
        });
        View divider = new View(activity);
        divider.setBackgroundColor(0xFFE1E3E7);
        LinearLayout.LayoutParams spacing = new LinearLayout.LayoutParams(-1, dp(1));
        spacing.bottomMargin = dp(12);
        sheet.body.addView(divider, spacing);
        LinearLayout delete = sheet.choice("删除文件夹", "选择如何处理文件夹中的笔记", "delete", false, 0xFFC55049, new Runnable() {
            @Override public void run() {
                sheet.dialog.dismiss();
                folderDeleteOptions(folder, changed);
            }
        });
        delete.setBackgroundDrawable(NoteFeatures.rounded(activity, 0xFFFFF0EE, 16));
        ((TextView)((LinearLayout)delete.getChildAt(1)).getChildAt(0)).setTextColor(0xFFB44740);
        sheet.body.addView(cancelButton(sheet.dialog));
        sheet.show(this);
    }

    private void folderDeleteOptions(final NoteFeatures.Category folder, final Runnable changed) {
        final NoteSheets sheet = new NoteSheets(activity, "删除“" + folder.name + "”");
        sheet.choice("仅删除文件夹，保留笔记", "笔记保留，统一归入未分类", "folder", false, 0xFFD0AC27, new Runnable() {
            @Override public void run() {
                sheet.dialog.dismiss();
                confirmFolderDelete(folder, false, changed);
            }
        });
        View divider = new View(activity);
        divider.setBackgroundColor(0xFFE1E3E7);
        LinearLayout.LayoutParams spacing = new LinearLayout.LayoutParams(-1, dp(1));
        spacing.bottomMargin = dp(12);
        sheet.body.addView(divider, spacing);
        LinearLayout delete = sheet.choice("同时删除文件夹和笔记", "笔记移入最近删除，30 天内可恢复", "delete", false, 0xFFC55049, new Runnable() {
            @Override public void run() {
                sheet.dialog.dismiss();
                confirmFolderDelete(folder, true, changed);
            }
        });
        delete.setBackgroundDrawable(NoteFeatures.rounded(activity, 0xFFFFF0EE, 16));
        ((TextView)((LinearLayout)delete.getChildAt(1)).getChildAt(0)).setTextColor(0xFFB44740);
        sheet.body.addView(cancelButton(sheet.dialog));
        sheet.show(this);
    }

    private void confirmFolderDelete(final NoteFeatures.Category folder, final boolean withNotes, final Runnable changed) {
        show(new AlertDialog.Builder(activity).setTitle("确认删除文件夹？")
                .setMessage(withNotes ? "文件夹中的笔记将移入最近删除，30 天内可以恢复。"
                        : "笔记将保留并归入未分类。")
                .setNegativeButton("取消", null).setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        try {
                            activity.getContentResolver().delete(ContentUris.withAppendedId(NoteFeatures.CATEGORIES_URI, folder.id)
                                    .buildUpon().appendQueryParameter("with_notes", withNotes ? "1" : "0").build(), null, null);
                            changed.run();
                        } catch (RuntimeException error) {
                            android.widget.Toast.makeText(activity, "删除失败，请重试", 0).show();
                        }
                    }
                }).create());
    }

    private LinearLayout panel() {
        LinearLayout panel = new LinearLayout(activity); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundDrawable(NoteFeatures.rounded(activity, 0xFFFFFFFF, 22)); return panel;
    }
    private TextView text(String value, int size, int color) {
        TextView text = new TextView(activity); text.setText(value); text.setTextSize(size); text.setTextColor(color); return text;
    }
    private LinearLayout folderHeader(String title, final Runnable create) {
        LinearLayout header = new LinearLayout(activity); header.setGravity(Gravity.CENTER_VERTICAL);
        int inset = NoteFeatures.dp(activity, 24); header.setPadding(inset, NoteFeatures.dp(activity, 14), inset, NoteFeatures.dp(activity, 10));
        TextView name = text(title, 23, 0xFF24272B); name.setGravity(Gravity.CENTER_VERTICAL); name.setTypeface(null, 1);
        header.addView(name, new LinearLayout.LayoutParams(0, NoteFeatures.dp(activity, 56), 1));
        NoteIconView add = new NoteIconView(activity); add.setKind("folder_add"); add.setTint(0xFFBDA02D);
        StateListDrawable addBackground = new StateListDrawable();
        addBackground.addState(new int[]{android.R.attr.state_focused}, NoteFeatures.rounded(activity, 0x00000000, 12));
        addBackground.addState(new int[]{}, NoteFeatures.rounded(activity, 0x00000000, 12));
        add.setBackgroundDrawable(addBackground);
        add.setContentDescription("新建文件夹"); header.addView(add, new LinearLayout.LayoutParams(NoteFeatures.dp(activity, 48), NoteFeatures.dp(activity, 48)));
        add.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View view) { create.run(); } });
        return header;
    }
    private LinearLayout folderCell(String name, boolean selected, int count) {
        LinearLayout cell = new LinearLayout(activity); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER);
        cell.setContentDescription(name); cell.setClickable(true); cell.setSelected(selected);
        NoteIconView folder = new NoteIconView(activity); folder.setKind("folder"); folder.setTint(selected ? 0xFFD7AF00 : 0xFFE6C35D);
        folder.setBackgroundDrawable(NoteFeatures.rounded(activity, selected ? 0xFFFFF3BC : 0xFFF8F8F6, 16));
        cell.addView(folder, new LinearLayout.LayoutParams(NoteFeatures.dp(activity, 58), NoteFeatures.dp(activity, 48)));
        TextView title = text(name + (selected ? " ✓" : ""), 14, 0xFF383B3E); title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END); title.setGravity(Gravity.CENTER);
        title.setPadding(NoteFeatures.dp(activity, 8), 0, NoteFeatures.dp(activity, 8), 0);
        cell.addView(title, new LinearLayout.LayoutParams(-1, NoteFeatures.dp(activity, 28)));
        TextView countLabel = text(count + " 篇", 11, 0xFF92969B); countLabel.setGravity(Gravity.CENTER);
        cell.addView(countLabel, new LinearLayout.LayoutParams(-1, -2)); return cell;
    }
    private TextView cancelButton(final Dialog dialog) {
        TextView cancel = text("取消", 17, 0xFF70757B); cancel.setGravity(Gravity.CENTER);
        cancel.setMinHeight(NoteFeatures.dp(activity, 56)); cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { dialog.dismiss(); }
        }); return cancel;
    }
    private int folderCount(long id) {
        android.database.Cursor rows = activity.getContentResolver().query(NotePad.Notes.CONTENT_URI, new String[]{"_id"},
                id < 0 ? null : "category_id=?",
                id < 0 ? null : new String[]{String.valueOf(id)}, null);
        try {return rows == null ? 0 : rows.getCount();} finally {if(rows!=null)rows.close();}
    }
    private void present(final Dialog dialog, View body, int width, int height, int gravity) {
        final boolean sidebar = (gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.LEFT;
        dialogs.add(dialog); dialog.setContentView(body); dialog.setCanceledOnTouchOutside(true);
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface value) {
                dialogs.remove(dialog);
                if(activeDrawer == dialog) {activeDrawer=null; restorePage();}
            }
        });
        dialog.show(); Window window = dialog.getWindow();
        window.setBackgroundDrawableResource(android.R.color.transparent); window.setGravity(gravity); window.setLayout(width, height);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); window.setDimAmount(sidebar ? 0 : .28f);
        if(sidebar) {
            if(pageSlide!=null)pageSlide.cancel();
            activeDrawer=dialog; shiftedPage=activity.getWindow().getDecorView();
            pageSlide=android.animation.ObjectAnimator.ofFloat(shiftedPage,"translationX",shiftedPage.getTranslationX(),width);
            pageSlide.setDuration(380); pageSlide.setInterpolator(new android.view.animation.DecelerateInterpolator()); pageSlide.start();
        }
    }
    private void restorePage() {
        if(pageSlide!=null)pageSlide.cancel();
        if(shiftedPage!=null) {
            pageSlide=android.animation.ObjectAnimator.ofFloat(shiftedPage,"translationX",shiftedPage.getTranslationX(),0);
            pageSlide.setDuration(320);pageSlide.start();
        }
    }
    private void hideKeyboard() {
        ((android.view.inputmethod.InputMethodManager)activity.getSystemService(Activity.INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(activity.getWindow().getDecorView().getWindowToken(), 0);
    }

    void destroy() {
        for (Dialog dialog : new ArrayList<Dialog>(dialogs)) dialog.dismiss();
        dialogs.clear();
        if(pageSlide!=null)pageSlide.cancel();
        if(shiftedPage!=null)shiftedPage.setTranslationX(0);
    }
}
