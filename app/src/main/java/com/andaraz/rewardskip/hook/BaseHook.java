package com.andaraz.rewardskip.hook;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.andaraz.rewardskip.util.HookLogger;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Base class for ad SDK reward hooks.
 */
public abstract class BaseHook {
    protected final Context context;
    private final Set<String> hookedClasses = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private volatile Handler handler;

    protected BaseHook(Context ctx) {
        this.context = ctx;
    }

    /**
     * Runs {@link #runHook()} after subclass construction completes.
     */
    public final void init() {
        try {
            if (isTarget()) {
                runHook();
            }
        } catch (Throwable e) {
            logError("Hook initialization failed", e);
        }
    }

    protected abstract void runHook() throws Throwable;

    protected String targetPackageName() {
        return null;
    }

    protected boolean isTarget() {
        String pkg = targetPackageName();
        return pkg == null || (context != null && pkg.equals(context.getPackageName()));
    }

    protected boolean isDebug() {
        return HookLogger.isDebugEnabled();
    }

    protected final String tag() {
        return getClass().getSimpleName();
    }

    /**
     * Atomically marks {@code clsName} as hooked; returns {@code true} if already hooked or null.
     */
    protected final boolean isHooked(String clsName) {
        return clsName == null || !hookedClasses.add(clsName);
    }

    protected final boolean callMethod(Object target, String methodName, Object... params) {
        if (target == null) {
            return false;
        }
        try {
            XposedHelpers.callMethod(target, methodName, params);
            return true;
        } catch (Throwable e) {
            logDebug("callMethod failed: ", methodName, " -> ", e.getClass().getSimpleName(), ": ", e.getMessage());
            return false;
        }
    }

    protected final void log(Object... params) {
        HookLogger.i(tag(), join("", params));
    }

    protected final void logDebug(Object... params) {
        if (!isDebug()) {
            return;
        }
        HookLogger.d(tag(), join("", params));
    }

    protected final void logWarn(Object... params) {
        HookLogger.w(tag(), join("", params));
    }

    protected final void logError(String message, Throwable throwable) {
        HookLogger.e(tag(), message, throwable);
    }

    protected final void splitLog(String splitStr, Object... params) {
        if (!isDebug()) {
            return;
        }
        HookLogger.d(tag(), join(splitStr, params));
    }

    private static String join(String separator, Object... params) {
        if (params == null || params.length == 0) {
            return "";
        }
        String sep = separator == null ? "" : separator;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < params.length; i++) {
            if (i > 0) {
                sb.append(sep);
            }
            sb.append(params[i]);
        }
        return sb.toString();
    }

    protected final Handler getHandler() {
        Handler local = handler;
        if (local == null) {
            synchronized (this) {
                local = handler;
                if (local == null) {
                    local = new Handler(Looper.getMainLooper());
                    handler = local;
                }
            }
        }
        return local;
    }

    /**
     * Dispatches ad lifecycle callbacks asynchronously in stages on the main looper
     * so {@code show()} returns cleanly before listener callbacks execute.
     */
    protected final void postStaged(long initialDelayMs, long stepDelayMs, Runnable... steps) {
        if (steps == null || steps.length == 0) {
            return;
        }
        Handler mainHandler = getHandler();
        long delay = Math.max(0L, initialDelayMs);
        long stepGap = Math.max(0L, stepDelayMs);
        for (Runnable step : steps) {
            if (step == null) {
                continue;
            }
            mainHandler.postDelayed(() -> {
                try {
                    step.run();
                } catch (Throwable e) {
                    logError("Async ad callback failed", e);
                }
            }, delay);
            delay += stepGap;
        }
    }

    protected Class<?> findClass(String name) {
        if (context == null || name == null) {
            return null;
        }
        ClassLoader classLoader = context.getClassLoader();
        if (classLoader == null) {
            return null;
        }
        return XposedHelpers.findClassIfExists(name, classLoader);
    }

    /**
     * Hooks only non-abstract declared methods matching {@code methodName} on {@code clazz},
     * avoiding IllegalArgumentException on modern LSPosed/Vector bridges.
     */
    protected final int hookConcreteMethods(Class<?> clazz, String methodName, XC_MethodHook callback) {
        if (clazz == null || methodName == null || callback == null) {
            return 0;
        }
        int hooked = 0;
        for (Method method : clazz.getDeclaredMethods()) {
            if (methodName.equals(method.getName()) && !Modifier.isAbstract(method.getModifiers())) {
                XposedBridge.hookMethod(method, callback);
                hooked++;
            }
        }
        return hooked;
    }

    protected static <V> Map<Object, V> weakMap() {
        return Collections.synchronizedMap(new WeakHashMap<>());
    }
}
