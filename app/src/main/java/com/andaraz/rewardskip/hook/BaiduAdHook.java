package com.andaraz.rewardskip.hook;

import android.content.Context;

import java.lang.reflect.Field;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Reward hook for Baidu MobAds rewarded video ads.
 */
public class BaiduAdHook extends BaseHook {
    public BaiduAdHook(Context ctx) {
        super(ctx);
    }

    @Override
    protected void runHook() {
        Class<?> rewardVideoAd = findClass("com.baidu.mobads.sdk.api.RewardVideoAd");
        if (rewardVideoAd == null) {
            return;
        }
        Field foundProd = null;
        Field foundListener = null;
        for (Field field : rewardVideoAd.getDeclaredFields()) {
            if (!field.getType().getName().startsWith("com.baidu.mobads.sdk.internal.")) {
                continue;
            }
            for (Field inner : field.getType().getDeclaredFields()) {
                if (inner.getType().getName().endsWith("ScreenVideoAdListener")) {
                    foundProd = field;
                    foundListener = inner;
                    break;
                }
            }
            if (foundProd != null) {
                break;
            }
        }
        if (foundProd == null || foundListener == null) {
            logWarn("RewardVideoAd found, but internal listener field not resolved");
            return;
        }
        final Field adProd = foundProd;
        final Field adListener = foundListener;
        adProd.setAccessible(true);
        adListener.setAccessible(true);

        XposedBridge.hookAllMethods(rewardVideoAd, "show", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    Object prod = adProd.get(param.thisObject);
                    if (prod == null) {
                        return;
                    }
                    Object listener = adListener.get(prod);
                    if (listener != null) {
                        callMethod(listener, "onRewardVerify", true);
                        callMethod(listener, "playCompletion");
                        callMethod(listener, "onAdClose", 1F);
                        log("BaiduAd: reward granted");
                        param.setResult(null);
                    }
                } catch (Throwable e) {
                    logError("Failed in BaiduAd show hook", e);
                }
            }
        });
    }
}
