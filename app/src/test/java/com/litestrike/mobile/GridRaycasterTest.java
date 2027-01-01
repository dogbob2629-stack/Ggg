package com.litestrike.mobile;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class GridRaycasterTest {
    private static final String[] MAP = {
            "111111",
            "100001",
            "100001",
            "100001",
            "100001",
            "111111"
    };

    @Test
    public void findsHorizontalWallAtExactGridBoundary() {
        assertEquals(3.5f, GridRaycaster.cast(MAP, 1.5f, 2.5f, 0f, 18f), 0.001f);
    }

    @Test
    public void findsVerticalWall() {
        assertEquals(3.5f, GridRaycaster.cast(MAP, 2.5f, 1.5f,
                (float) (Math.PI / 2.0), 18f), 0.001f);
    }

    @Test
    public void handlesNegativeDirectionAndMapBoundary() {
        assertEquals(0.5f, GridRaycaster.cast(MAP, 1.5f, 2.5f,
                (float) Math.PI, 18f), 0.001f);
    }

    @Test
    public void returnsMaximumDistanceWhenNoWallIsReached() {
        String[] open = {"000000", "000000", "000000"};
        assertEquals(2f, GridRaycaster.cast(open, 1.5f, 1.5f, 0f, 2f), 0.001f);
    }

    @Test
    public void treatsOutsideMapAsSolid() {
        assertTrue(GridRaycaster.cast(MAP, 4.5f, 2.5f, 0f, 18f) < 1f);
    }
}
