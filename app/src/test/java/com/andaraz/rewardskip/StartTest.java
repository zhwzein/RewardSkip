package com.andaraz.rewardskip;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StartTest {

    @Test
    public void shouldHookPackage_returnsFalseWhenNull() {
        assertFalse(Start.shouldHookPackage(null));
    }

    @Test
    public void shouldHookProcess_returnsFalseWhenNotFirstApplication() {
        assertFalse(Start.shouldHookProcess(false, "com.example.app", "com.example.app"));
    }

    @Test
    public void shouldHookProcess_returnsFalseWhenProcessNamesNull() {
        assertFalse(Start.shouldHookProcess(true, null, "com.example.app"));
        assertFalse(Start.shouldHookProcess(true, "com.example.app", null));
        assertFalse(Start.shouldHookProcess(true, null, null));
    }

    @Test
    public void shouldHookProcess_returnsFalseForSecondaryProcess() {
        assertFalse(Start.shouldHookProcess(true, "com.example.app:remote", "com.example.app"));
    }

    @Test
    public void shouldHookProcess_returnsTrueForMainProcess() {
        assertTrue(Start.shouldHookProcess(true, "com.example.app", "com.example.app"));
    }
}
