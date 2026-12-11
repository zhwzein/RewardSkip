package com.andaraz.rewardskip.hook;

import android.content.Context;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Reward hook for Leyou Fusion SDK rewarded video ads.
 */
public class FusionAdHook extends BaseHook {
    public FusionAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> sdkClass = findClass("com.leyou.fusionsdk.FusionAdSDK");
        Class<?> listenerClass = findClass("com.leyou.fusionsdk.ads.rewardvideo.RewardVideoAdListener");
        if (sdkClass == null || listenerClass == null) {
            return;
        }
        XposedBridge.hookAllMethods(sdkClass, "loadRewardVideoAd", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                for (Object obj : param.args) {
                    if (!listenerClass.isInstance(obj)) {
                        continue;
                    }
                    callMethod(obj, "onReward", "");
                    log("FusionAd: reward granted");
                    param.setResult(null);
                    return;
                }
            }
        });
    }
}
