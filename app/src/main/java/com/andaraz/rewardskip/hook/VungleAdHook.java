package com.andaraz.rewardskip.hook;

import android.content.Context;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Reward hook for Vungle (legacy Warren SDK) rewarded ads.
 */
public class VungleAdHook extends BaseHook {
    public VungleAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> vungleClass = findClass("com.vungle.warren.Vungle");
        Class<?> callbackClass = findClass("com.vungle.warren.PlayAdCallback");
        if (vungleClass == null || callbackClass == null) {
            return;
        }
        XposedBridge.hookAllMethods(vungleClass, "playAd", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.args.length == 0 || param.args[0] == null) {
                    return;
                }
                String id = param.args[0].toString();
                for (Object obj : param.args) {
                    if (callbackClass.isInstance(obj)) {
                        callMethod(obj, "creativeId", id);
                        callMethod(obj, "onAdStart", id);
                        callMethod(obj, "onAdViewed", id);
                        callMethod(obj, "onAdRewarded", id);
                        callMethod(obj, "onAdEnd", id);
                        callMethod(obj, "onAdEnd", id, true, false);
                        param.setResult(null);
                        log("VungleAd: reward granted");
                        return;
                    }
                }
            }
        });
    }
}
