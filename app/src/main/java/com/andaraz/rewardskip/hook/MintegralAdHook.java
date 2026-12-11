package com.andaraz.rewardskip.hook;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;

import java.lang.ref.WeakReference;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Reward hook for Mintegral (MBridge) rewarded video ads.
 */
public class MintegralAdHook extends BaseHook {
    private volatile WeakReference<Object> listenerRef;
    private volatile Object lastParam;
    private XC_MethodHook setListenerHook;
    private XC_MethodHook callbackHook;

    public MintegralAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> activityClass = findClass("com.mbridge.msdk.reward.player.MBRewardVideoActivity");
        Class<?> rewardInfoClass = findClass("com.mbridge.msdk.out.RewardInfo");
        if (activityClass == null || rewardInfoClass == null) {
            return;
        }
        final Object fakeReward;
        try {
            fakeReward = XposedHelpers.newInstance(rewardInfoClass, true, 0);
        } catch (Throwable e) {
            logError("Failed to instantiate MBridge RewardInfo", e);
            return;
        }
        XposedHelpers.findAndHookMethod(activityClass, "onCreate", Bundle.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                WeakReference<Object> ref = listenerRef;
                Object listener = ref != null ? ref.get() : null;
                Object rewardParam = lastParam;
                if (listener != null && rewardParam != null) {
                    callMethod(listener, "onVideoComplete", rewardParam);
                    callMethod(listener, "onAdClose", rewardParam, fakeReward);
                    ((Activity) param.thisObject).finish();
                    log("MintegralAd: reward granted");
                }
            }
        });
        hookHandler(findClass("com.mbridge.msdk.out.MBBidRewardVideoHandler"));
        hookHandler(findClass("com.mbridge.msdk.out.MBRewardVideoHandler"));
    }

    private void hookHandler(Class<?> clazz) {
        if (clazz == null) {
            return;
        }
        if (callbackHook == null) {
            callbackHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.thisObject != null && param.args.length > 0 && param.args[0] != null) {
                        listenerRef = new WeakReference<>(param.thisObject);
                        lastParam = param.args[0];
                    }
                }
            };
        }
        if (setListenerHook == null) {
            setListenerHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    for (Object obj : param.args) {
                        if (obj != null && !isHooked(obj.getClass().getName())) {
                            XposedBridge.hookAllMethods(obj.getClass(), "onLoadSuccess", callbackHook);
                        }
                    }
                }
            };
        }
        XposedBridge.hookAllMethods(clazz, "setRewardVideoListener", setListenerHook);
    }
}
