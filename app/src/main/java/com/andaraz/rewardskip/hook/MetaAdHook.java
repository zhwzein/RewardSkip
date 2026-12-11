package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.util.Map;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Reward hook for Meta Audience Network (com.facebook.ads.RewardedVideoAd).
 */
public class MetaAdHook extends BaseHook {
    private final Map<Object, Object> builderToAd = weakMap();
    private final Map<Object, Object> listeners = weakMap();

    public MetaAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> rewardedAdClass = findClass("com.facebook.ads.RewardedVideoAd");
        Class<?> listenerClass = findClass("com.facebook.ads.RewardedVideoAdListener");
        if (rewardedAdClass == null || listenerClass == null) {
            return;
        }
        XposedBridge.hookAllMethods(rewardedAdClass, "buildLoadAdConfig", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object builder = param.getResult();
                if (builder == null || param.thisObject == null) {
                    return;
                }
                builderToAd.put(builder, param.thisObject);
                Class<?> builderClass = builder.getClass();
                if (isHooked(builderClass.getName())) {
                    return;
                }
                XposedBridge.hookAllMethods(builderClass, "withAdListener", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam bParam) {
                        if (bParam.thisObject == null || bParam.args == null || bParam.args.length != 1) {
                            return;
                        }
                        Object ad = builderToAd.get(bParam.thisObject);
                        if (ad != null && listenerClass.isInstance(bParam.args[0])) {
                            listeners.put(ad, bParam.args[0]);
                        }
                    }
                });
            }
        });
        XposedBridge.hookAllMethods(rewardedAdClass, "show", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object listener = param.thisObject != null ? listeners.remove(param.thisObject) : null;
                if (listener != null) {
                    final Object adObj = param.thisObject;
                    param.setResult(true);
                    postStaged(80L, 140L,
                            () -> callMethod(listener, "onLoggingImpression", adObj),
                            () -> callMethod(listener, "onRewardedVideoCompleted"),
                            () -> callMethod(listener, "onRewardedVideoClosed"));
                    log("MetaAd: reward granted");
                } else {
                    logWarn("MetaAd.show called without cached listener");
                }
            }
        });
    }
}
