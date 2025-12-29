package com.realtek.crossshare;

import android.util.Log;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LogUtils {
    private static volatile Logger logger;

    private static Logger L() {
        if (logger == null) {
            synchronized (LogUtils.class) {
                if (logger == null) logger = LoggerFactory.getLogger("CrossShare");
            }
        }
        return logger;
    }

    public static void i(String tag, String msg) {
        Log.i(tag, msg);
        L().info("[{}] {}", tag, msg);
    }
    public static void d(String tag, String msg) {
        Log.d(tag, msg);
        L().debug("[{}] {}", tag, msg);
    }
    public static void e(String tag, String msg) {
        Log.e(tag, msg);
        L().error("[{}] {}", tag, msg);
    }
    public static void e(String tag, String msg, Throwable tr) {
        Log.e(tag, msg, tr);
        L().error("[{}] {} | {}", tag, msg, Log.getStackTraceString(tr));
    }
}