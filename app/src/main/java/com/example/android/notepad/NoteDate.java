package com.example.android.notepad;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Display dates use Beijing time without changing stored timestamps. */
final class NoteDate {
    static String format(long timestamp, long now) {
        TimeZone zone = TimeZone.getTimeZone("Asia/Shanghai");
        Calendar date = Calendar.getInstance(zone, Locale.CHINA);
        Calendar today = Calendar.getInstance(zone, Locale.CHINA);
        date.setTimeInMillis(timestamp); today.setTimeInMillis(now);
        SimpleDateFormat format = new SimpleDateFormat(
                date.get(Calendar.YEAR) == today.get(Calendar.YEAR) ? "M月d日" : "yyyy/MM/dd",
                Locale.CHINA);
        format.setTimeZone(zone);
        return format.format(new Date(timestamp));
    }
}
