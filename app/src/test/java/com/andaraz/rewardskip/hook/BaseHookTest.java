package com.andaraz.rewardskip.hook;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;

import java.util.Map;

public class BaseHookTest {

    private enum SampleFinishState {
        ERROR,
        SKIPPED,
        COMPLETED
    }

    private enum SampleWithoutCompleted {
        STARTED,
        FAILED
    }

    private static class SubclassInitHook extends BaseHook {
        private final String initializedField = "ready";
        String observedInRunHook;

        SubclassInitHook(Context ctx) {
            super(ctx);
        }

        @Override
        protected void runHook() {
            observedInRunHook = initializedField;
        }
    }

    private static class TestUnityHook extends UnityAdHook1 {
        private final Class<?> resolvedClass;

        TestUnityHook(Class<?> resolvedClass) {
            super(null);
            this.resolvedClass = resolvedClass;
        }

        @Override
        protected Class<?> findClass(String name) {
            return resolvedClass;
        }
    }

    @Test
    public void initRunsAfterSubclassFieldsAreInitialized() {
        SubclassInitHook hook = new SubclassInitHook(null);
        assertNull(hook.observedInRunHook);
        hook.init();
        assertEquals("ready", hook.observedInRunHook);
    }

    @Test
    public void isHookedTracksClassesAtomicallyAndGuardsNull() {
        SubclassInitHook hook = new SubclassInitHook(null);
        assertTrue(hook.isHooked(null));
        assertFalse(hook.isHooked("com.example.AdClass"));
        assertTrue(hook.isHooked("com.example.AdClass"));
        assertFalse(hook.isHooked("com.example.OtherAdClass"));
    }

    @Test
    public void weakMapStoresPerInstanceEntries() {
        Map<Object, String> map = BaseHook.weakMap();
        Object k1 = new Object();
        Object k2 = new Object();
        map.put(k1, "first");
        map.put(k2, "second");
        assertEquals("first", map.get(k1));
        assertEquals("second", map.get(k2));
    }

    @Test
    public void unityResolveCompletedEnumHandlesNullNonEnumAndValidEnum() {
        TestUnityHook nullHook = new TestUnityHook(null);
        assertFalse(nullHook.resolveCompletedEnum("missing"));
        assertNull(nullHook.fakeEnum);

        TestUnityHook nonEnumHook = new TestUnityHook(String.class);
        assertFalse(nonEnumHook.resolveCompletedEnum("java.lang.String"));
        assertNull(nonEnumHook.fakeEnum);

        TestUnityHook missingConstHook = new TestUnityHook(SampleWithoutCompleted.class);
        assertFalse(missingConstHook.resolveCompletedEnum("missingConst"));
        assertNull(missingConstHook.fakeEnum);

        TestUnityHook validHook = new TestUnityHook(SampleFinishState.class);
        assertTrue(validHook.resolveCompletedEnum("valid"));
        assertNotNull(validHook.fakeEnum);
        assertEquals(SampleFinishState.COMPLETED, validHook.fakeEnum);
    }
}
