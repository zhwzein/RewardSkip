package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Reward hook for Unity Ads (IUnityAdsShowListener).
 */
public class UnityAdHook2 extends UnityAdHook1 {
    public UnityAdHook2(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> unityAdsClass = findClass("com.unity3d.ads.UnityAds");
        Class<?> listenerClass = findClass("com.unity3d.ads.IUnityAdsShowListener");
        if (unityAdsClass == null || listenerClass == null) {
            return;
        }
        Method target = getOpenMethod();
        if (target == null || !resolveCompletedEnum("com.unity3d.ads.UnityAds$UnityAdsShowCompletionState")) {
            logWarn("UnityAds v4 classes found, but AdUnit.open or UnityAdsShowCompletionState.COMPLETED unavailable");
            return;
        }
        XposedBridge.hookAllMethods(unityAdsClass, "show", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                for (Object obj : param.args) {
                    if (obj instanceof String && !((String) obj).isEmpty()) {
                        placementId = (String) obj;
                    } else if (listenerClass.isInstance(obj)) {
                        listenerRef = new WeakReference<>(obj);
                    }
                }
            }
        });
        hookAdUnitOpen(target, listener -> {
            String placement = placementId;
            callMethod(listener, "onUnityAdsShowStart", placement);
            callMethod(listener, "onUnityAdsShowComplete", placement, fakeEnum);
            log("UnityAd2: reward granted");
        });
    }
}
