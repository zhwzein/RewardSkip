package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.lang.reflect.Field;
import java.util.HashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/**
 * Reward hook for Tencent GDT RewardVideoAD.
 */
public class GdtAdHook2 extends BaseHook {
    public GdtAdHook2(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> adClass = findClass("com.qq.e.ads.rewardvideo.RewardVideoAD");
        Class<?> listenerClass = findClass("com.qq.e.ads.rewardvideo.RewardVideoADListener");
        if (adClass == null || listenerClass == null) {
            return;
        }
        Field targetField;
        try {
            targetField = XposedHelpers.findFirstFieldByExactType(adClass, listenerClass);
        } catch (Throwable e) {
            logWarn("RewardVideoAD listener field not found: ", e.getMessage());
            return;
        }
        XposedHelpers.findAndHookMethod(adClass, "loadAD", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object adListener = XposedHelpers.getObjectField(param.thisObject, targetField.getName());
                if (adListener == null) {
                    return;
                }
                getHandler().post(() -> {
                    callMethod(adListener, "onADLoad");
                    callMethod(adListener, "onReward", new HashMap<String, Object>());
                    callMethod(adListener, "onVideoComplete");
                    callMethod(adListener, "onADClose");
                    log("GdtAd2: reward granted");
                });
                param.setResult(null);
            }
        });
    }
}
