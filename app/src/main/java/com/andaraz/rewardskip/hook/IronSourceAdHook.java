package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.lang.ref.WeakReference;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Reward and interstitial skip hook for IronSource SDK
 * ({@code com.ironsource.mediationsdk.IronSource}, legacy and LevelPlay listeners).
 */
public class IronSourceAdHook extends BaseHook {
    private volatile WeakReference<Object> rewardedListenerRef;
    private volatile Object rewardedAdInfo;

    private volatile WeakReference<Object> interstitialListenerRef;
    private volatile Object interstitialAdInfo;

    public IronSourceAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> ironSourceClass = findClass("com.ironsource.mediationsdk.IronSource");
        if (ironSourceClass == null) {
            return;
        }

        XC_MethodHook rewardedSetterHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.args == null || param.args.length == 0 || param.args[0] == null) {
                    return;
                }
                Object listener = param.args[0];
                rewardedListenerRef = new WeakReference<>(listener);
                hookAdInfoCapture(listener.getClass(), "onAdAvailable", true);
                hookAdInfoCapture(listener.getClass(), "onAdReady", true);
            }
        };
        XposedBridge.hookAllMethods(ironSourceClass, "setLevelPlayRewardedVideoListener", rewardedSetterHook);
        XposedBridge.hookAllMethods(ironSourceClass, "setLevelPlayRewardedVideoManualListener", rewardedSetterHook);
        XposedBridge.hookAllMethods(ironSourceClass, "setRewardedVideoListener", rewardedSetterHook);

        XposedBridge.hookAllMethods(ironSourceClass, "showRewardedVideo", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                WeakReference<Object> ref = rewardedListenerRef;
                Object listener = ref != null ? ref.get() : null;
                if (listener == null) {
                    logWarn("IronSource.showRewardedVideo called without cached listener");
                    return;
                }
                String placementName = extractPlacementName(param.args);
                Object placement = resolvePlacement(ironSourceClass, placementName);
                Object adInfo = rewardedAdInfo;

                param.setResult(null);
                postStaged(80L, 140L,
                        () -> {
                            if (adInfo != null) {
                                callMethod(listener, "onAdOpened", adInfo);
                            }
                            callMethod(listener, "onRewardedVideoAdOpened");
                        },
                        () -> {
                            if (adInfo != null) {
                                callMethod(listener, "onAdRewarded", placement, adInfo);
                            }
                            callMethod(listener, "onRewardedVideoAdRewarded", placement);
                        },
                        () -> {
                            if (adInfo != null) {
                                callMethod(listener, "onAdClosed", adInfo);
                            }
                            callMethod(listener, "onRewardedVideoAdClosed");
                        });
                log("IronSource-Rewarded: reward granted (placement=", placementName, ")");
            }
        });

        XC_MethodHook interstitialSetterHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.args == null || param.args.length == 0 || param.args[0] == null) {
                    return;
                }
                Object listener = param.args[0];
                interstitialListenerRef = new WeakReference<>(listener);
                hookAdInfoCapture(listener.getClass(), "onAdReady", false);
            }
        };
        XposedBridge.hookAllMethods(ironSourceClass, "setLevelPlayInterstitialListener", interstitialSetterHook);
        XposedBridge.hookAllMethods(ironSourceClass, "setInterstitialListener", interstitialSetterHook);

        XposedBridge.hookAllMethods(ironSourceClass, "showInterstitial", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                WeakReference<Object> ref = interstitialListenerRef;
                Object listener = ref != null ? ref.get() : null;
                if (listener == null) {
                    logWarn("IronSource.showInterstitial called without cached listener");
                    return;
                }
                Object adInfo = interstitialAdInfo;
                param.setResult(null);
                postStaged(80L, 140L,
                        () -> {
                            if (adInfo != null) {
                                callMethod(listener, "onAdOpened", adInfo);
                                callMethod(listener, "onAdShowSucceeded", adInfo);
                            }
                            callMethod(listener, "onInterstitialAdOpened");
                            callMethod(listener, "onInterstitialAdShowSucceeded");
                        },
                        () -> {
                            if (adInfo != null) {
                                callMethod(listener, "onAdClosed", adInfo);
                            }
                            callMethod(listener, "onInterstitialAdClosed");
                        });
                log("IronSource-Interstitial: skipped");
            }
        });
    }

    private void hookAdInfoCapture(Class<?> listenerClass, String methodName, boolean isRewarded) {
        String key = listenerClass.getName() + "#" + methodName;
        if (isHooked(key)) {
            return;
        }
        XposedBridge.hookAllMethods(listenerClass, methodName, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.args != null && param.args.length >= 1 && param.args[0] != null) {
                    if (isRewarded) {
                        rewardedAdInfo = param.args[0];
                    } else {
                        interstitialAdInfo = param.args[0];
                    }
                }
            }
        });
    }

    private static String extractPlacementName(Object[] args) {
        if (args != null) {
            for (Object arg : args) {
                if (arg instanceof String && !((String) arg).isEmpty()) {
                    return (String) arg;
                }
            }
        }
        return "DefaultRewardedVideo";
    }

    private Object resolvePlacement(Class<?> ironSourceClass, String placementName) {
        try {
            Object placement = XposedHelpers.callStaticMethod(
                    ironSourceClass, "getRewardedVideoPlacementInfo", placementName);
            if (placement != null) {
                return placement;
            }
        } catch (Throwable ignore) {
        }
        Class<?> placementClass = findClass("com.ironsource.mediationsdk.model.Placement");
        if (placementClass != null) {
            try {
                return XposedHelpers.newInstance(placementClass, 0, placementName, false, "Reward", 1, null);
            } catch (Throwable ignore) {
            }
            try {
                return XposedHelpers.newInstance(placementClass, 0, placementName, "Reward", 1, null);
            } catch (Throwable ignore) {
            }
        }
        return null;
    }
}
