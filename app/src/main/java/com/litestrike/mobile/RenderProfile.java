package com.litestrike.mobile;

/** Separates render quality from frame pacing on a wide range of Android devices. */
public final class RenderProfile {
    private RenderProfile() { }

    public static int maxColumns(boolean lite, int memoryClassMb) {
        if (lite) return 160;
        if (memoryClassMb < 192) return 160;
        if (memoryClassMb < 384) return 240;
        return 360;
    }

    /** Target 60 FPS for both editions; low memory reduces detail, not frame rate. */
    public static int frameDelayMs(boolean lite, int memoryClassMb) {
        return 16;
    }
}
