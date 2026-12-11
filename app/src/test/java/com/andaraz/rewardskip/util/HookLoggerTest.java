package com.andaraz.rewardskip.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class HookLoggerTest {
    private final List<String> messages = new ArrayList<>();
    private final List<Throwable> throwables = new ArrayList<>();

    @Before
    public void setUp() {
        messages.clear();
        throwables.clear();
        HookLogger.setSink(new HookLogger.Sink() {
            @Override
            public void log(String message) {
                messages.add(message);
            }

            @Override
            public void log(Throwable throwable) {
                throwables.add(throwable);
            }
        });
    }

    @After
    public void tearDown() {
        HookLogger.setSink(null);
        HookLogger.setDebugEnabled(false);
    }

    @Test
    public void debugMessagesRespectDebugFlag() {
        HookLogger.setDebugEnabled(false);
        HookLogger.d("TestHook", "hidden");
        assertTrue(messages.isEmpty());

        HookLogger.setDebugEnabled(true);
        HookLogger.d("TestHook", "visible");
        assertEquals(1, messages.size());
        assertEquals("[RewardSkip][D][TestHook] visible", messages.get(0));
    }

    @Test
    public void warningsAndErrorsAlwaysLog() {
        HookLogger.setDebugEnabled(false);
        RuntimeException err = new RuntimeException("boom");

        HookLogger.w("GoogleAdHook1", "sdk changed");
        HookLogger.e("GoogleAdHook1", "failed", err);

        assertEquals(2, messages.size());
        assertEquals("[RewardSkip][W][GoogleAdHook1] sdk changed", messages.get(0));
        assertEquals("[RewardSkip][E][GoogleAdHook1] failed", messages.get(1));
        assertEquals(1, throwables.size());
        assertEquals(err, throwables.get(0));
    }
}
