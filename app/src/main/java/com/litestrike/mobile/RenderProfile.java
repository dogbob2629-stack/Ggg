package com.litestrike.mobile;

/** Keeps the software renderer bounded on low-memory Android phones. */
public final class RenderProfile {
    private RenderProfile() { }

    public static int maxColumns(boolean lite, int memoryClassMb) {
        if (lite) return 160;
        if (memoryClassMb < 192) return 160;
        if (memoryClassMb < 384) return 240;
        return 360;
    }

    /** Target frame interval: 30 FPS for Lite/low-memory, up to 60 FPS for Full. */
    public static int frameDelayMs(boolean lite, int memoryClassMb) {
        if (lite || memoryClassMb < 192) return 33;
        return 16;
    }
}
