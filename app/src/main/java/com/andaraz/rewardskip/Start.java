package com.andaraz.rewardskip;

import android.app.Application;
import android.content.Context;

import com.andaraz.rewardskip.hook.ApplovinAdHook;
import com.andaraz.rewardskip.hook.BaiduAdHook;
import com.andaraz.rewardskip.hook.BaseHook;
import com.andaraz.rewardskip.hook.FusionAdHook;
import com.andaraz.rewardskip.hook.GdtAdHook1;
import com.andaraz.rewardskip.hook.GdtAdHook2;
import com.andaraz.rewardskip.hook.GoogleAdHook1;
import com.andaraz.rewardskip.hook.InMobiAdHook;
import com.andaraz.rewardskip.hook.IronSourceAdHook;
import com.andaraz.rewardskip.hook.KsAdHook;
import com.andaraz.rewardskip.hook.LevelPlayAdHook;
import com.andaraz.rewardskip.hook.MetaAdHook;
import com.andaraz.rewardskip.hook.MintegralAdHook;
import com.andaraz.rewardskip.hook.PangleAdHook;
import com.andaraz.rewardskip.hook.SigmobAdHook;
import com.andaraz.rewardskip.hook.TTAdHook;
import com.andaraz.rewardskip.hook.UnityAdHook1;
import com.andaraz.rewardskip.hook.UnityAdHook2;
import com.andaraz.rewardskip.hook.VungleAdHook;
import com.andaraz.rewardskip.hook.VungleV7AdHook;
import com.andaraz.rewardskip.util.HookLogger;
import com.andaraz.rewardskip.util.SdkProbe;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Xposed / LSPosed module entry point for RewardSkip.
 */
public class Start implements IXposedHookLoadPackage {
    private static final String TAG = "Start";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam load) {
        if (load == null) {
            return;
        }
        HookLogger.i(TAG, "Loaded: pkg=" + load.packageName
                + ", proc=" + load.processName
                + ", first=" + load.isFirstApplication);
        if (!shouldHookPackage(load)) {
            return;
        }
        final AtomicBoolean initialized = new AtomicBoolean(false);
        try {
            XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof Context)) {
                        return;
                    }
                    if (initialized.compareAndSet(false, true)) {
                        startHook((Context) param.args[0]);
                    }
                }
            });
        } catch (Throwable t) {
            HookLogger.e(TAG, "Failed to hook Application.attach for " + load.packageName, t);
        }
    }

    static boolean shouldHookPackage(XC_LoadPackage.LoadPackageParam load) {
        return load != null && load.appInfo != null
                && shouldHookProcess(load.isFirstApplication, load.processName, load.appInfo.processName);
    }

    static boolean shouldHookProcess(boolean isFirstApplication, String processName, String appInfoProcessName) {
        return isFirstApplication
                && processName != null
                && processName.equals(appInfoProcessName);
    }

    private void startHook(Context baseContext) {
        BaseHook[] hooks = {
                new GdtAdHook1(baseContext),
                new GdtAdHook2(baseContext),
                new FusionAdHook(baseContext),
                new TTAdHook(baseContext),
                new BaiduAdHook(baseContext),
                new SigmobAdHook(baseContext),
                new MintegralAdHook(baseContext),
                new UnityAdHook1(baseContext),
                new UnityAdHook2(baseContext),
                new KsAdHook(baseContext),
                new VungleAdHook(baseContext),
                new VungleV7AdHook(baseContext),
                new GoogleAdHook1(baseContext),
                new ApplovinAdHook(baseContext),
                new PangleAdHook(baseContext),
                new MetaAdHook(baseContext),
                new LevelPlayAdHook(baseContext),
                new IronSourceAdHook(baseContext),
                new InMobiAdHook(baseContext)
        };
        for (BaseHook hook : hooks) {
            hook.init();
        }
        List<String> detected = SdkProbe.detect(baseContext.getClassLoader());
        HookLogger.i(TAG, "Initialized for " + baseContext.getPackageName()
                + " | detected SDKs: " + (detected.isEmpty() ? "none" : String.join(", ", detected)));
    }
}
