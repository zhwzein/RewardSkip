package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.lang.reflect.Proxy;
import java.util.Map;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Reward and interstitial skip hook for AppLovin MAX (v11 legacy and v12/v13+).
 */
public class ApplovinAdHook extends BaseHook {
    private static final long INITIAL_DELAY_MS = 80L;
    private static final long STEP_DELAY_MS = 140L;

    private final Map<Object, Object> listeners = weakMap();
    private final Map<Object, Object> loadedAds = weakMap();

    public ApplovinAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> maxRewardedAd = findClass("com.applovin.mediation.ads.MaxRewardedAd");
        if (maxRewardedAd != null) {
            Object defReward = createDefaultReward();
            if (defReward == null) {
                logWarn("MaxRewardedAd found, but default MaxReward could not be created");
            } else {
                hookMaxFullscreenAd(maxRewardedAd, defReward, "ApplovinAd-Rewarded");
            }
        }
        Class<?> maxInterstitialAd = findClass("com.applovin.mediation.ads.MaxInterstitialAd");
        if (maxInterstitialAd != null) {
            hookMaxFullscreenAd(maxInterstitialAd, null, "ApplovinAd-Interstitial");
        }
    }

    private void hookMaxFullscreenAd(Class<?> adClass, Object defReward, String label) {
        final boolean isRewarded = defReward != null;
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
                                && loadParam.args.length == 1 && loadParam.args[0] != null) {
                            loadedAds.put(loadParam.thisObject, loadParam.args[0]);
                        }
                    }
                });
            }
        });
        XposedBridge.hookAllMethods(adClass, "showAd", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object listener = param.thisObject != null ? listeners.get(param.thisObject) : null;
                Object maxAd = listener != null ? loadedAds.remove(listener) : null;
                if (listener != null && maxAd != null) {
                    param.setResult(null);
                    if (isRewarded) {
                        postStaged(INITIAL_DELAY_MS, STEP_DELAY_MS,
                                () -> callMethod(listener, "onAdDisplayed", maxAd),
                                () -> callMethod(listener, "onUserRewarded", maxAd, defReward),
                                () -> callMethod(listener, "onAdHidden", maxAd));
                    } else {
                        postStaged(INITIAL_DELAY_MS, STEP_DELAY_MS,
                                () -> callMethod(listener, "onAdDisplayed", maxAd),
                                () -> callMethod(listener, "onAdHidden", maxAd));
                    }
                    log(label, isRewarded ? ": reward granted" : ": skipped");
                } else {
                    logWarn(label, ".showAd called without cached state (listener=",
                            listener != null, ", maxAd=", maxAd != null, ")");
                }
            }
        });
    }

    private Object createDefaultReward() {
        Class<?> rewardImpl = findClass("com.applovin.impl.mediation.MaxRewardImpl");
        if (rewardImpl != null) {
            try {
                Object reward = rewardImpl.getDeclaredMethod("createDefault").invoke(null);
                if (reward != null) {
                    return reward;
                }
            } catch (Throwable e) {
                logDebug("MaxRewardImpl.createDefault failed: ", e.getMessage());
            }
        }
        Class<?> maxRewardIface = findClass("com.applovin.mediation.MaxReward");
        if (maxRewardIface != null && maxRewardIface.isInterface()) {
            try {
                return Proxy.newProxyInstance(
                        maxRewardIface.getClassLoader(),
                        new Class<?>[]{maxRewardIface},
                        (proxy, method, args) -> {
                            String name = method.getName();
                            if ("getAmount".equals(name)) {
                                return 1;
                            }
                            if ("getLabel".equals(name)) {
                                return "";
                            }
                            if ("toString".equals(name)) {
                                return "MaxReward{label='', amount=1}";
                            }
                            return null;
                        }
                );
            } catch (Throwable e) {
                logError("Failed to proxy MaxReward interface", e);
            }
        }
        return null;
    }
}
