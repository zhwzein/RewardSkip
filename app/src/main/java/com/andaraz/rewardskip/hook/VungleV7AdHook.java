package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.util.Map;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Reward hook for Vungle / Liftoff Monetize SDK v7+ (com.vungle.ads.RewardedAd).
 */
public class VungleV7AdHook extends BaseHook {
    private final Map<Object, Object> listeners = weakMap();

    public VungleV7AdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> rewardedAdClass = findClass("com.vungle.ads.RewardedAd");
        if (rewardedAdClass == null) {
            return;
        }
        Class<?> baseAdClass = findClass("com.vungle.ads.BaseAd");
        Class<?> fullscreenAdClass = findClass("com.vungle.ads.BaseFullscreenAd");

        Class<?> listenerHost = baseAdClass != null ? baseAdClass : rewardedAdClass;
        XposedBridge.hookAllMethods(listenerHost, "setAdListener", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!rewardedAdClass.isInstance(param.thisObject) || param.args == null || param.args.length != 1) {
                    return;
                }
                if (param.args[0] != null) {
                    listeners.put(param.thisObject, param.args[0]);
                } else {
                    listeners.remove(param.thisObject);
                }
            }
        });

        Class<?> playHost = fullscreenAdClass != null ? fullscreenAdClass : rewardedAdClass;
        XposedBridge.hookAllMethods(playHost, "play", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!rewardedAdClass.isInstance(param.thisObject)) {
                    return;
                }
                Object listener = listeners.get(param.thisObject);
                if (listener == null) {
                    try {
                        listener = XposedHelpers.callMethod(param.thisObject, "getAdListener");
                    } catch (Throwable ignore) {
                    }
                }
                if (listener != null) {
                    final Object finalListener = listener;
                    final Object adObj = param.thisObject;
                    param.setResult(null);
                    postStaged(80L, 140L,
                            () -> {
                                callMethod(finalListener, "onAdStart", adObj);
                                callMethod(finalListener, "onAdImpression", adObj);
                            },
                            () -> callMethod(finalListener, "onAdRewarded", adObj),
                            () -> callMethod(finalListener, "onAdEnd", adObj));
                    log("VungleV7Ad: reward granted");
                } else {
                    logWarn("VungleV7Ad.play called without listener");
                }
            }
        });
    }
}
