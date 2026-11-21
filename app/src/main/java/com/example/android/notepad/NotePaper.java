package com.example.android.notepad;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Lightweight, built-in stationery; no network images or new Android dependencies. */
final class NotePaper extends Drawable {
    static final String[] NAMES = {"空白", "横线", "方格", "点阵", "复古信笺", "绿叶", "小花", "暮色渐变", "晴空渐变", "暖调手账"};
    final int background, style, texture;
    private final float unit, lineHeight;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean preview;
    NotePaper asPreview() { preview = true; return this; }
    NotePaper(int background, int style, int texture, float unit, float lineHeight) {
        this.background = background; this.style = Math.max(0, Math.min(NAMES.length - 1, style));
        this.texture = Math.max(0, Math.min(4, texture)); this.unit = unit; this.lineHeight = lineHeight;
    }
    /** Solid tone at the top edge, shared with the toolbar and status bar. */
    static int surfaceColor(int background, int style) {
        if (style >= 7) return style == 7 ? 0xFFFFFBF5 : style == 8 ? 0xFFFCFFFF : 0xFFFFF9EC;
        int base = NoteFeatures.color(background);
        if (style != 4) return base;
        int r = (((base >> 16) & 255) * 160 + 250 * 95 + 127) / 255;
        int g = (((base >> 8) & 255) * 160 + 244 * 95 + 127) / 255;
        int b = ((base & 255) * 160 + 231 * 95 + 127) / 255;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
    static int inset(int margin) { return 16 + Math.max(0, Math.min(4, margin)) * 8; }
    @Override public void draw(Canvas c) {
        c.save(); c.translate(getBounds().left, getBounds().top);
        float w = getBounds().width(), h = getBounds().height();
        c.clipRect(0, 0, w, h);
        if (preview) {
            Path clip = new Path(); clip.addRoundRect(new android.graphics.RectF(0, 0, w, h), 12 * unit, 12 * unit, Path.Direction.CW); c.clipPath(clip);
        }
        c.drawColor(NoteFeatures.color(background));
        paint.setShader(null); paint.setStyle(Paint.Style.FILL);
        if (style >= 7) {
            int top = style == 7 ? 0xFFFFFBF5 : style == 8 ? 0xFFFCFFFF : 0xFFFFF9EC;
            int bottom = style == 7 ? 0xFFF1E4F8 : style == 8 ? 0xFFDDF1FC : 0xFFF4E5CC;
            paint.setShader(new LinearGradient(0, 0, 0, Math.max(h, 1), top, bottom, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, paint); paint.setShader(null);
        }
        // Fine, deterministic fibers get stronger as the texture slider increases.
        if (texture > 0) {
            paint.setColor((texture * 5 << 24) | 0x007E7059); paint.setStrokeWidth(Math.max(.6f, unit * .35f));
            long seed = 127;
            for (int i = 0; i < Math.min(12000, w * h / (unit * unit * 26)); i++) {
                seed = (seed * 1103515245L + 12345) & 0x7FFFFFFF;
                float x = (seed % 10000) / 10000f * w;
                seed = (seed * 1103515245L + 12345) & 0x7FFFFFFF;
                float y = (seed % 10000) / 10000f * h;
                c.drawLine(x, y, x + unit * (1 + texture), y + unit * .3f, paint);
            }
        }
        paint.setStrokeWidth(Math.max(.8f, unit * .45f)); paint.setColor(0x23798492);
        float step = Math.max(12 * unit, lineHeight);
        if (style == 1 || style == 2) {
            for (float y = 24 * unit; y < h; y += step) c.drawLine(12 * unit, y, w - 12 * unit, y, paint);
            if (style == 2) for (float x = 12 * unit; x < w; x += step) c.drawLine(x, 0, x, h, paint);
        } else if (style == 3) {
            for (float y = 16 * unit; y < h; y += 18 * unit)
                for (float x = 16 * unit; x < w; x += 18 * unit) c.drawCircle(x, y, .7f * unit, paint);
        } else if (style == 4) {
            paint.setColor(0xFFFAF4E7); paint.setAlpha(95); c.drawRect(0, 0, w, h, paint);
            paint.setAlpha(255); paint.setStyle(Paint.Style.STROKE); paint.setColor(0x809D5546);
            float e = 10 * unit; c.drawRect(e, e, w - e, h - e, paint);
            c.drawRect(e + 3 * unit, e + 3 * unit, w - e - 3 * unit, h - e - 3 * unit, paint);
        } else if (style == 5 || style == 6) {
            c.save();
            c.translate(style == 5 ? w : 0, style == 5 ? 0 : h);
            c.scale(style == 5 ? -unit : unit, style == 5 ? unit : -unit);
            paint.setStyle(Paint.Style.STROKE); paint.setColor(0x486C9A7E); paint.setStrokeWidth(1.5f);
            Path stem = new Path(); stem.moveTo(0, 8); stem.cubicTo(28, 20, 38, 62, 95, 102); c.drawPath(stem, paint);
            for (int i = 0; i < 5; i++) {
                float x = 12 + i * 15, y = 24 + i * 15;
                paint.setStyle(Paint.Style.FILL); paint.setColor(style == 5 ? 0x386A9877 : 0x305E9C76);
                c.save(); c.rotate(i % 2 == 0 ? -30 : 30, x, y);
                c.drawOval(new android.graphics.RectF(x - 4, y - 17, x + 7, y + 2), paint); c.restore();
                if (style == 6 && i % 2 == 0) {
                    paint.setColor(0x52E8B1B8);
                    for (int k = 0; k < 5; k++) {
                        double angle = k * Math.PI * 2 / 5;
                        c.drawCircle(x + 8 + (float)Math.cos(angle) * 6, y + (float)Math.sin(angle) * 6, 5, paint);
                    }
                    paint.setColor(0x72DBB35B); c.drawCircle(x + 8, y, 3, paint);
                }
            }
            c.restore();
        }
        paint.setAlpha(255); paint.setShader(null);
        if (preview) {
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(unit); paint.setColor(0xFFDADDE1);
            c.drawRoundRect(new android.graphics.RectF(unit / 2, unit / 2, w - unit / 2, h - unit / 2), 12 * unit, 12 * unit, paint);
        }
        c.restore();
    }
    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter filter) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
