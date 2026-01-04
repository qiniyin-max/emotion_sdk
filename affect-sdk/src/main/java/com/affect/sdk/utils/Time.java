package com.affect.sdk.utils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class Time {
    
    public static long currentTimeMillis() {
        return System.currentTimeMillis();
    }
    
    public static long currentTimeSeconds() {
        return System.currentTimeMillis() / 1000;
    }
    
    public static String formatTimestamp(long timestamp) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault());
        sdf.setTimeZone(TimeZone.getDefault());
        return sdf.format(new Date(timestamp));
    }
    
    public static String formatTimestamp(long timestamp, String pattern) {
        SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.getDefault());
        sdf.setTimeZone(TimeZone.getDefault());
        return sdf.format(new Date(timestamp));
    }
    
    public static long parseTimestamp(String timestampStr, String pattern) throws Exception {
        SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.getDefault());
        sdf.setTimeZone(TimeZone.getDefault());
        Date date = sdf.parse(timestampStr);
        return date != null ? date.getTime() : 0;
    }
    
    public static boolean isExpired(long timestamp, long timeoutMs) {
        return (currentTimeMillis() - timestamp) > timeoutMs;
    }
    
    public static long getElapsedTime(long startTime) {
        return currentTimeMillis() - startTime;
    }
}