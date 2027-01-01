package com.litestrike.mobile;

/**
 * Grid DDA ray traversal. Visits only crossed map cells instead of sampling
 * the ray at tiny fixed intervals, reducing collision work per rendered column.
 */
public final class GridRaycaster {
    private GridRaycaster() {
        throw new AssertionError("No instances");
    }

    /**
     * Returns distance to the first solid cell, or maxDistance when none is hit.
     * Map rows use '1' for walls; cells outside the map are treated as solid.
     */
    public static float cast(String[] map, float startX, float startY,
                             float angle, float maxDistance) {
        if (map == null || map.length == 0 || map[0] == null || map[0].isEmpty()) {
            throw new IllegalArgumentException("Map must contain at least one non-empty row.");
        }
        if (!Float.isFinite(startX) || !Float.isFinite(startY)
                || !Float.isFinite(angle) || !Float.isFinite(maxDistance)
                || maxDistance <= 0f) {
            throw new IllegalArgumentException("Ray coordinates and distance must be finite.");
        }

        int mapY = (int) Math.floor(startY);
        int mapX = (int) Math.floor(startX);
        float directionX = (float) Math.cos(angle);
        float directionY = (float) Math.sin(angle);

        int stepX = directionX < 0f ? -1 : 1;
        int stepY = directionY < 0f ? -1 : 1;
        float deltaX = directionX == 0f ? Float.POSITIVE_INFINITY
                : Math.abs(1f / directionX);
        float deltaY = directionY == 0f ? Float.POSITIVE_INFINITY
                : Math.abs(1f / directionY);
        float sideX = directionX < 0f
                ? (startX - mapX) * deltaX : (mapX + 1f - startX) * deltaX;
        float sideY = directionY < 0f
                ? (startY - mapY) * deltaY : (mapY + 1f - startY) * deltaY;

        while (true) {
            float distance;
            if (sideX < sideY) {
                distance = sideX;
                sideX += deltaX;
                mapX += stepX;
            } else {
                distance = sideY;
                sideY += deltaY;
                mapY += stepY;
            }
            if (distance > maxDistance) return maxDistance;
            if (isWall(map, mapX, mapY)) return Math.max(0f, distance);
        }
    }

    private static boolean isWall(String[] map, int x, int y) {
        if (y < 0 || y >= map.length || map[y] == null
                || x < 0 || x >= map[y].length()) return true;
        return map[y].charAt(x) == '1';
    }
}
