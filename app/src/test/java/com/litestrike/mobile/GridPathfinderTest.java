package com.litestrike.mobile;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

public final class GridPathfinderTest {
    private static final String[] OPEN_MAP = {
            "111111",
            "100001",
            "100001",
            "100001",
            "100001",
            "111111"
    };

    @Test
    public void returnsDirectNextCellWhenRouteIsOpen() {
        assertArrayEquals(new int[]{2, 2},
                GridPathfinder.nextStep(OPEN_MAP, 1, 2, 4, 2));
    }

    @Test
    public void routesAroundWallInsteadOfWalkingIntoIt() {
        String[] map = {
                "1111111",
                "1001001",
                "1001001",
                "1001001",
                "1000001",
                "1111111"
        };
        assertArrayEquals(new int[]{2, 2},
                GridPathfinder.nextStep(map, 1, 2, 5, 2));
    }

    @Test
    public void returnsNullWhenTargetIsEnclosed() {
        String[] map = {
                "11111",
                "10001",
                "10111",
                "10101",
                "11111",
                "11111"
        };
        assertNull(GridPathfinder.nextStep(map, 1, 1, 3, 3));
    }

    @Test
    public void rejectsBlockedOrOutOfBoundsEndpoints() {
        assertNull(GridPathfinder.nextStep(OPEN_MAP, 0, 1, 4, 2));
        assertNull(GridPathfinder.nextStep(OPEN_MAP, 1, 2, 8, 2));
    }

    @Test
    public void treatsMissingAndRaggedRowsAsSolid() {
        String[] map = {"000", null, "000"};
        assertNull(GridPathfinder.nextStep(map, 1, 0, 1, 2));
    }

    @Test
    public void returnsNullWhenAlreadyInTargetCell() {
        assertNull(GridPathfinder.nextStep(OPEN_MAP, 2, 2, 2, 2));
    }
}
