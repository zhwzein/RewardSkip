package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.util.HashMap;
import java.util.Map;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Reward and interstitial skip hook for InMobi ({@code com.inmobi.ads.InMobiInterstitial}).
 */
public class InMobiAdHook extends BaseHook {
    private final Map<Object, Object> listeners = weakMap();

    public InMobiAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> interstitialClass = findClass("com.inmobi.ads.InMobiInterstitial");
        Class<?> listenerClass = findClass("com.inmobi.ads.listeners.InterstitialAdEventListener");
        if (interstitialClass == null || listenerClass == null) {
            return;
        }
        XposedBridge.hookAllConstructors(interstitialClass, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.thisObject == null || param.args == null) {
                    return;
                }
                for (Object arg : param.args) {
                    if (listenerClass.isInstance(arg)) {
                        listeners.put(param.thisObject, arg);
                        return;
                    }
                }
            }
        });
        XposedBridge.hookAllMethods(interstitialClass, "setListener", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.thisObject != null && param.args != null && param.args.length == 1
                        && listenerClass.isInstance(param.args[0])) {
                    listeners.put(param.thisObject, param.args[0]);
                }
            }
        });
        XposedBridge.hookAllMethods(interstitialClass, "show", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object listener = param.thisObject != null ? listeners.get(param.thisObject) : null;
                if (listener != null) {
                    final Object adObj = param.thisObject;
                    param.setResult(null);
                    postStaged(80L, 140L,
                            () -> callMethod(listener, "onAdImpression", adObj),
                            () -> callMethod(listener, "onRewardsUnlocked", adObj, new HashMap<Object, Object>()),
                            () -> callMethod(listener, "onAdDismissed", adObj));
                    log("InMobiAd: reward/interstitial skipped");
                } else {
                    logWarn("InMobiAd.show called without cached listener");
                }
            }
        });
    }
}
