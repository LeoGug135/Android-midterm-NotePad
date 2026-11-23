package com.example.android.notepad;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Per-note paper controls with immediate preview; all appearance settings belong to the current note. */
final class NotePageSettings {
    interface Changed { void apply(); }
    int background, style, fontColor, fontIndex;
    NotePageSettings(int background, int style, int fontColor, int fontIndex) {
        this.background = Math.max(0, Math.min(NoteFeatures.COLORS.length - 1, background));
        this.style = Math.max(0, Math.min(NotePaper.NAMES.length - 1, style));
        this.fontIndex = Math.max(0, Math.min(NoteFeatures.FONT_SIZES.length - 1, fontIndex));
        this.fontColor = Math.max(0, Math.min(NoteFeatures.TEXT_COLORS.length - 1, fontColor));
    }
    void show(final Activity activity, final NoteDialogs dialogs, final Changed changed) {
        final NoteSheets sheet = new NoteSheets(activity, "页面调节");
        sheet.caption("以下设置仅用于当前笔记，调整后自动保存");
        ScrollView scroll = new ScrollView(activity);
        final LinearLayout content = new LinearLayout(activity); content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);
        sheet.body.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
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
        TextView colorLabel = sheet.text("文字颜色 · 标题与正文", 15, NoteSheets.INK);
        colorLabel.setPadding(0, sheet.dp(14), 0, sheet.dp(10)); content.addView(colorLabel);
        final LinearLayout textColors = new LinearLayout(activity); content.addView(textColors);
        for (int i = 0; i < NoteFeatures.TEXT_COLORS.length; i++) {
            final int index = i;
            LinearLayout cell = new LinearLayout(activity); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER);
            cell.setContentDescription("文字颜色：" + NoteFeatures.TEXT_COLOR_NAMES[i]); cell.setClickable(true);
            TextView sample = sheet.text("", 21, 0xFFFFFFFF); sample.setGravity(Gravity.CENTER);
            cell.addView(sample, new LinearLayout.LayoutParams(sheet.dp(42), sheet.dp(42)));
            TextView labelText = sheet.text(NoteFeatures.TEXT_COLOR_NAMES[i], 11, NoteSheets.MUTED); labelText.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(-1, sheet.dp(26)); cell.addView(labelText, labelParams);
            textColors.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { fontColor = index; changed.apply(); updateTextColors(activity, textColors); }
            });
        }
        updateTextColors(activity, textColors);
        TextView fontLabel = sheet.text("正文字号 · 当前笔记", 15, NoteSheets.INK);
        fontLabel.setPadding(0, sheet.dp(14), 0, sheet.dp(10)); content.addView(fontLabel);
        final LinearLayout fonts = new LinearLayout(activity); content.addView(fonts);
        for (int i = 0; i < NoteFeatures.FONT_SIZES.length; i++) {
            final int index = i;
            TextView item = sheet.text(NoteFeatures.FONT_NAMES[i], 15, NoteSheets.INK); item.setGravity(Gravity.CENTER);
            item.setContentDescription("字号：" + NoteFeatures.FONT_NAMES[i]); fonts.addView(item, new LinearLayout.LayoutParams(0, sheet.dp(48), 1));
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    fontIndex = index; changed.apply(); updateFonts(activity, fonts);
                }
            });
        }
        updateFonts(activity, fonts); sheet.show(dialogs);
    }
    private void updateFonts(Activity a, LinearLayout fonts) {
        for (int i = 0; i < fonts.getChildCount(); i++) {
            boolean selected = fontIndex == i;
            TextView item = (TextView)fonts.getChildAt(i); item.setSelected(selected);
            item.setTextColor(selected ? NoteSheets.ACCENT : NoteSheets.INK);
            item.setBackgroundDrawable(NoteFeatures.rounded(a, selected ? 0xFFFFF7D6 : 0xFFF6F6F8, 12));
        }
    }
    private void updateTextColors(Activity activity, LinearLayout row) {
        for (int i = 0; i < row.getChildCount(); i++) {
            LinearLayout cell = (LinearLayout)row.getChildAt(i); boolean selected = fontColor == i;
            cell.setSelected(selected);
            android.graphics.drawable.GradientDrawable ring = NoteFeatures.rounded(activity, 0xFFFFFFFF, 24);
            ring.setStroke(NoteFeatures.dp(activity, selected ? 2 : 1), selected ? 0xFFD2AD13 : 0xFFE8E9EC);
            android.graphics.drawable.GradientDrawable fill = NoteFeatures.rounded(activity, NoteFeatures.TEXT_COLORS[i], 22);
            android.graphics.drawable.LayerDrawable circle = new android.graphics.drawable.LayerDrawable(
                    new android.graphics.drawable.Drawable[]{ring, fill});
            int gap = NoteFeatures.dp(activity, selected ? 4 : 2); circle.setLayerInset(1, gap, gap, gap, gap);
            TextView swatch = (TextView)cell.getChildAt(0); swatch.setText(selected ? "✓" : "");
            swatch.setBackgroundDrawable(circle);
            TextView name = (TextView)cell.getChildAt(1); name.setText(NoteFeatures.TEXT_COLOR_NAMES[i] + (selected ? " ✓" : ""));
            name.setTextColor(selected ? NoteSheets.ACCENT : NoteSheets.MUTED);
        }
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
                preview.setBackgroundDrawable(new NotePaper(background, j, sheet.dp(1), sheet.dp(20)).asPreview());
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
