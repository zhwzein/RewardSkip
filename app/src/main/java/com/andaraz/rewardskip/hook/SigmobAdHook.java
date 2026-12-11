package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.util.Map;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Reward hook for Sigmob WindAd rewarded video ads.
 */
public class SigmobAdHook extends BaseHook {
    private final Map<Object, String> adIds = weakMap();

    public SigmobAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> adClass = findClass("com.sigmob.windad.rewardVideo.WindRewardVideoAd");
        Class<?> rewardInfoClass = findClass("com.sigmob.windad.rewardVideo.WindRewardInfo");
        if (adClass == null || rewardInfoClass == null) {
            return;
        }
        final Object rewardInfo;
        try {
            rewardInfo = XposedHelpers.newInstance(rewardInfoClass, true);
        } catch (Throwable e) {
            logError("Failed to instantiate WindRewardInfo", e);
            return;
        }
        XposedHelpers.findAndHookMethod(adClass, "onVideoAdLoadSuccess", String.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.thisObject != null && param.args[0] instanceof String) {
                    adIds.put(param.thisObject, (String) param.args[0]);
                }
            }
        });
        XposedBridge.hookAllMethods(adClass, "show", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String adId = param.thisObject != null ? adIds.get(param.thisObject) : null;
                if (adId == null) {
                    return;
                }
                callMethod(param.thisObject, "onVideoAdPlayStart", adId);
                callMethod(param.thisObject, "onVideoAdPlayComplete", rewardInfo, adId);
                callMethod(param.thisObject, "onVideoAdPlayEnd", adId);
                callMethod(param.thisObject, "onVideoAdClosed", adId);
                log("SigmobAd: reward granted");
                param.setResult(true);
            }
        });
    }
}
