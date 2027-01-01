package com.litestrike.mobile;

/**
 * Finds the first grid cell on a shortest four-direction route through a map.
 * A null result means the start/target is invalid, blocked, or unreachable.
 */
public final class GridPathfinder {
    private GridPathfinder() {
        throw new AssertionError("No instances");
    }

    /**
     * Returns the next [x, y] cell from start toward target, or null when no
     * route exists. The map uses '1' for walls and treats missing cells as walls.
     */
    public static int[] nextStep(String[] map, int startX, int startY,
                                 int targetX, int targetY) {
        if (!isOpen(map, startX, startY) || !isOpen(map, targetX, targetY)) {
            return null;
        }
        if (startX == targetX && startY == targetY) return null;

        int width = 0;
        for (String row : map) {
            if (row != null) width = Math.max(width, row.length());
        }
        if (width == 0) return null;

        int height = map.length;
        int[][] previousX = new int[height][width];
        int[][] previousY = new int[height][width];
        boolean[][] visited = new boolean[height][width];
        int capacity = height * width;
        int[] queueX = new int[capacity];
        int[] queueY = new int[capacity];
        int head = 0;
        int tail = 0;

        queueX[tail] = startX;
        queueY[tail++] = startY;
        visited[startY][startX] = true;

        final int[] dx = {0, 1, 0, -1};
        final int[] dy = {-1, 0, 1, 0};

        while (head < tail) {
            int x = queueX[head];
            int y = queueY[head++];
            for (int direction = 0; direction < 4; direction++) {
                int nextX = x + dx[direction];
                int nextY = y + dy[direction];
                if (!isOpen(map, nextX, nextY) || visited[nextY][nextX]) continue;

                visited[nextY][nextX] = true;
                previousX[nextY][nextX] = x;
                previousY[nextY][nextX] = y;

                if (nextX == targetX && nextY == targetY) {
                    int pathX = targetX;
                    int pathY = targetY;
                    while (previousX[pathY][pathX] != startX
                            || previousY[pathY][pathX] != startY) {
                        int parentX = previousX[pathY][pathX];
                        int parentY = previousY[pathY][pathX];
                        pathX = parentX;
                        pathY = parentY;
                    }
                    return new int[]{pathX, pathY};
                }

                queueX[tail] = nextX;
                queueY[tail++] = nextY;
            }
        }
        return null;
    }

    private static boolean isOpen(String[] map, int x, int y) {
        return map != null && y >= 0 && y < map.length && map[y] != null
                && x >= 0 && x < map[y].length() && map[y].charAt(x) != '1';
    }
}
