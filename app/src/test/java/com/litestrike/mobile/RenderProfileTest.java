package com.litestrike.mobile;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class RenderProfileTest {
    @Test public void liteUsesLowRenderBudgetOnEveryDevice() {
        assertEquals(160, RenderProfile.maxColumns(true, 64));
        assertEquals(160, RenderProfile.maxColumns(true, 512));
    }
    @Test public void fullAdaptsToAvailableMemoryClass() {
        assertEquals(160, RenderProfile.maxColumns(false, 128));
        assertEquals(240, RenderProfile.maxColumns(false, 256));
        assertEquals(360, RenderProfile.maxColumns(false, 512));
    }
}
