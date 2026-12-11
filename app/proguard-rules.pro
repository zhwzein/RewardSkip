# Keep Xposed module entry point referenced by assets/xposed_init
-keep class com.andaraz.rewardskip.Start {
    public <init>();
    public void handleLoadPackage(de.robv.android.xposed.callbacks.XC_LoadPackage$LoadPackageParam);
}

# Preserve hook simple class names for readable diagnostic logs in LSPosed
-keepnames class com.andaraz.rewardskip.hook.**

# Keep Xposed API classes from triggering missing-class warnings
-dontwarn de.robv.android.xposed.**
