package com.andaraz.rewardskip.hook;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Reward hook for ByteDance Pangle / CSJ (TT) rewarded video ads.
 */
public class TTAdHook extends BaseHook {
    private static final String BASE_ACT = "TTBaseVideoActivity";
    private static final String REWARD_ACT_1 = "TTRewardVideoActivity";
    private static final String REWARD_ACT_2 = "TTRewardVideoLandscapeActivity";

    private final Set<Activity> handledActivities =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private volatile Method uploadMethod;
    private volatile Method listenerMethod;

    public TTAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        if (findClass("com.bytedance.sdk.openadsdk.TTRewardVideoAd") == null) {
            return;
        }
        XposedHelpers.findAndHookMethod(ClassLoader.class, "loadClass", String.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object arg = param.args[0];
                if (!(arg instanceof String) || !((String) arg).endsWith(BASE_ACT)) {
                    return;
                }
                Object result = param.getResult();
                if (!(result instanceof Class<?>)) {
                    return;
                }
                Class<?> clazz = (Class<?>) result;
                if (isHooked(clazz.getName())) {
                    return;
                }
                XposedBridge.hookAllMethods(clazz, "onStart", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam startParam) {
                        if (!(startParam.thisObject instanceof Activity)) {
                            return;
                        }
                        Activity act = (Activity) startParam.thisObject;
                        String actName = act.getClass().getName();
                        if (!actName.endsWith(REWARD_ACT_1) && !actName.endsWith(REWARD_ACT_2)) {
                            return;
                        }
                        if (!handledActivities.add(act)) {
                            return;
                        }
                        callReward(act);
                    }
                });
            }
        });
    }

    private boolean callReward(Activity act) {
        try {
            Method listener = listenerMethod;
            Method upload = uploadMethod;
            if (listener == null || upload == null) {
                Class<?> current = act.getClass();
                while (current != null) {
                    if (current.getName().endsWith(REWARD_ACT_1)) {
                        for (Method method : current.getDeclaredMethods()) {
                            if (!Modifier.isPrivate(method.getModifiers())) {
                                continue;
                            }
                            Class<?>[] params = method.getParameterTypes();
                            if (params.length == 2
                                    && String.class.isAssignableFrom(params[0])
                                    && Bundle.class.isAssignableFrom(params[1])) {
                                method.setAccessible(true);
                                listener = method;
                                listenerMethod = method;
                            } else if (params.length == 1 && int.class.isAssignableFrom(params[0])) {
                                method.setAccessible(true);
                                upload = method;
                                uploadMethod = method;
                            }
                        }
                        break;
                    }
                    current = current.getSuperclass();
                }
            }
            if (listener == null) {
                logWarn("TTRewardVideoActivity callback method not resolved");
                return false;
            }
            listener.invoke(act, "onAdShow", null);
            if (upload != null) {
                upload.invoke(act, 0);
            }
            listener.invoke(act, "onRewardVerify", createRewardBundle(0));
            listener.invoke(act, "onRewardArrived", createRewardBundle(1));
            listener.invoke(act, "onVideoComplete", null);
            listener.invoke(act, "onAdClose", null);
            act.finish();
            log("TTAd: reward granted");
            return true;
        } catch (Throwable e) {
            logError("Failed to dispatch TTAd reward", e);
        }
        return false;
    }

    static Bundle createRewardBundle(int rewardType) {
        Bundle bundle = new Bundle();
        bundle.putBoolean("callback_extra_key_reward_valid", true);
        bundle.putBoolean("callback_extra_key_video_complete_reward", true);
        bundle.putInt("callback_extra_key_reward_type", rewardType);
        return bundle;
    }
}
