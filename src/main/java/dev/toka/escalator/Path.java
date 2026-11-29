package dev.toka.escalator;

/**
 * A straight 45 degree flight of stairs between two opposite corners: the clicked start and end blocks.
 *
 * @param dx    horizontal step of travel, -1, 0 or 1
 * @param rise  1 going up, -1 going down
 * @param dz    horizontal step of travel, -1, 0 or 1
 * @param steps number of stair blocks along the travel direction
 * @param across how far the end corner lies to the side of the start corner, 0 for one block wide
 */
record Path(int x, int y, int z, int dx, int rise, int dz, int steps, int across) {
    static final int MAX_STEPS = 128, MAX_WIDTH = 5;

    /**
     * @param alongX whether the stairs run along the x axis, as the facing of the start stair tells
     * @return null when the two blocks are not corners of a 45 degree flight of an accepted size
     */
    static Path between(int x1, int y1, int z1, int x2, int y2, int z2, boolean alongX) {
        int x = x2 - x1, y = y2 - y1, z = z2 - z1;
        int run = alongX ? x : z, side = alongX ? z : x;
        int length = Math.abs(run);
        if (length < 1 || length >= MAX_STEPS || Math.abs(y) != length || Math.abs(side) >= MAX_WIDTH) return null;
        return new Path(x1, y1, z1, alongX ? Integer.signum(x) : 0, Integer.signum(y), alongX ? 0 : Integer.signum(z), length + 1, side);
    }

    boolean alongX() {
        return dx != 0;
    }

    int width() {
        return Math.abs(across) + 1;
    }

    /** x of a block: step i along the travel, lane w counted from the start side. */
    int blockX(int i, int w) {
        return x + dx * i + (alongX() ? 0 : Integer.signum(across) * w);
    }

    int blockZ(int i, int w) {
        return z + dz * i + (alongX() ? Integer.signum(across) * w : 0);
    }

    int stepY(int i) {
        return y + rise * i;
    }

    Path reversed() {
        int last = steps - 1;
        int side = width() - 1;
        return new Path(blockX(last, side), stepY(last), blockZ(last, side), -dx, -rise, -dz, steps, -across);
    }

    /**
     * The motion per tick of something whose feet are at the given position, or null when it is not on the stairs.
     * The platforms at both ends are left alone.
     *
     * @param speed blocks per tick along the horizontal
     * @return x, y, z
     */
    double[] motion(double px, double py, double pz, double speed) {
        double fromX = px - (x + 0.5), fromZ = pz - (z + 0.5);
        double along = fromX * dx + fromZ * dz;
        double aside = alongX() ? fromZ : fromX;
        if (aside < Math.min(0, across) - 0.5 || aside > Math.max(0, across) + 0.5 || along < -0.5 || along >= steps - 0.5) return null;
        // The walking line runs along the upper corners of the steps.
        double line = y + rise * along + 1;
        if (py < line - 1.1 || py > line + 0.6) return null;
        double climb = Math.max(-1.5 * speed, Math.min(1.5 * speed, line + rise * speed - py));
        return new double[]{dx * speed, climb, dz * speed};
    }
}
