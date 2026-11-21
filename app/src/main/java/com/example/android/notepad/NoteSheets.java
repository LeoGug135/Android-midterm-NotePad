package com.example.android.notepad;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared spacing, colors and touch targets for editor and list sheets. */
final class NoteSheets {
    static final int INK = 0xFF292C30, MUTED = 0xFF96999F, ACCENT = 0xFFB99A00;
    final Activity activity;
    final Dialog dialog;
    final LinearLayout body;
    NoteSheets(Activity activity, String title) {
        this.activity = activity;
        dialog = new Dialog(activity); dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        body = new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(10), dp(20), dp(12));
        body.setBackgroundDrawable(NoteFeatures.rounded(activity, 0xFFFFFFFF, 26));
        LinearLayout header = new LinearLayout(activity); header.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = text(title, 21, INK); name.setTypeface(null, Typeface.BOLD);
        header.addView(name, new LinearLayout.LayoutParams(0, dp(58), 1));
        TextView close = text("×", 30, INK); close.setGravity(Gravity.CENTER);
        close.setBackgroundDrawable(touchBackground(0x00000000, 0xFFF3F3F5, 24));
        close.setContentDescription("关闭" + title); close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        header.addView(close, new LinearLayout.LayoutParams(dp(48), dp(48)));
        body.addView(header);
    }
    int dp(float n) { return NoteFeatures.dp(activity, n); }
    private android.graphics.drawable.StateListDrawable touchBackground(int normal, int pressed, int radius) {
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, NoteFeatures.rounded(activity, pressed, radius));
        states.addState(new int[]{android.R.attr.state_focused}, NoteFeatures.rounded(activity, normal, radius));
        states.addState(new int[]{}, NoteFeatures.rounded(activity, normal, radius)); return states;
    }
    TextView text(String s, int size, int color) {
        TextView v = new TextView(activity); v.setText(s); v.setTextSize(size); v.setTextColor(color); return v;
    }
    void caption(String s) {
        TextView v = text(s, 12, MUTED); v.setPadding(0, dp(2), 0, dp(12)); body.addView(v);
    }
    LinearLayout choice(String label, String detail, String icon, boolean selected, int tint, final Runnable action) {
        LinearLayout row = new LinearLayout(activity); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(12), dp(12));
        row.setBackgroundDrawable(touchBackground(selected ? 0xFFFFF8DA : 0xFFF6F6F8, 0xFFFFF2BC, 16));
        row.setContentDescription(label); row.setSelected(selected); row.setClickable(true);
        NoteIconView image = new NoteIconView(activity); image.setKind(icon); image.setTint(tint);
        row.addView(image, new LinearLayout.LayoutParams(dp(30), dp(34)));
        LinearLayout labels = new LinearLayout(activity); labels.setOrientation(LinearLayout.VERTICAL);
        TextView name = text(label, 17, INK); labels.addView(name);
        if (detail != null) {
            TextView desc = text(detail, 12, MUTED); desc.setPadding(0, dp(4), 0, 0); labels.addView(desc);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.leftMargin = dp(14); row.addView(labels, lp);
        TextView check = text(selected ? "✓" : "", 21, ACCENT); check.setGravity(Gravity.CENTER);
        row.addView(check, new LinearLayout.LayoutParams(dp(28), dp(36)));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.bottomMargin = dp(10); body.addView(row, rp);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        }); return row;
    }
    void show(NoteDialogs owner) { owner.showSheet(dialog, body); }
}
