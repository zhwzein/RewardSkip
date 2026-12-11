package com.andaraz.rewardskip.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SdkProbeTest {

    @Test
    public void detectReturnsEmptyWhenNoClassesMatch() {
        List<String> result = SdkProbe.detect(name -> false);
        assertTrue(result.isEmpty());
    }

    @Test
    public void detectIdentifiesPresentSdksAndIgnoresLookupErrors() {
        Set<String> present = new HashSet<>(Arrays.asList(
                "com.bytedance.sdk.openadsdk.api.reward.PAGRewardedAd",
                "com.google.android.gms.ads.rewarded.RewardedAd"
        ));
        List<String> result = SdkProbe.detect(name -> {
            if (name.contains("mbridge")) {
                throw new RuntimeException("simulated loader error");
            }
            return present.contains(name);
        });
        assertEquals(Arrays.asList("AdMob-Rewarded", "Pangle-Global-v5+"), result);
    }
}
