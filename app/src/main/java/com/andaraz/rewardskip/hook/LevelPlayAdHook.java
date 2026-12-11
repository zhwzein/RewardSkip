package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.util.Map;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Reward and interstitial skip hook for Unity LevelPlay Ad Unit API
 * ({@code LevelPlayRewardedAd} and {@code LevelPlayInterstitialAd}).
 */
public class LevelPlayAdHook extends BaseHook {
    private final Map<Object, Object> listeners = weakMap();
    private final Map<Object, Object> adInfos = weakMap();

    public LevelPlayAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        hookLevelPlayAd(
                "com.unity3d.mediation.rewarded.LevelPlayRewardedAd",
                createDefaultReward(),
                true,
                "LevelPlay-Rewarded"
        );
        hookLevelPlayAd(
                "com.unity3d.mediation.interstitial.LevelPlayInterstitialAd",
                null,
                false,
                "LevelPlay-Interstitial"
        );
    }

    private void hookLevelPlayAd(String adClassName, Object rewardObj, boolean isRewarded, String label) {
        Class<?> adClass = findClass(adClassName);
        if (adClass == null) {
            return;
        }
        if (isRewarded && rewardObj == null) {
            logWarn("LevelPlayRewardedAd found, but LevelPlayReward could not be instantiated");
        }
        XposedBridge.hookAllMethods(adClass, "setListener", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.thisObject == null || param.args == null || param.args.length != 1) {
                    return;
                }
                Object listener = param.args[0];
                if (listener == null) {
                    listeners.remove(param.thisObject);
                    return;
                }
                listeners.put(param.thisObject, listener);
                if (isHooked(listener.getClass().getName())) {
                    return;
                }
                XposedBridge.hookAllMethods(listener.getClass(), "onAdLoaded", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam loadParam) {
                        if (loadParam.thisObject != null && loadParam.args != null
                                && loadParam.args.length >= 1 && loadParam.args[0] != null) {
                            adInfos.put(loadParam.thisObject, loadParam.args[0]);
                        }
                    }
                });
            }
        });
        XposedBridge.hookAllMethods(adClass, "showAd", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object listener = param.thisObject != null ? listeners.get(param.thisObject) : null;
                Object adInfo = listener != null ? adInfos.remove(listener) : null;
                if (listener != null && adInfo != null) {
                    param.setResult(null);
                    postStaged(80L, 140L,
                            () -> callMethod(listener, "onAdDisplayed", adInfo),
                            (isRewarded && rewardObj != null)
                                    ? () -> callMethod(listener, "onAdRewarded", rewardObj, adInfo) : null,
                            () -> callMethod(listener, "onAdClosed", adInfo));
                    log(label, isRewarded ? ": reward granted" : ": skipped");
                } else {
                    logWarn(label, ".showAd called without cached state (listener=",
                            listener != null, ", adInfo=", adInfo != null, ")");
                }
            }
        });
    }

    private Object createDefaultReward() {
        Class<?> rewardClass = findClass("com.unity3d.mediation.rewarded.LevelPlayReward");
        if (rewardClass == null) {
            return null;
        }
        try {
            return XposedHelpers.newInstance(rewardClass, "Reward", 1);
        } catch (Throwable ignore) {
        }
        try {
            return XposedHelpers.newInstance(rewardClass, 1, "Reward");
        } catch (Throwable e) {
            logDebug("LevelPlayReward instantiation failed: ", e.getMessage());
            return null;
        }
    }
}
