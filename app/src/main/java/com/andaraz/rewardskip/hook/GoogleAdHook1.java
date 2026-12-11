package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.util.Map;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Reward and interstitial skip hook for Google AdMob
 * ({@code RewardedAd}, {@code RewardedInterstitialAd}, and {@code InterstitialAd}).
 */
public class GoogleAdHook1 extends BaseHook {
    private final Map<Object, Object> callbacks = weakMap();

    public GoogleAdHook1(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> rewardItemClass = findClass("com.google.android.gms.ads.rewarded.RewardItem");
        Class<?> earnedListenerClass = findClass("com.google.android.gms.ads.OnUserEarnedRewardListener");
        Object defReward = null;
        if (rewardItemClass != null && earnedListenerClass != null) {
            try {
                defReward = rewardItemClass.getDeclaredField("DEFAULT_REWARD").get(null);
            } catch (Throwable e) {
                logError("Failed to read RewardItem.DEFAULT_REWARD", e);
            }
        }
        if (defReward != null) {
            hookFullscreenAdType(
                    "com.google.android.gms.ads.rewarded.RewardedAd",
                    "com.google.android.gms.ads.rewarded.RewardedAdLoadCallback",
                    earnedListenerClass,
                    defReward,
                    "GoogleAd-Rewarded"
            );
            hookFullscreenAdType(
                    "com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd",
                    "com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAdLoadCallback",
                    earnedListenerClass,
                    defReward,
                    "GoogleAd-RewardedInterstitial"
            );
        }
        hookFullscreenAdType(
                "com.google.android.gms.ads.interstitial.InterstitialAd",
                "com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback",
                null,
                null,
                "GoogleAd-Interstitial"
        );
    }

    private void hookFullscreenAdType(
            String adClassName,
            String loadCallbackClassName,
            Class<?> earnedListenerClass,
            Object defReward,
            String label) {
        Class<?> adClass = findClass(adClassName);
        Class<?> loadCallbackClass = findClass(loadCallbackClassName);
        if (adClass == null || loadCallbackClass == null) {
            return;
        }
        final boolean isRewarded = earnedListenerClass != null && defReward != null;
        XposedBridge.hookAllMethods(adClass, "load", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.args == null) {
                    return;
                }
                for (Object obj : param.args) {
                    if (!loadCallbackClass.isInstance(obj) || isHooked(obj.getClass().getName())) {
                        continue;
                    }
                    XposedBridge.hookAllMethods(obj.getClass(), "onAdLoaded", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam loadParam) {
                            if (loadParam.args == null || loadParam.args.length == 0 || loadParam.args[0] == null) {
                                return;
                            }
                            Class<?> adImplClass = loadParam.args[0].getClass();
                            if (isHooked(adImplClass.getName())) {
                                return;
                            }
                            XposedBridge.hookAllMethods(adImplClass, "setFullScreenContentCallback", new XC_MethodHook() {
                                @Override
                                protected void beforeHookedMethod(MethodHookParam cbParam) {
                                    if (cbParam.thisObject != null && cbParam.args != null && cbParam.args.length == 1) {
                                        if (cbParam.args[0] != null) {
                                            callbacks.put(cbParam.thisObject, cbParam.args[0]);
                                        } else {
                                            callbacks.remove(cbParam.thisObject);
                                        }
                                    }
                                }
                            });
                            XposedBridge.hookAllMethods(adImplClass, "show", new XC_MethodHook() {
                                @Override
                                protected void beforeHookedMethod(MethodHookParam showParam) {
                                    Object callback = showParam.thisObject != null
                                            ? callbacks.remove(showParam.thisObject) : null;
                                    if (!isRewarded) {
                                        showParam.setResult(null);
                                        if (callback != null) {
                                            postStaged(80L, 140L,
                                                    () -> callMethod(callback, "onAdShowedFullScreenContent"),
                                                    () -> callMethod(callback, "onAdDismissedFullScreenContent"));
                                        }
                                        log(label, ": skipped");
                                        return;
                                    }
                                    if (showParam.args == null) {
                                        return;
                                    }
                                    for (Object arg : showParam.args) {
                                        if (earnedListenerClass.isInstance(arg)) {
                                            showParam.setResult(null);
                                            postStaged(80L, 140L,
                                                    callback != null ? () -> callMethod(callback, "onAdShowedFullScreenContent") : null,
                                                    () -> callMethod(arg, "onUserEarnedReward", defReward),
                                                    callback != null ? () -> callMethod(callback, "onAdDismissedFullScreenContent") : null);
                                            log(label, ": reward granted");
                                            return;
                                        }
                                    }
                                    logWarn(label, ".show called without OnUserEarnedRewardListener");
                                }
                            });
                        }
                    });
                    break;
                }
            }
        });
    }
}
