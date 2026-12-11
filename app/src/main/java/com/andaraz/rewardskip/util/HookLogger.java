package com.andaraz.rewardskip.util;

import com.andaraz.rewardskip.BuildConfig;

import de.robv.android.xposed.XposedBridge;

/**
 * Structured, thread-safe logger for RewardSkip hooks.
 */
public final class HookLogger {
    private static final String PREFIX = "[RewardSkip]";

    public interface Sink {
        void log(String message);

        void log(Throwable throwable);
    }

    private static final Sink DEFAULT_SINK = new Sink() {
        @Override
        public void log(String message) {
            XposedBridge.log(message);
        }

        @Override
        public void log(Throwable throwable) {
            XposedBridge.log(throwable);
        }
    };

    private static volatile Sink sink = DEFAULT_SINK;
    private static volatile boolean debugOverride = BuildConfig.DEBUG;

    private HookLogger() {
    }

    static void setSink(Sink customSink) {
        sink = customSink != null ? customSink : DEFAULT_SINK;
    }

    static void setDebugEnabled(boolean enabled) {
        debugOverride = enabled;
    }

    public static boolean isDebugEnabled() {
        return debugOverride;
    }

    public static void d(String tag, String message) {
        if (!debugOverride) {
            return;
        }
        sink.log(format("D", tag, message));
    }

    public static void i(String tag, String message) {
        sink.log(format("I", tag, message));
    }

    public static void w(String tag, String message) {
        sink.log(format("W", tag, message));
    }

    public static void e(String tag, String message, Throwable throwable) {
        sink.log(format("E", tag, message));
        if (throwable != null) {
            sink.log(throwable);
        }
    }

    static String format(String level, String tag, String message) {
        String safeTag = (tag == null || tag.isEmpty()) ? "Core" : tag;
        return PREFIX + "[" + level + "][" + safeTag + "] " + message;
    }
}
