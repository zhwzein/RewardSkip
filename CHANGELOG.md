# Changelog

All notable changes to **RewardSkip** (rebranded from SkipRewardAd, maintained by [zhwzein](https://github.com/zhwzein)) are documented in this file.

## [2.0.0] - 2026-12-11

### Rebrand & Identity
- Rebranded application and project from `SkipRewardAd` (`cn.xylin.skiprewardad`) to **RewardSkip** (`com.andaraz.rewardskip`) by [zhwzein](https://github.com/zhwzein).
- Updated `settings.gradle`, `app/build.gradle`, `AndroidManifest.xml`, `assets/xposed_init`, `strings.xml`, `values-zh-rCN/strings.xml`, and `README.md`.
- Replaced legacy Chinese log tags and comments with structured English logs (`[RewardSkip][<Level>][<Tag>]`).

### Build Toolchain & Android Compatibility
- Upgraded Gradle wrapper to **9.5.0** and tracked `gradle/wrapper/` in `.gitignore` for reproducible local and CI builds.
- Upgraded Android Gradle Plugin (AGP) from `7.2.2` to **9.3.1**.
- Upgraded `compileSdk` and `targetSdk` from `32` to **36** (Android 16) while preserving `minSdk 21`.
- Upgraded Java source/target compatibility from Java 8 to **Java 17**.
- Migrated manifest `package` attribute to `android.namespace` in `app/build.gradle` (required by AGP 8+/9+).
- Added `https://api.xposed.info/` Maven repository to `settings.gradle` so `de.robv.android.xposed:api:82` resolves cleanly on fresh builds and CI.
- Removed deprecated `zipAlignEnabled` and unused `compileOnly 'de.robv.android.xposed:api:82:sources'`.
- Enabled `buildFeatures.buildConfig` and `org.gradle.configuration-cache=true`.
- Added `app/proguard-rules.pro` (and un-ignored it in `.gitignore`) with explicit `-keep` rules for `com.andaraz.rewardskip.Start` so R8 minification/repackaging does not break Xposed module loading.
- Configured APK Signature Scheme v1/v2/v3 on both Debug and Release builds with automatic debug-key fallback when `KEYSTORE_PATH` is unset, ensuring `app-release.apk` is always signed and installable on Android 11–16 (fixing "package appears to be invalid" caused by unsigned release APKs).
- Updated `AndroidManifest.xml` with `android:allowBackup="false"`, `android:hasCode="true"`, and `xposedminversion=82` for LSPosed / Magisk / KernelSU compatibility.

### Bug Fixes, Crash & Memory Leak Prevention
- **GoogleAdHook1**:
  - Fixed inverted null check (`param.args[0] == null` -> `!= null`) that previously prevented `FullScreenContentCallback` from ever being captured and disabled the entire AdMob hook.
  - Fixed `isHooked` key from base class `RewardedAdLoadCallback` to concrete subclass `obj.getClass().getName()`.
  - Stored callbacks per `RewardedAd` instance in a `WeakHashMap`; reward callback now triggers even when an app does not register a `FullScreenContentCallback`.
- **UnityAdHook1 & UnityAdHook2**:
  - Fixed `NullPointerException` when enum class is absent and fixed inverted return value (`fakeEnum == null` -> `false`) in `resolveCompletedEnum`.
  - Replaced strong listener references with `WeakReference` and deduplicated `AdUnit.open` hook logic.
  - Captured actual `placementId` passed to `UnityAds.show(...)` instead of always hardcoding `"rewardedVideo"`.
- **TTAdHook**:
  - Added null checks on `ClassLoader.loadClass` argument/result and guarded `onStart` hooking with `isHooked(clazz.getName())` to prevent unbounded duplicate hooks.
  - Replaced shared mutable `Bundle` and single `hash` int with per-call `Bundle` instances and a `WeakHashMap`-backed Activity set.
- **BaiduAdHook**:
  - Fixed reflective field scan that previously stopped on the first `com.baidu.mobads.sdk.internal.*` field even when it did not contain `ScreenVideoAdListener`.
  - Added null check on `adProd.get(...)` and switched to `hookAllMethods(..., "show", ...)`.
- **GdtAdHook1 & GdtAdHook2**:
  - Removed spurious `onError` callback invocation after `onReward`, added null checks for `adListener` and listener class, and guarded reflective `RewardResult` construction.
- **ApplovinAdHook, KsAdHook, MintegralAdHook, SigmobAdHook, VungleAdHook, FusionAdHook**:
  - Migrated single mutable listener/ad fields to per-instance `WeakHashMap` or `WeakReference` to avoid cross-ad state corruption and memory leaks.
  - Added null/bounds guards on `param.args` and `List` elements.
  - Removed accidental `isDebug() = true` override in `FusionAdHook` and unused imports in `KsAdHook` and `MintegralAdHook`.
- **Start & BaseHook**:
  - Separated `BaseHook.init()` from superclass constructor to prevent calling overridable `runHook()` before subclass fields initialize.
  - Replaced `Start` hash check with `AtomicBoolean` and added null guards for `load.appInfo` / `load.processName`.
  - Made `BaseHook.isHooked` atomic via `ConcurrentHashMap` key set and thread-safe `Handler` initialization.

### New Modern Ad SDK & Interstitial Skip Hooks
- **LevelPlayAdHook**: Added reward & interstitial skip support for Unity LevelPlay Ad Unit API (`LevelPlayRewardedAd`, `LevelPlayInterstitialAd`).
- **IronSourceAdHook**: Added reward & interstitial skip support for IronSource SDK (`com.ironsource.mediationsdk.IronSource` LevelPlay and legacy listeners).
- **InMobiAdHook**: Added reward & interstitial skip support for InMobi (`com.inmobi.ads.InMobiInterstitial`).
- **PangleAdHook**: Added reward & interstitial skip support for ByteDance Pangle Global SDK v5+ (`PAGRewardedAd`, `PAGInterstitialAd`) with `PAGRewardItem` proxy/reflection fallback.
- **VungleV7AdHook**: Added support for Liftoff / Vungle SDK v7+ (`com.vungle.ads.RewardedAd`).
- **MetaAdHook**: Added support for Meta Audience Network (`com.facebook.ads.RewardedVideoAd`).
- **ApplovinAdHook**: Upgraded for AppLovin MAX v12/v13+ (`MaxRewardedAd` + `MaxInterstitialAd`, `onAdDisplayed`/`onAdHidden`, dynamic `MaxReward` proxy fallback).
- **GoogleAdHook1**: Extended to support AdMob `RewardedAd`, `RewardedInterstitialAd`, and `InterstitialAd`.

- **Async Staged Callback Dispatch (`BaseHook.postStaged`)**: Dispatched fullscreen/rewarded ad lifecycle callbacks asynchronously (`80ms` + `140ms` steps on main `Handler`) and consumed one-shot ad state on show across AppLovin MAX, Pangle v5+, AdMob, LevelPlay, IronSource, Vungle v7+, Meta, and InMobi hooks to prevent Unity/JNI re-entrancy crashes on `showAd()` / `show()`.
- **Abstract-Safe Hooking (`BaseHook.hookConcreteMethods`)**: Skips `abstract` methods to prevent `IllegalArgumentException` on modern Vector/LSPosed (`libxposed` legacy bridge) runtimes.

### Logging, Error Handling & Testing
- Added [HookLogger.java](app/src/main/java/com/andaraz/rewardskip/util/HookLogger.java) for structured, thread-safe logging (`D`/`I`/`W`/`E`) with automatic debug toggling via `BuildConfig.DEBUG` and explicit warning/error reporting when detected ad SDK internals fail reflection.
- Added [SdkProbe.java](app/src/main/java/com/andaraz/rewardskip/util/SdkProbe.java) and startup `INFO` logging in `Start.java` so LSPosed logs always confirm module load and report which ad SDKs are present in target apps.
- Added JUnit 4 unit test suite (`StartTest`, `HookLoggerTest`, `BaseHookTest`, `SdkProbeTest`).
- Added GitHub Actions workflow `.github/workflows/build.yml` to automatically run unit tests, build Debug & Release APKs, verify `com.andaraz.rewardskip.Start` inside the Release APK DEX, upload APK artifacts, and publish GitHub Releases on `v*` tags.
