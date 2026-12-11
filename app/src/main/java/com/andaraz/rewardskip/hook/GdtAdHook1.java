package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.lang.reflect.Field;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/**
 * Reward hook for Tencent GDT Tangram rewarded ads.
 */
public class GdtAdHook1 extends BaseHook {
    public GdtAdHook1(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> adClass = findClass("com.qq.e.tg.rewardAD.TangramRewardAD");
        Class<?> listenerClass = findClass("com.qq.e.tg.rewardAD.TangramRewardADListener");
        if (adClass == null || listenerClass == null) {
            return;
        }
        Field targetField;
        try {
            targetField = XposedHelpers.findFirstFieldByExactType(adClass, listenerClass);
        } catch (Throwable e) {
            logWarn("TangramRewardAD listener field not found: ", e.getMessage());
            return;
        }
        Object rewardResult = null;
        Class<?> resultClass = findClass("com.qq.e.tg.rewardAD.RewardResult");
        if (resultClass != null) {
            try {
                rewardResult = XposedHelpers.newInstance(resultClass);
            } catch (Throwable e) {
                logDebug("RewardResult default ctor unavailable: ", e.getMessage());
            }
        }
        final Object finalResult = rewardResult;
        XposedHelpers.findAndHookMethod(adClass, "loadAD", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object adListener = XposedHelpers.getObjectField(param.thisObject, targetField.getName());
                if (adListener == null) {
                    return;
                }
                getHandler().post(() -> {
                    callMethod(adListener, "onADLoad");
                    callMethod(adListener, "onReward");
                    if (finalResult != null) {
                        callMethod(adListener, "onReward", finalResult);
                    }
                    callMethod(adListener, "onVideoComplete");
                    callMethod(adListener, "onADClose");
                    log("GdtAd1: reward granted");
                });
                param.setResult(null);
            }
        });
    }
}
