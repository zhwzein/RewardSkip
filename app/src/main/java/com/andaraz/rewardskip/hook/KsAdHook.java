package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.util.List;
import java.util.Map;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Reward hook for Kuaishou (KS) rewarded video ads.
 */
public class KsAdHook extends BaseHook {
    private final Map<Object, Object> listeners = weakMap();

    public KsAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> sdkImpl = findClass("com.kwad.sdk.KsAdSDKImpl");
        Class<?> loadListenerClass = findClass("com.kwad.sdk.api.KsLoadManager$RewardVideoAdListener");
        Class<?> interactionClass = findClass("com.kwad.sdk.api.KsRewardVideoAd$RewardAdInteractionListener");
        if (sdkImpl == null || loadListenerClass == null || interactionClass == null) {
            return;
        }
        final XC_MethodHook showRewardHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object listener = param.thisObject != null ? listeners.get(param.thisObject) : null;
                if (listener == null) {
                    return;
                }
                callMethod(listener, "onVideoPlayStart");
                callMethod(listener, "onRewardVerify");
                callMethod(listener, "onRewardStepVerify", 0, 0);
                callMethod(listener, "onExtraRewardVerify", 0);
                callMethod(listener, "onVideoPlayEnd");
                callMethod(listener, "onPageDismiss");
                param.setResult(null);
                log("KsAd: reward granted");
            }
        };
        XposedHelpers.findAndHookMethod(sdkImpl, "getAdManager", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object result = param.getResult();
                if (result == null || isHooked(result.getClass().getName())) {
                    return;
                }
                XposedBridge.hookAllMethods(result.getClass(), "loadRewardVideoAd", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam loadParam) {
                        for (Object obj : loadParam.args) {
                            if (!loadListenerClass.isInstance(obj) || isHooked(obj.getClass().getName())) {
                                continue;
                            }
                            XposedHelpers.findAndHookMethod(
                                    obj.getClass(),
                                    "onRewardVideoAdLoad",
                                    List.class,
                                    new XC_MethodHook() {
                                        @Override
                                        protected void beforeHookedMethod(MethodHookParam adParam) {
                                            if (!(adParam.args[0] instanceof List)) {
                                                return;
                                            }
                                            List<?> list = (List<?>) adParam.args[0];
                                            if (list.isEmpty() || list.get(0) == null) {
                                                return;
                                            }
                                            Class<?> target = list.get(0).getClass();
                                            if (isHooked(target.getName())) {
                                                return;
                                            }
                                            XposedBridge.hookAllMethods(
                                                    target,
                                                    "setRewardAdInteractionListener",
                                                    new XC_MethodHook() {
                                                        @Override
                                                        protected void beforeHookedMethod(MethodHookParam setParam) {
                                                            if (setParam.thisObject == null) {
                                                                return;
                                                            }
                                                            for (Object arg : setParam.args) {
                                                                if (interactionClass.isInstance(arg)) {
                                                                    listeners.put(setParam.thisObject, arg);
                                                                    return;
                                                                }
                                                            }
                                                        }
                                                    }
                                            );
                                            XposedBridge.hookAllMethods(target, "showRewardVideoAd", showRewardHook);
                                        }
                                    }
                            );
                            return;
                        }
                    }
                });
            }
        });
    }
}
