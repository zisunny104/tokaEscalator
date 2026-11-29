package dev.toka.escalator;

/**
 * A straight 45 degree flight of stairs from the clicked start block to the clicked end block.
 *
 * @param dx    horizontal step of travel, -1, 0 or 1
 * @param rise  1 going up, -1 going down
 * @param dz    horizontal step of travel, -1, 0 or 1
 * @param steps number of stair blocks
 */
record Path(int x, int y, int z, int dx, int rise, int dz, int steps) {
    static final int MAX_STEPS = 128;

    /** @return null when the two blocks are not the ends of a straight 45 degree line */
    static Path between(int x1, int y1, int z1, int x2, int y2, int z2) {
        int x = x2 - x1, y = y2 - y1, z = z2 - z1;
        int length = Math.abs(x) + Math.abs(z);
        if ((x != 0 && z != 0) || length < 1 || length >= MAX_STEPS || Math.abs(y) != length) return null;
        return new Path(x1, y1, z1, Integer.signum(x), Integer.signum(y), Integer.signum(z), length + 1);
    }

    int stepX(int i) {
        return x + dx * i;
    }

    int stepY(int i) {
        return y + rise * i;
    }

    int stepZ(int i) {
        return z + dz * i;
    }

    Path reversed() {
        int last = steps - 1;
        return new Path(stepX(last), stepY(last), stepZ(last), -dx, -rise, -dz, steps);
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
        double aside = fromX * dz - fromZ * dx;
        if (Math.abs(aside) > 0.5 || along < -0.5 || along >= steps - 0.5) return null;
        // The walking line runs along the upper corners of the steps.
        double line = y + rise * along + 1;
        if (py < line - 1.1 || py > line + 0.6) return null;
        double climb = Math.max(-1.5 * speed, Math.min(1.5 * speed, line + rise * speed - py));
        return new double[]{dx * speed, climb, dz * speed};
    }
}
