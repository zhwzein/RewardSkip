package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Reward hook for legacy Unity Ads (IUnityAdsListener).
 */
public class UnityAdHook1 extends BaseHook {
    protected static final String DEFAULT_PLACEMENT = "rewardedVideo";

    protected volatile WeakReference<Object> listenerRef;
    protected volatile String placementId = DEFAULT_PLACEMENT;
    protected Object fakeEnum;

    public UnityAdHook1(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> propsClass = findClass("com.unity3d.ads.properties.AdsProperties");
        Class<?> listenerClass = findClass("com.unity3d.ads.IUnityAdsListener");
        if (propsClass == null || listenerClass == null) {
            return;
        }
        Method target = getOpenMethod();
        if (target == null || !resolveCompletedEnum("com.unity3d.ads.UnityAds$FinishState")) {
            logWarn("UnityAds v3 classes found, but AdUnit.open or FinishState.COMPLETED unavailable");
            return;
        }
        XC_MethodHook listenerHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                for (Object obj : param.args) {
                    if (listenerClass.isInstance(obj)) {
                        listenerRef = new WeakReference<>(obj);
                        return;
                    }
                }
            }
        };
        XposedBridge.hookAllMethods(propsClass, "setListener", listenerHook);
        XposedBridge.hookAllMethods(propsClass, "addListener", listenerHook);
        hookAdUnitOpen(target, listener -> {
            String placement = placementId;
            callMethod(listener, "onUnityAdsReady", placement);
            callMethod(listener, "onUnityAdsStart", placement);
            callMethod(listener, "onUnityAdsFinish", placement, fakeEnum);
            log("UnityAd1: reward granted");
        });
    }

    protected interface RewardTrigger {
        void trigger(Object listener);
    }

    protected final void hookAdUnitOpen(Method target, RewardTrigger trigger) {
        XposedBridge.hookMethod(target, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                WeakReference<Object> ref = listenerRef;
                Object listener = ref != null ? ref.get() : null;
                if (listener == null || param.args == null) {
                    return;
                }
                for (int i = 0; i < param.args.length - 1; i++) {
                    if (!(param.args[i] instanceof Boolean) || !(param.args[i + 1] instanceof Boolean)) {
                        continue;
                    }
                    if ((Boolean) param.args[i] && !(Boolean) param.args[i + 1]) {
                        trigger.trigger(listener);
                        if (param.args[0] instanceof Integer) {
                            param.args[0] = null;
                        }
                        return;
                    }
                }
            }
        });
    }

    protected final boolean resolveCompletedEnum(String className) {
        Class<?> clazz = findClass(className);
        if (clazz == null || !clazz.isEnum()) {
            return false;
        }
        Object[] constants = clazz.getEnumConstants();
        if (constants == null) {
            return false;
        }
        for (Object obj : constants) {
            if ("COMPLETED".equals(obj.toString())) {
                fakeEnum = obj;
                return true;
            }
        }
        return false;
    }

    protected final Method getOpenMethod() {
        Class<?> clazz = findClass("com.unity3d.services.ads.api.AdUnit");
        if (clazz == null) {
            return null;
        }
        Method target = null;
        for (Method method : clazz.getDeclaredMethods()) {
            if (!"open".equals(method.getName())) {
                continue;
            }
            if (target == null || target.getParameterTypes().length < method.getParameterTypes().length) {
                target = method;
            }
        }
        return target;
    }
}
