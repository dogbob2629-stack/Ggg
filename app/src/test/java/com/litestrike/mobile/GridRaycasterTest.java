package com.litestrike.mobile;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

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

    @Test
    public void treatsNullRowsAsSolidBoundaries() {
        String[] mapWithMissingRow = {"000", null, "000"};
        assertEquals(0.5f, GridRaycaster.cast(mapWithMissingRow, 1.5f, 0.5f,
                (float) (Math.PI / 2.0), 8f), 0.001f);
    }

    @Test
    public void treatsShortRowsAsSolidBeyondTheirEnd() {
        String[] raggedMap = {"000", "0"};
        assertEquals(2.5f, GridRaycaster.cast(raggedMap, 0.5f, 0.5f, 0f, 8f), 0.001f);
    }

    @Test
    public void rejectsNonPositiveMaximumDistance() {
        try {
            GridRaycaster.cast(MAP, 1.5f, 1.5f, 0f, 0f);
            fail("Expected IllegalArgumentException for zero maximum distance");
        } catch (IllegalArgumentException expected) {
            // Expected: a ray must have a positive finite distance limit.
        }
    }

    @Test
    public void rejectsNonFiniteRayAngles() {
        try {
            GridRaycaster.cast(MAP, 1.5f, 1.5f, Float.NaN, 8f);
            fail("Expected IllegalArgumentException for a non-finite angle");
        } catch (IllegalArgumentException expected) {
            // Expected: invalid angles must not enter the traversal loop.
        }
    }
}
