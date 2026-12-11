# RewardSkip

**by [zhwzein](https://github.com/zhwzein)**

Modernized Xposed / LSPosed module (fork & rebrand of SkipRewardAd) to skip supported rewarded video ads and trigger client-side reward callbacks directly.

## Requirements & Ecosystem Compatibility
- **Android:** API 21–36 (`minSdk 21`, `compileSdk 36`, `targetSdk 36`).
- **Root / Injection Stack:**
  - **Magisk** + Zygisk + **LSPosed** (or active Android 14–16 forks such as JingMatrix/ReLSPosed).
  - **KernelSU / APatch** + **ZygiskNext** / **ReZygisk** + **LSPosed**.
  - Legacy Xposed / EdXposed (API 82+).
- **Setup:** Install the APK -> enable **RewardSkip** in LSPosed Manager -> check only the target apps you want to hook in Module Scope -> force-stop and relaunch the target app.
- **Note on Module Scope:** `xposedscope` is intentionally not hardcoded because target apps vary per user. Select target apps manually in LSPosed Manager.

## Supported Ad SDKs & Compatibility Status

> **Important:** Client-side hooking only works on apps that validate rewards locally. Ads verified with **Server-Side Verification (SSV)** cannot be bypassed on the client.

| Hook Class | Ad Network / SDK | Target Class(es) | Runtime Verification Status |
| :--- | :--- | :--- | :--- |
| `ApplovinAdHook` | AppLovin MAX | `com.applovin.mediation.ads.MaxRewardedAd` | Code audited & fixed; requires on-device test |
| `BaiduAdHook` | Baidu MobAds | `com.baidu.mobads.sdk.api.RewardVideoAd` | Code audited & fixed; requires on-device test |
| `FusionAdHook` | Leyou Fusion SDK | `com.leyou.fusionsdk.FusionAdSDK` | Code audited & fixed; requires on-device test |
| `GdtAdHook1` | Tencent GDT (Tangram) | `com.qq.e.tg.rewardAD.TangramRewardAD` | Code audited & fixed; requires on-device test |
| `GdtAdHook2` | Tencent GDT | `com.qq.e.ads.rewardvideo.RewardVideoAD` | Code audited & fixed; requires on-device test |
| `GoogleAdHook1` | Google AdMob | `com.google.android.gms.ads.rewarded.RewardedAd` | Critical bug fixed; requires on-device test |
| `KsAdHook` | Kuaishou (KS) | `com.kwad.sdk.KsAdSDKImpl` | Code audited & fixed; requires on-device test |
| `MintegralAdHook` | Mintegral (MBridge) | `com.mbridge.msdk.reward.player.MBRewardVideoActivity` | Code audited & fixed; requires on-device test |
| `SigmobAdHook` | Sigmob WindAd | `com.sigmob.windad.rewardVideo.WindRewardVideoAd` | Code audited & fixed; requires on-device test |
| `TTAdHook` | ByteDance Pangle / CSJ | `com.bytedance.sdk.openadsdk.TTRewardVideoAd` | Code audited & fixed; requires on-device test |
| `UnityAdHook1` | Unity Ads v3 (legacy) | `com.unity3d.ads.IUnityAdsListener` | Legacy SDK; bug fixed; requires on-device test |
| `UnityAdHook2` | Unity Ads v4 | `com.unity3d.ads.IUnityAdsShowListener` | Bug fixed; requires on-device test |
| `VungleAdHook` | Vungle (legacy Warren SDK) | `com.vungle.warren.Vungle` | Legacy SDK (pre-v7); requires on-device test |

## Automated Build (GitHub Actions)
Every push to `main`/`master`, pull request, manual dispatch, or version tag (`v*`) runs [`.github/workflows/build.yml`](.github/workflows/build.yml):
1. Executes JUnit unit tests (`./gradlew testDebugUnitTest`).
2. Builds `RewardSkip-debug.apk` and `RewardSkip-release*.apk`.
3. Verifies `assets/xposed_init` and `Lcom/andaraz/rewardskip/Start;` exist in the Release APK DEX after R8 minification.
4. Uploads APK artifacts (and attaches them to a GitHub Release on `v*` tags).

Optional GitHub Actions Secrets for signed Release APKs:
- `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Local Build & Test
```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
```

## Package Info
- **App Name:** `RewardSkip`
- **Application ID:** `com.andaraz.rewardskip`
- **Xposed Entry:** `com.andaraz.rewardskip.Start`
- **Author:** [zhwzein](https://github.com/zhwzein)
- **Changelog:** [CHANGELOG.md](CHANGELOG.md)
