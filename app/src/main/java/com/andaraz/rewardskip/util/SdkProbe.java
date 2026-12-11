package com.andaraz.rewardskip.util;

import java.util.ArrayList;
import java.util.List;

import de.robv.android.xposed.XposedHelpers;

/**
 * Read-only diagnostic probe that detects known ad SDKs present in a target app ClassLoader.
 */
public final class SdkProbe {
    @FunctionalInterface
    interface ClassLookup {
        boolean exists(String className);
    }

    private static final String[][] KNOWN_SDKS = {
            {"AdMob-Rewarded", "com.google.android.gms.ads.rewarded.RewardedAd"},
            {"AdMob-RewardedInterstitial", "com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd"},
            {"AppLovin-MAX", "com.applovin.mediation.ads.MaxRewardedAd"},
            {"Pangle-Global-v5+", "com.bytedance.sdk.openadsdk.api.reward.PAGRewardedAd"},
            {"Pangle-CSJ-Legacy", "com.bytedance.sdk.openadsdk.TTRewardVideoAd"},
            {"GroMore-v2", "com.bytedance.msdk.api.v2.ad.reward.GMRewardAd"},
            {"CSJ-Mediation", "com.bytedance.sdk.openadsdk.mediation.ad.MediationRewardItem"},
            {"Mintegral", "com.mbridge.msdk.out.MBRewardVideoHandler"},
            {"UnityAds", "com.unity3d.ads.UnityAds"},
            {"IronSource-LevelPlay", "com.unity3d.mediation.rewarded.LevelPlayRewardedAd"},
            {"IronSource-Legacy", "com.ironsource.mediationsdk.IronSource"},
            {"Vungle-v7+", "com.vungle.ads.RewardedAd"},
            {"Vungle-Legacy", "com.vungle.warren.Vungle"},
            {"TopOn", "com.anythink.rewardvideo.api.ATRewardVideoAd"},
            {"TradPlus", "com.tradplus.ads.open.reward.TPReward"},
            {"Meta-AudienceNetwork", "com.facebook.ads.RewardedVideoAd"},
            {"InMobi", "com.inmobi.ads.InMobiInterstitial"},
            {"GDT-RewardVideo", "com.qq.e.ads.rewardvideo.RewardVideoAD"},
            {"GDT-Tangram", "com.qq.e.tg.rewardAD.TangramRewardAD"},
            {"Kuaishou", "com.kwad.sdk.KsAdSDKImpl"},
            {"Baidu-MobAds", "com.baidu.mobads.sdk.api.RewardVideoAd"},
            {"Sigmob", "com.sigmob.windad.rewardVideo.WindRewardVideoAd"},
            {"Fusion", "com.leyou.fusionsdk.FusionAdSDK"}
    };

    private SdkProbe() {
    }

    public static List<String> detect(ClassLoader classLoader) {
        if (classLoader == null) {
            return new ArrayList<>();
        }
        return detect(name -> XposedHelpers.findClassIfExists(name, classLoader) != null);
    }

    static List<String> detect(ClassLookup lookup) {
        List<String> found = new ArrayList<>();
        if (lookup == null) {
            return found;
        }
        for (String[] entry : KNOWN_SDKS) {
            try {
                if (lookup.exists(entry[1])) {
                    found.add(entry[0]);
                }
            } catch (Throwable ignore) {
            }
        }
        return found;
    }
}
