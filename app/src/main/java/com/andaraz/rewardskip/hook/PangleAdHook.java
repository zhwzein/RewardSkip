package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Map;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/**
 * Reward and interstitial skip hook for ByteDance Pangle Global SDK v5+
 * ({@code PAGRewardedAd} and {@code PAGInterstitialAd}).
 */
public class PangleAdHook extends BaseHook {
    private final Map<Object, Object> listeners = weakMap();

    public PangleAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> pagLoadListener = findClass("com.bytedance.sdk.openadsdk.api.PAGLoadListener");

        Class<?> rewardedAdClass = findClass("com.bytedance.sdk.openadsdk.api.reward.PAGRewardedAd");
        if (rewardedAdClass != null) {
            Object rewardItem = createRewardItem();
            if (rewardItem == null) {
                logWarn("PAGRewardedAd found, but PAGRewardItem could not be instantiated");
            } else {
                Class<?> loadIface = pagLoadListener != null
                        ? pagLoadListener
                        : findClass("com.bytedance.sdk.openadsdk.api.reward.PAGRewardedAdLoadListener");
                hookPagFullscreenAd(rewardedAdClass, loadIface, rewardItem, "PangleAd-Rewarded");
            }
        }

        Class<?> interstitialAdClass = findClass("com.bytedance.sdk.openadsdk.api.interstitial.PAGInterstitialAd");
        if (interstitialAdClass != null) {
            Class<?> loadIface = pagLoadListener != null
                    ? pagLoadListener
                    : findClass("com.bytedance.sdk.openadsdk.api.interstitial.PAGInterstitialAdLoadListener");
            hookPagFullscreenAd(interstitialAdClass, loadIface, null, "PangleAd-Interstitial");
        }
    }

    private void hookPagFullscreenAd(Class<?> adClass, Class<?> loadIface, Object rewardItem, String label) {
        hookConcreteMethods(adClass, "loadAd", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.args == null) {
                    return;
                }
                for (Object arg : param.args) {
                    if (arg == null) {
                        continue;
                    }
                    if (loadIface != null && !loadIface.isInstance(arg)) {
                        continue;
                    }
                    Class<?> cbClass = arg.getClass();
                    if (isHooked(cbClass.getName() + "#onAdLoaded")) {
                        continue;
                    }
                    hookConcreteMethods(cbClass, "onAdLoaded", new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam loadParam) {
                            if (loadParam.args == null || loadParam.args.length == 0 || loadParam.args[0] == null) {
                                return;
                            }
                            hookAdHierarchy(loadParam.args[0].getClass(), rewardItem, label);
                        }
                    });
                }
            }
        });
    }

    private void hookAdHierarchy(Class<?> adImplClass, Object rewardItem, String label) {
        final boolean isRewarded = rewardItem != null;
        XC_MethodHook listenerSetterHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.thisObject != null && param.args != null && param.args.length >= 1) {
                    if (param.args[0] != null) {
                        listeners.put(param.thisObject, param.args[0]);
                    } else {
                        listeners.remove(param.thisObject);
                    }
                }
            }
        };

        for (Class<?> cur = adImplClass; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            String baseKey = cur.getName();
            if (!isHooked(baseKey + "#setInteraction")) {
                hookConcreteMethods(cur, "setAdInteractionListener", listenerSetterHook);
                hookConcreteMethods(cur, "setAdInteractionCallback", listenerSetterHook);
            }
            if (!isHooked(baseKey + "#show")) {
                hookConcreteMethods(cur, "show", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (param.thisObject == null) {
                            return;
                        }
                        Object listener = listeners.get(param.thisObject);
                        if (listener == null) {
                            listener = findListenerField(param.thisObject, isRewarded);
                        }
                        if (listener != null) {
                            final Object finalListener = listener;
                            listeners.remove(param.thisObject);
                            param.setResult(null);
                            if (isRewarded) {
                                postStaged(80L, 140L,
                                        () -> callMethod(finalListener, "onAdShowed"),
                                        () -> callMethod(finalListener, "onUserEarnedReward", rewardItem),
                                        () -> callMethod(finalListener, "onAdDismissed"));
                            } else {
                                postStaged(80L, 140L,
                                        () -> callMethod(finalListener, "onAdShowed"),
                                        () -> callMethod(finalListener, "onAdDismissed"));
                            }
                            log(label, isRewarded ? ": reward granted" : ": skipped");
                        } else {
                            logWarn(label, ".show called without listener on ",
                                    param.thisObject.getClass().getName(),
                                    " | ", describeMembers(param.thisObject));
                        }
                    }
                });
            }
        }
    }

    private Object findListenerField(Object adInstance, boolean isRewarded) {
        for (Class<?> cur = adInstance.getClass(); cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            for (Field field : cur.getDeclaredFields()) {
                try {
                    field.setAccessible(true);
                    Object val = field.get(adInstance);
                    if (val == null || val == adInstance) {
                        continue;
                    }
                    if (looksLikeInteractionListener(val, isRewarded)) {
                        return val;
                    }
                    Object nested = findNestedListener(val, isRewarded);
                    if (nested != null) {
                        return nested;
                    }
                } catch (Throwable ignore) {
                }
            }
        }
        return null;
    }

    private static Object findNestedListener(Object wrapper, boolean isRewarded) {
        Class<?> cls = wrapper.getClass();
        String name = cls.getName();
        if (name.startsWith("java.") || name.startsWith("android.")) {
            return null;
        }
        for (Field field : cls.getDeclaredFields()) {
            try {
                field.setAccessible(true);
                Object inner = field.get(wrapper);
                if (inner != null && looksLikeInteractionListener(inner, isRewarded)) {
                    return inner;
                }
            } catch (Throwable ignore) {
            }
        }
        return null;
    }

    private static boolean looksLikeInteractionListener(Object obj, boolean isRewarded) {
        Class<?> cls = obj.getClass();
        boolean hasDismiss = false;
        boolean hasReward = false;
        for (Method m : cls.getMethods()) {
            String name = m.getName();
            if ("onAdDismissed".equals(name)) {
                hasDismiss = true;
            } else if ("onUserEarnedReward".equals(name)) {
                hasReward = true;
            }
        }
        return isRewarded ? hasReward : hasDismiss;
    }

    private static String describeMembers(Object obj) {
        StringBuilder sb = new StringBuilder("fields=[");
        boolean first = true;
        for (Class<?> cur = obj.getClass(); cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            for (Field f : cur.getDeclaredFields()) {
                if (!first) {
                    sb.append(", ");
                }
                first = false;
                sb.append(f.getName()).append(':').append(f.getType().getSimpleName());
            }
        }
        sb.append(']');
        return sb.toString();
    }

    private Object createRewardItem() {
        Class<?> itemClass = findClass("com.bytedance.sdk.openadsdk.api.reward.PAGRewardItem");
        if (itemClass == null) {
            return null;
        }
        if (itemClass.isInterface()) {
            try {
                return Proxy.newProxyInstance(
                        itemClass.getClassLoader(),
                        new Class<?>[]{itemClass},
                        (proxy, method, args) -> {
                            String name = method.getName();
                            if ("getRewardAmount".equals(name)) {
                                return 1;
                            }
                            if ("getRewardName".equals(name)) {
                                return "";
                            }
                            return null;
                        }
                );
            } catch (Throwable e) {
                logError("Failed to proxy PAGRewardItem", e);
                return null;
            }
        }
        try {
            return XposedHelpers.newInstance(itemClass, 1, "");
        } catch (Throwable ignore) {
        }
        try {
            return XposedHelpers.newInstance(itemClass);
        } catch (Throwable e) {
            logError("Failed to instantiate PAGRewardItem", e);
            return null;
        }
    }
}
