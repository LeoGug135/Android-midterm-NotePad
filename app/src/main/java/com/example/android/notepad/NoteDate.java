package com.example.android.notepad;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Display dates use Beijing time without changing stored timestamps. */
final class NoteDate {
    static String format(long timestamp, long now) {
        TimeZone zone = TimeZone.getTimeZone("Asia/Shanghai");
        SimpleDateFormat format = new SimpleDateFormat("yyyy年MM月dd日 HH:mm", Locale.CHINA);
        format.setTimeZone(zone);
        return format.format(new Date(timestamp));
    }
}
