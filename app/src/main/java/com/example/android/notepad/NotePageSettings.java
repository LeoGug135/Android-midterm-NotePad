package com.example.android.notepad;

import android.app.Activity;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** Per-note paper controls with immediate preview; font size remains a global preference. */
final class NotePageSettings {
    interface Changed { void apply(); }
    int background, style, texture, margin;
    NotePageSettings(int background, int style, int texture, int margin) {
        this.background = Math.max(0, Math.min(NoteFeatures.COLORS.length - 1, background));
        this.style = Math.max(0, Math.min(NotePaper.NAMES.length - 1, style));
        this.texture = Math.max(0, Math.min(4, texture)); this.margin = Math.max(0, Math.min(4, margin));
    }
    void show(final Activity activity, final NoteDialogs dialogs, final Changed changed) {
        final NoteSheets sheet = new NoteSheets(activity, "页面调节");
        sheet.caption("信纸设置仅用于当前笔记，调整后自动保存");
        ScrollView scroll = new ScrollView(activity);
        final LinearLayout content = new LinearLayout(activity); content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);
        sheet.body.addView(scroll, new LinearLayout.LayoutParams(-1,
                Math.min(sheet.dp(430), (int)(activity.getResources().getDisplayMetrics().heightPixels * .58f))));
        LinearLayout heading = new LinearLayout(activity); heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = sheet.text("纸张风格", 17, NoteSheets.INK);
        heading.addView(label, new LinearLayout.LayoutParams(0, sheet.dp(42), 1));
        TextView more = sheet.text("更多  ›", 14, NoteSheets.MUTED); more.setGravity(Gravity.CENTER);
        more.setContentDescription("更多纸张风格"); heading.addView(more, new LinearLayout.LayoutParams(sheet.dp(80), sheet.dp(48)));
        content.addView(heading);
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sheet.dialog.dismiss(); styles(activity, dialogs, changed); }
        });
        final TextView current = sheet.text("当前：" + NotePaper.NAMES[style], 12, NoteSheets.MUTED);
        content.addView(current);
        final LinearLayout colors = new LinearLayout(activity); colors.setPadding(0, sheet.dp(12), 0, sheet.dp(12));
        content.addView(colors);
        for (int i = 0; i < NoteFeatures.COLORS.length; i++) {
            final int index = i;
            TextView item = sheet.text(style == 0 && background == i ? "✓" : "", 21, NoteSheets.INK);
            item.setGravity(Gravity.CENTER); item.setContentDescription("纸张颜色：" + NoteFeatures.COLOR_NAMES[i]);
            item.setSelected(style == 0 && background == i);
            android.graphics.drawable.GradientDrawable drawable = NoteFeatures.rounded(activity, NoteFeatures.COLORS[i], 12);
            drawable.setStroke(sheet.dp(1), 0xFFE1E2E4); item.setBackgroundDrawable(drawable);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, sheet.dp(68), 1); lp.setMargins(sheet.dp(3), 0, sheet.dp(3), 0);
            colors.addView(item, lp);
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    background = index; style = 0; changed.apply(); current.setText("当前：空白");
                    for (int n = 0; n < colors.getChildCount(); n++) {
                        ((TextView)colors.getChildAt(n)).setText(n == index ? "✓" : ""); colors.getChildAt(n).setSelected(n == index);
                    }
                }
            });
        }
        slider(sheet, content, "纸张质感", texture, new String[]{"无", "轻微", "适中", "明显", "浓郁"}, new Value() {
            @Override public void set(int value) { texture = value; changed.apply(); }
        });
        slider(sheet, content, "页边距", margin, new String[]{"紧凑", "较小", "标准", "宽松", "宽阔"}, new Value() {
            @Override public void set(int value) { margin = value; changed.apply(); }
        });
        TextView fontLabel = sheet.text("正文字号 · 应用于所有笔记", 15, NoteSheets.INK);
        fontLabel.setPadding(0, sheet.dp(14), 0, sheet.dp(10)); content.addView(fontLabel);
        final LinearLayout fonts = new LinearLayout(activity); content.addView(fonts);
        for (int i = 0; i < NoteFeatures.FONT_SIZES.length; i++) {
            final int index = i;
            TextView item = sheet.text(NoteFeatures.FONT_NAMES[i], 15, NoteSheets.INK); item.setGravity(Gravity.CENTER);
            item.setContentDescription("字号：" + NoteFeatures.FONT_NAMES[i]); fonts.addView(item, new LinearLayout.LayoutParams(0, sheet.dp(48), 1));
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    NoteFeatures.preferences(activity).edit().putInt("font_index", index).apply(); changed.apply(); updateFonts(activity, fonts);
                }
            });
        }
        updateFonts(activity, fonts); sheet.show(dialogs);
    }
    private void updateFonts(Activity a, LinearLayout fonts) {
        for (int i = 0; i < fonts.getChildCount(); i++) {
            boolean selected = NoteFeatures.fontIndex(a) == i;
            TextView item = (TextView)fonts.getChildAt(i); item.setSelected(selected);
            item.setTextColor(selected ? NoteSheets.ACCENT : NoteSheets.INK);
            item.setBackgroundDrawable(NoteFeatures.rounded(a, selected ? 0xFFFFF7D6 : 0xFFF6F6F8, 12));
        }
    }
    private interface Value { void set(int value); }
    private void slider(final NoteSheets s, LinearLayout parent, String label, int current, final String[] names, final Value change) {
        LinearLayout header = new LinearLayout(s.activity); header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = s.text(label, 16, NoteSheets.INK); header.addView(title, new LinearLayout.LayoutParams(0, s.dp(38), 1));
        final TextView value = s.text(names[current], 13, NoteSheets.MUTED); header.addView(value); parent.addView(header);
        SeekBar bar = new SeekBar(s.activity); bar.setMax(4); bar.setProgress(current); bar.setContentDescription(label);
        if (Build.VERSION.SDK_INT >= 21) {
            android.content.res.ColorStateList tint = android.content.res.ColorStateList.valueOf(0xFFD8B600);
            bar.setProgressTintList(tint); bar.setThumbTintList(tint);
        }
        parent.addView(bar, new LinearLayout.LayoutParams(-1, s.dp(42)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int n, boolean user) { value.setText(names[n]); if (user) change.set(n); }
            @Override public void onStartTrackingTouch(SeekBar b) { }
            @Override public void onStopTrackingTouch(SeekBar b) { }
        });
    }
    private void styles(final Activity activity, final NoteDialogs dialogs, final Changed changed) {
        final NoteSheets sheet = new NoteSheets(activity, "纸张风格");
        sheet.caption("选择内置信纸，即时预览");
        ScrollView scroll = new ScrollView(activity); LinearLayout grid = new LinearLayout(activity);
        grid.setOrientation(LinearLayout.VERTICAL); scroll.addView(grid);
        for (int i = 0; i < NotePaper.NAMES.length; i += 3) {
            LinearLayout row = new LinearLayout(activity); grid.addView(row);
            for (int j = i; j < i + 3; j++) {
                if (j >= NotePaper.NAMES.length) { row.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1)); continue; }
                final int index = j;
                LinearLayout cell = new LinearLayout(activity); cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER); cell.setPadding(sheet.dp(6), sheet.dp(6), sheet.dp(6), sheet.dp(10));
                cell.setContentDescription("信纸：" + NotePaper.NAMES[j]); cell.setSelected(style == j);
                TextView preview = sheet.text(style == j ? "✓" : "", 26, NoteSheets.ACCENT); preview.setGravity(Gravity.CENTER);
                preview.setBackgroundDrawable(new NotePaper(background, j, Math.max(1, texture), sheet.dp(1), sheet.dp(20)).asPreview());
                cell.addView(preview, new LinearLayout.LayoutParams(-1, sheet.dp(100)));
                TextView name = sheet.text(NotePaper.NAMES[j], 12, NoteSheets.INK); name.setGravity(Gravity.CENTER);
                name.setPadding(0, sheet.dp(8), 0, 0); cell.addView(name);
                row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { style = index; changed.apply(); sheet.dialog.dismiss(); }
                });
            }
        }
        sheet.body.addView(scroll, new LinearLayout.LayoutParams(-1,
                Math.min(sheet.dp(440), (int)(activity.getResources().getDisplayMetrics().heightPixels * .63f))));
        sheet.show(dialogs);
    }
}
