package com.example.android.notepad;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** PNG and UTF-8 plain-text writers, independent of screen height. */
final class NoteExport {
    static final String[] LABELS = {"导出为图片", "导出为纯文本"};
    static final String[] EXTENSIONS = {"png", "txt"};
    static final String[] MIME = {"image/png", "text/plain"};
    static final class Snapshot {
        final String title, body;
        final long time;
        final int background, style, fontColor, font;
        Snapshot(String title, String body, long time, int background, int style, int fontColor, int font) {
            this.title = title; this.body = body; this.time = time; this.background = background;
            this.style = style; this.fontColor = fontColor; this.font = font;
        }
        Bundle bundle() {
            Bundle b = new Bundle(); b.putString("title", title); b.putString("body", body); b.putLong("time", time);
            b.putInt("background", background); b.putInt("style", style); b.putInt("font_color", fontColor); b.putInt("font", font); return b;
        }
        static Snapshot from(Bundle b) {
            return b == null ? null : new Snapshot(b.getString("title", ""), b.getString("body", ""), b.getLong("time"),
                    b.getInt("background"), b.getInt("style"), b.getInt("font_color"), b.getInt("font", 17));
        }
    }
    static String filename(Snapshot s, int format) {
        String name = s.title.trim();
        if (name.length() == 0) name = "未命名笔记";
        name = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
        if (name.length() > 60) { name = name.substring(0, 60); if (Character.isHighSurrogate(name.charAt(59))) name = name.substring(0, 59); }
        return name + "." + EXTENSIONS[format];
    }
    static String date(long time) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA);
        f.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai")); return f.format(new Date(time));
    }
    static void write(OutputStream output, int format, Snapshot s) throws IOException {
        if (format == 0) png(output, s);
        else if (format == 1) output.write(((s.title.length() == 0 ? "" : s.title + "\n\n") + s.body).getBytes("UTF-8"));
        else throw new IllegalArgumentException("Unknown export format");
    }
    private static TextPaint paint(float size, int color, boolean bold) {
        TextPaint p = new TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG); p.setTextSize(size); p.setColor(color);
        if (bold) p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD)); return p;
    }
    private static StaticLayout layout(String value, TextPaint p, int width, float extra) {
        return new StaticLayout(value, p, width, Layout.Alignment.ALIGN_NORMAL, 1, extra, false);
    }
    private static void png(OutputStream out, Snapshot s) throws IOException {
        float unit = 3; int width = 1080, inset = Math.round(NoteFeatures.PAGE_INSET_DP * unit);
        StaticLayout title = layout(s.title, paint(26 * unit, NoteFeatures.textColor(s.fontColor), true), width - inset * 2, 3 * unit);
        StaticLayout text = layout(s.body, paint(s.font * unit, NoteFeatures.textColor(s.fontColor), false), width - inset * 2, 7 * unit);
        int y = inset + (s.title.length() == 0 ? 0 : title.getHeight() + (int)(14 * unit));
        int metadataY = y; y += 30 * unit;
        long requested = (long)y + text.getHeight() + inset;
        // Fail explicitly rather than silently clipping long notes or exhausting the app heap.
        if (requested > 30000 || requested * width > 18000000L)
            throw new IOException("内容过长，图片无法完整生成，请改用纯文本导出");
        Bitmap image;
        try { image = Bitmap.createBitmap(width, (int)Math.max(480, requested), Bitmap.Config.ARGB_8888); }
        catch (OutOfMemoryError e) { throw new IOException("图片所需内存不足，请改用纯文本导出"); }
        try {
            Canvas canvas = new Canvas(image);
            NotePaper paper = new NotePaper(s.background, s.style, unit, (s.font + 7) * unit);
            paper.setBounds(0, 0, width, image.getHeight()); paper.draw(canvas);
            if (s.title.length() > 0) { canvas.save(); canvas.translate(inset, inset); title.draw(canvas); canvas.restore(); }
            canvas.drawText(date(s.time), inset, metadataY + 13 * unit, paint(11 * unit, 0xFF92969D, false));
            canvas.save(); canvas.translate(inset, y); text.draw(canvas); canvas.restore();
            if (!image.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("图片编码失败");
        } finally { image.recycle(); }
    }
}
