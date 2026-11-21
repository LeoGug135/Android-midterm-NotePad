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
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Real PNG, DOCX, UTF-8 TXT and Markdown writers, independent of screen height. */
final class NoteExport {
    static final String[] LABELS = {"导出为图片", "导出为 Word", "导出为纯文本", "导出为 Markdown"};
    static final String[] EXTENSIONS = {"png", "docx", "txt", "md"};
    static final String[] MIME = {"image/png", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "text/plain", "text/markdown"};
    static final class Snapshot {
        final String title, body;
        final long time;
        final int background, style, texture, margin, font;
        Snapshot(String title, String body, long time, int background, int style, int texture, int margin, int font) {
            this.title = title; this.body = body; this.time = time; this.background = background;
            this.style = style; this.texture = texture; this.margin = margin; this.font = font;
        }
        Bundle bundle() {
            Bundle b = new Bundle(); b.putString("title", title); b.putString("body", body); b.putLong("time", time);
            b.putInt("background", background); b.putInt("style", style); b.putInt("texture", texture); b.putInt("margin", margin); b.putInt("font", font); return b;
        }
        static Snapshot from(Bundle b) {
            return b == null ? null : new Snapshot(b.getString("title", ""), b.getString("body", ""), b.getLong("time"),
                    b.getInt("background"), b.getInt("style"), b.getInt("texture"), b.getInt("margin"), b.getInt("font", 17));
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
        else if (format == 1) docx(output, s);
        else if (format == 2) output.write(((s.title.length() == 0 ? "" : s.title + "\n\n") + s.body).getBytes("UTF-8"));
        else if (format == 3) output.write(markdown(s).getBytes("UTF-8"));
        else throw new IllegalArgumentException("Unknown export format");
    }
    private static String escapeMd(String s) {
        return s.replace("&", "&amp;").replace("\\", "\\\\").replace("`", "\\`").replace("*", "\\*").replace("_", "\\_")
                .replace("[", "\\[").replace("]", "\\]").replace("<", "&lt;").replace(">", "&gt;")
                .replace("#", "\\#").replace("!", "\\!").replace("|", "\\|").replace("=", "\\=");
    }
    static String markdown(Snapshot s) {
        StringBuilder text = new StringBuilder();
        if (s.title.length() > 0) text.append("# ").append(escapeMd(s.title)).append("\n\n");
        // Preserve plain-text line breaks without turning user text into unintended headings/lists.
        String[] lines = s.body.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = escapeMd(lines[i]);
            if (line.startsWith("-") || line.startsWith("+")) line = "\\" + line;
            line = line.replaceFirst("^(\\s*\\d+)\\.", "$1\\\\.");
            text.append(line); if (i + 1 < lines.length) text.append(line.length() == 0 ? "\n" : "  \n");
        }
        return text.toString();
    }
    private static String xml(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length();) {
            int ch = s.codePointAt(i); i += Character.charCount(ch);
            if (!(ch == 9 || ch == 10 || ch == 13 || (ch >= 32 && ch <= 0xD7FF)
                    || (ch >= 0xE000 && ch <= 0xFFFD) || (ch >= 0x10000 && ch <= 0x10FFFF))) continue;
            if (ch == '&') out.append("&amp;"); else if (ch == '<') out.append("&lt;");
            else if (ch == '>') out.append("&gt;"); else if (ch == '"') out.append("&quot;"); else out.appendCodePoint(ch);
        }
        return out.toString();
    }
    private static String paragraph(String line, int font, boolean title) {
        StringBuilder runs = new StringBuilder();
        String[] parts = line.split("\t", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) runs.append("<w:tab/>");
            runs.append("<w:t xml:space=\"preserve\">").append(xml(parts[i])).append("</w:t>");
        }
        return "<w:p><w:pPr><w:spacing w:after=\"" + (title ? "240" : "100") + "\"/></w:pPr><w:r><w:rPr>"
                + "<w:rFonts w:ascii=\"Calibri\" w:eastAsia=\"宋体\"/>" + (title ? "<w:b/>" : "")
                + "<w:sz w:val=\"" + (title ? 40 : font * 2) + "\"/></w:rPr>" + runs + "</w:r></w:p>";
    }
    private static void entry(ZipOutputStream zip, String path, String value) throws IOException {
        zip.putNextEntry(new ZipEntry(path)); zip.write(value.getBytes("UTF-8")); zip.closeEntry();
    }
    private static void docx(OutputStream out, Snapshot s) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(out);
        entry(zip, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>");
        entry(zip, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/></Relationships>");
        StringBuilder text = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?><w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>");
        if (s.title.length() > 0) text.append(paragraph(s.title, s.font, true));
        for (String line : s.body.split("\n", -1)) text.append(paragraph(line, s.font, false));
        int margin = 560 + s.margin * 160;
        text.append("<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"").append(margin)
                .append("\" w:right=\"").append(margin).append("\" w:bottom=\"").append(margin).append("\" w:left=\"").append(margin)
                .append("\" w:header=\"0\" w:footer=\"0\" w:gutter=\"0\"/></w:sectPr></w:body></w:document>");
        entry(zip, "word/document.xml", text.toString()); zip.finish(); zip.close();
    }
    private static TextPaint paint(float size, int color, boolean bold) {
        TextPaint p = new TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG); p.setTextSize(size); p.setColor(color);
        if (bold) p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD)); return p;
    }
    private static StaticLayout layout(String value, TextPaint p, int width, float extra) {
        return new StaticLayout(value, p, width, Layout.Alignment.ALIGN_NORMAL, 1, extra, false);
    }
    private static void png(OutputStream out, Snapshot s) throws IOException {
        float unit = 3; int width = 1080, inset = Math.round(NotePaper.inset(s.margin) * unit);
        StaticLayout title = layout(s.title, paint(26 * unit, 0xFF25282D, true), width - inset * 2, 3 * unit);
        StaticLayout text = layout(s.body, paint(s.font * unit, 0xFF33373D, false), width - inset * 2, 7 * unit);
        int y = inset + (s.title.length() == 0 ? 0 : title.getHeight() + (int)(14 * unit));
        int metadataY = y; y += 30 * unit;
        long requested = (long)y + text.getHeight() + inset;
        // Fail explicitly rather than silently clipping long notes or exhausting the app heap.
        if (requested > 30000 || requested * width > 18000000L)
            throw new IOException("内容过长，图片无法完整生成，请改用 Word 或纯文本导出");
        Bitmap image;
        try { image = Bitmap.createBitmap(width, (int)Math.max(480, requested), Bitmap.Config.ARGB_8888); }
        catch (OutOfMemoryError e) { throw new IOException("图片所需内存不足，请改用 Word 或纯文本导出"); }
        try {
            Canvas canvas = new Canvas(image);
            NotePaper paper = new NotePaper(s.background, s.style, s.texture, unit, (s.font + 7) * unit);
            paper.setBounds(0, 0, width, image.getHeight()); paper.draw(canvas);
            if (s.title.length() > 0) { canvas.save(); canvas.translate(inset, inset); title.draw(canvas); canvas.restore(); }
            canvas.drawText(date(s.time), inset, metadataY + 13 * unit, paint(11 * unit, 0xFF92969D, false));
            canvas.save(); canvas.translate(inset, y); text.draw(canvas); canvas.restore();
            if (!image.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("图片编码失败");
        } finally { image.recycle(); }
    }
}
