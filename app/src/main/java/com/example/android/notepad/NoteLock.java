package com.example.android.notepad;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.database.Cursor;
import android.net.Uri;
import android.os.AsyncTask;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import android.util.Base64;

/** Per-note access passwords. Only salted password verifiers are stored, never raw passwords. */
final class NoteLock {
    private static final int ITERATIONS = 120000;
    static boolean isLocked(Context context, Uri uri) {
        return !credentials(context, uri)[0].isEmpty();
    }
    private static String[] credentials(Context context, Uri uri) {
        if (uri == null) return new String[] {"", ""};
        Cursor cursor = context.getContentResolver().query(uri, new String[] {"lock_hash", "lock_salt"}, null, null, null);
        try {
            return cursor != null && cursor.moveToFirst()
                    ? new String[] {cursor.getString(0), cursor.getString(1)} : new String[] {"", ""};
        } finally { if (cursor != null) cursor.close(); }
    }
    static String digest(String password, String salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), Base64.decode(salt, Base64.NO_WRAP), ITERATIONS, 256);
        try { return Base64.encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded(), Base64.NO_WRAP); }
        finally { spec.clearPassword(); }
    }
    static ContentValues create(String password) throws Exception {
        byte[] bytes = new byte[24]; new SecureRandom().nextBytes(bytes);
        String salt = Base64.encodeToString(bytes, Base64.NO_WRAP);
        ContentValues values = new ContentValues(); values.put("lock_salt", salt); values.put("lock_hash", digest(password, salt));
        return values;
    }
    static boolean verify(Context context, Uri uri, String password) throws Exception {
        String[] saved = credentials(context, uri);
        return !saved[0].isEmpty() && MessageDigest.isEqual(saved[0].getBytes("UTF-8"), digest(password, saved[1]).getBytes("UTF-8"));
    }
    static void clear(Context context, Uri uri) {
        ContentValues values = new ContentValues(); values.put("lock_hash", ""); values.put("lock_salt", "");
        context.getContentResolver().update(uri, values, null, null);
    }

    static void prompt(final Activity activity, NoteDialogs dialogs, final Uri uri,
                       final boolean create, String title, final Runnable success, final Runnable cancel) {
        final android.app.Dialog dialog = new android.app.Dialog(activity);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout body = new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL);
        int padding = NoteFeatures.dp(activity, 24); body.setPadding(padding, padding, padding, padding);
        body.setBackgroundDrawable(NoteFeatures.rounded(activity, 0xFFFFFFFF, 24));
        android.widget.TextView heading = label(activity, title, 22, 0xFF282B30);
        heading.setTypeface(null, 1); body.addView(heading);
        android.widget.TextView explanation = label(activity, create
                ? "请设置 4～128 个字符的密码，支持数字、字母、符号等字符，无需混合使用。"
                : "取消加锁".equals(title) ? "请输入原密码，验证通过后取消此笔记的加锁。" : "输入此笔记的密码后查看内容。", 13, 0xFF8B9098);
        explanation.setPadding(0, NoteFeatures.dp(activity, 10), 0, NoteFeatures.dp(activity, 20));
        body.addView(explanation);
        body.addView(label(activity, "密码", 13, 0xFF626973));
        final EditText password = field(activity, "请输入密码");
        if(!create)password.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        body.addView(passwordRow(activity, password), fieldParams(activity));
        final android.widget.TextView passwordTip = label(activity, create ? "至少输入 4 个字符" : "", 12, 0xFF92979F);
        passwordTip.setTag("password_feedback"); passwordTip.setMinHeight(NoteFeatures.dp(activity, 30));
        passwordTip.setPadding(NoteFeatures.dp(activity, 2), NoteFeatures.dp(activity, 6), 0, 0); body.addView(passwordTip);
        final EditText confirmation = create ? field(activity, "请再次输入密码") : null;
        final android.widget.TextView confirmationTip = create ? label(activity, "", 12, 0xFFB36553) : null;
        if (create) {
            body.addView(label(activity, "确认密码", 13, 0xFF626973));
            body.addView(passwordRow(activity, confirmation), fieldParams(activity));
            confirmationTip.setTag("password_confirmation_feedback"); confirmationTip.setMinHeight(NoteFeatures.dp(activity, 30));
            confirmationTip.setPadding(NoteFeatures.dp(activity, 2), NoteFeatures.dp(activity, 6), 0, 0); body.addView(confirmationTip);
            confirmation.setEnabled(false); confirmation.setAlpha(.5f);
        }
        LinearLayout buttons = new LinearLayout(activity); buttons.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams buttonsParams = new LinearLayout.LayoutParams(-1, NoteFeatures.dp(activity, 48));
        buttonsParams.topMargin = NoteFeatures.dp(activity, 10); body.addView(buttons, buttonsParams);
        android.widget.TextView dismiss = action(activity, "取消", false);
        final android.widget.TextView submit = action(activity, create ? "加锁" : "确认", true);
        LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(0, -1, 1); left.rightMargin = NoteFeatures.dp(activity, 12);
        buttons.addView(dismiss, left); buttons.addView(submit, new LinearLayout.LayoutParams(0, -1, 1));
        dismiss.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { dialog.cancel(); }
        });
        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override public void onCancel(DialogInterface value) { if (cancel != null) cancel.run(); }
        });
        dialogs.showPassword(dialog, body);
        final boolean[] working = {false};
        final Runnable validate = new Runnable() {
            @Override public void run() {
                String value = password.getText().toString();
                boolean valid = create ? validPassword(value) : !value.isEmpty();
                passwordTip.setTextColor(create && !value.isEmpty() && !valid ? 0xFFB36553 : 0xFF92979F);
                passwordTip.setText(create ? (value.isEmpty() ? "至少输入 4 个字符"
                        : valid ? "格式符合要求" : "密码需要 4～128 个字符，当前为 " + value.length() + " 个") : "");
                if (create) {
                    confirmation.setEnabled(valid && !working[0]); confirmation.setAlpha(valid ? 1 : .5f);
                    String repeated = confirmation.getText().toString();
                    confirmationTip.setText(repeated.isEmpty() || repeated.equals(value) ? "" : "两次密码不一致，请检查");
                    valid = valid && !repeated.isEmpty() && value.equals(repeated);
                }
                submit.setEnabled(valid && !working[0]); submit.setAlpha(valid && !working[0] ? 1 : .45f);
            }
        };
        android.text.TextWatcher watcher = new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { validate.run(); }
            @Override public void afterTextChanged(android.text.Editable editable) { }
        };
        password.addTextChangedListener(watcher); if (confirmation != null) confirmation.addTextChangedListener(watcher);
        validate.run(); password.requestFocus();
        submit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                final String input = password.getText().toString();
                if (create && (!validPassword(input) || !input.equals(confirmation.getText().toString()))) { validate.run(); return; }
                if (input.isEmpty() || working[0]) return;
                working[0] = true; validate.run(); submit.setText(create ? "正在加锁…" : "正在验证…");
                password.setEnabled(false); if (confirmation != null) confirmation.setEnabled(false);
                new AsyncTask<Void, Void, Boolean>() {
                    private boolean error;
                    private ContentValues created;
                    @Override protected Boolean doInBackground(Void... ignored) {
                        try {
                            if (!create) return verify(activity, uri, input);
                            created = NoteLock.create(input); return true;
                        } catch (Exception exception) { error = true; return false; }
                    }
                    @Override protected void onPostExecute(Boolean accepted) {
                        if (activity.isFinishing() || !dialog.isShowing()) return;
                        working[0] = false; password.setEnabled(true); if (confirmation != null) confirmation.setEnabled(true);
                        submit.setText(create ? "加锁" : "确认");
                        if (accepted && create) {
                            try { accepted = activity.getContentResolver().update(uri, created, null, null) == 1; }
                            catch (RuntimeException exception) { accepted = false; error = true; }
                        }
                        if (accepted) { dialog.dismiss(); success.run(); }
                        else {
                            validate.run(); passwordTip.setTextColor(0xFFB36553);
                            passwordTip.setText(error ? "操作失败，请稍后重试" : "密码不正确，请重新输入");
                            password.requestFocus(); password.selectAll();
                        }
                    }
                }.execute();
            }
        });
        password.setOnEditorActionListener(new android.widget.TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(android.widget.TextView view, int action, android.view.KeyEvent event) {
                if (action == android.view.inputmethod.EditorInfo.IME_ACTION_NEXT && create) {
                    if (validPassword(password.getText().toString())) confirmation.requestFocus();
                    else validate.run(); return true;
                }
                if (action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE && !create) {
                    if (submit.isEnabled()) submit.performClick(); return true;
                }
                return false;
            }
        });
        if (create) confirmation.setOnEditorActionListener(new android.widget.TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(android.widget.TextView view, int action, android.view.KeyEvent event) {
                if (action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) { if(submit.isEnabled())submit.performClick(); return true; }
                return false;
            }
        });
    }

    static boolean validPassword(String value) { return value != null && value.length() >= 4 && value.length() <= 128; }

    private static LinearLayout.LayoutParams fieldParams(Activity activity) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, NoteFeatures.dp(activity, 54));
        params.topMargin = NoteFeatures.dp(activity, 7); return params;
    }
    private static android.widget.TextView label(Activity activity, String value, int size, int color) {
        android.widget.TextView text = new android.widget.TextView(activity);
        text.setText(value); text.setTextSize(size); text.setTextColor(color); return text;
    }
    private static android.widget.TextView action(Activity activity, String title, boolean primary) {
        android.widget.TextView button = label(activity, title, 16, primary ? 0xFF5E501C : 0xFF717780);
        button.setGravity(android.view.Gravity.CENTER); button.setClickable(true); button.setContentDescription(title);
        android.graphics.drawable.StateListDrawable background = new android.graphics.drawable.StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused}, NoteFeatures.rounded(activity, primary ? 0xFFFFE98D : 0xFFF1F2F4, 14));
        background.addState(new int[]{}, NoteFeatures.rounded(activity, primary ? 0xFFFFE98D : 0xFFF1F2F4, 14));
        button.setBackgroundDrawable(background); return button;
    }
    private static LinearLayout passwordRow(final Activity activity, final EditText input) {
        final LinearLayout row = new LinearLayout(activity); row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        final int inset = NoteFeatures.dp(activity, 14); row.setPadding(inset, 0, NoteFeatures.dp(activity, 4), 0);
        row.setBackgroundDrawable(NoteFeatures.rounded(activity, 0xFFF5F6F8, 13));
        row.addView(input, new LinearLayout.LayoutParams(0, -1, 1));
        final android.widget.TextView visible = label(activity, "显示", 12, 0xFF858B94);
        visible.setContentDescription("显示" + input.getContentDescription()); visible.setGravity(android.view.Gravity.CENTER);
        row.addView(visible, new LinearLayout.LayoutParams(NoteFeatures.dp(activity, 48), -1));
        visible.setOnClickListener(new View.OnClickListener() {
            private boolean shown;
            @Override public void onClick(View view) {
                shown = !shown; input.setTransformationMethod(shown ? null : android.text.method.PasswordTransformationMethod.getInstance());
                visible.setText(shown ? "隐藏" : "显示"); input.setSelection(input.length());
            }
        });
        input.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View view, boolean focused) {
                android.graphics.drawable.GradientDrawable shape = NoteFeatures.rounded(activity, 0xFFF5F6F8, 13);
                if(focused)shape.setStroke(NoteFeatures.dp(activity, 1), 0xFFD8BB57);
                row.setBackgroundDrawable(shape);
            }
        }); return row;
    }
    private static EditText field(Activity activity, String hint) {
        EditText input = new EditText(activity); input.setSingleLine(true); input.setHint(hint); input.setContentDescription(hint);
        input.setTextSize(16); input.setTextColor(0xFF33373D); input.setHintTextColor(0xFFB0B5BE);
        input.setPadding(0, 0, 0, 0); input.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setImeOptions(hint.contains("再次") ? android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                : android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(128)});
        return input;
    }

}
