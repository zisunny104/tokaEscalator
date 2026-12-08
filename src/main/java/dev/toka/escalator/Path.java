package dev.toka.escalator;

/**
 * A straight escalator of stairs and flat floor. It is kept from its lower end upwards, whichever way it carries.
 *
 * @param x      block of the corner at the lower end
 * @param dx     horizontal step away from the lower end, -1, 0 or 1
 * @param dz     horizontal step away from the lower end, -1, 0 or 1
 * @param across how far the other side lies from the corner, 0 for one block wide
 * @param shape  one letter per column from the lower end: S stairs, F full block, L bottom slab, U bottom slab one block up
 * @param down   whether it carries towards the lower end
 */
record Path(int x, int y, int z, int dx, int dz, int across, String shape, boolean down) {
    static final int MAX_STEPS = 128, MAX_WIDTH = 5;
    /** How far above the corners of the stairs feet are held on the way up, and how fast they are drawn there. */
    private static final double LIFT = 0.25, PULL = 0.4;
    static final char STAIR = 'S', FLAT = 'F', SLAB = 'L', SLAB_UP = 'U', NONE = 0;

    /** What the world has at a block. */
    interface Cells {
        /** STAIR for an upright stair climbing towards (upX, upZ), FLAT for a full block, top slab or upside-down stair, SLAB for a bottom slab, otherwise NONE. */
        char at(int x, int y, int z, int upX, int upZ);
    }

    /**
     * @param path      the escalator, or null
     * @param wrong     the first block that does not fit, when there is no path
     * @param ambiguous a square of floor, which can run either way
     */
    record Result(Path path, int[] wrong, boolean ambiguous) {
    }

    /** Follows what was built between two opposite corners, clicked in the order of travel. Null when the size is not accepted. */
    static Result trace(Cells cells, int[] start, int[] end) {
        boolean down = end[1] < start[1];
        int[] low = down ? end : start, high = down ? start : end;
        Result alongX = follow(cells, low, high, true, down), alongZ = follow(cells, low, high, false, down);
        if (alongX == null || alongZ == null) return alongX != null ? alongX : alongZ;
        if (alongX.path() == null) return alongZ.path() != null ? alongZ : longer(alongX, alongZ, low, high);
        if (alongZ.path() == null) return alongX;
        if (alongX.path().steps() == alongZ.path().steps()) return new Result(null, null, true);
        return alongX.path().steps() > alongZ.path().steps() ? alongX : alongZ;
    }

    private static Result longer(Result alongX, Result alongZ, int[] low, int[] high) {
        return Math.abs(high[0] - low[0]) >= Math.abs(high[2] - low[2]) ? alongX : alongZ;
    }

    private static Result follow(Cells cells, int[] low, int[] high, boolean alongX, boolean down) {
        int run = alongX ? high[0] - low[0] : high[2] - low[2], across = alongX ? high[2] - low[2] : high[0] - low[0];
        int length = Math.abs(run);
        if (length < 1 || length >= MAX_STEPS || Math.abs(across) >= MAX_WIDTH || high[1] - low[1] > length + 1) return null;
        int dx = alongX ? Integer.signum(run) : 0, dz = alongX ? 0 : Integer.signum(run);
        StringBuilder shape = new StringBuilder();
        int height = low[1], base = low[1];
        for (int i = 0; i <= length; i++) {
            int bx = low[0] + dx * i, bz = low[2] + dz * i;
            char kind;
            if (i > 0 && cells.at(bx, height + 1, bz, dx, dz) == STAIR) {
                kind = STAIR;
                height++;
            } else if (i > 0 && cells.at(bx, height + 1, bz, dx, dz) == SLAB) {
                kind = SLAB_UP;
            } else {
                kind = cells.at(bx, height, bz, dx, dz);
                // Past the first column a stair has to be one higher than the one before it.
                if (kind == NONE || (i > 0 && kind == STAIR)) return new Result(null, new int[]{bx, height, bz}, false);
                // A bottom slab at the lower end is level with the first stair, not one below it.
                if (i == 0 && kind == SLAB) {
                    kind = SLAB_UP;
                    height--;
                    base--;
                }
            }
            for (int w = 1; w <= Math.abs(across); w++) {
                int sx = bx + (alongX ? 0 : Integer.signum(across) * w), sz = bz + (alongX ? Integer.signum(across) * w : 0);
                int sy = kind == SLAB_UP ? height + 1 : height;
                if (cells.at(sx, sy, sz, dx, dz) != found(kind)) return new Result(null, new int[]{sx, sy, sz}, false);
            }
            shape.append(kind);
        }
        if ((shape.charAt(length) == SLAB_UP ? height + 1 : height) != high[1]) return new Result(null, high.clone(), false);
        return new Result(new Path(low[0], base, low[2], dx, dz, across, shape.toString(), down), null, false);
    }

    /** What Cells reports for a column of this letter. */
    static char found(char letter) {
        return letter == SLAB_UP ? SLAB : letter;
    }

    /** The height of the block of column i, which for a raised slab is one above the column. */
    int blockY(int i) {
        return shape.charAt(i) == SLAB_UP ? columnY(i) + 1 : columnY(i);
    }

    boolean alongX() {
        return dx != 0;
    }

    int width() {
        return Math.abs(across) + 1;
    }

    int steps() {
        return shape.length();
    }

    /** 1 carrying up, -1 carrying down, 0 for a flat walkway. */
    int rise() {
        return columnY(steps() - 1) == y ? 0 : down ? -1 : 1;
    }

    /** x of a block: column i from the lower end, lane w from the corner. */
    int blockX(int i, int w) {
        return x + dx * i + (alongX() ? 0 : Integer.signum(across) * w);
    }

    int blockZ(int i, int w) {
        return z + dz * i + (alongX() ? Integer.signum(across) * w : 0);
    }

    int columnY(int i) {
        int height = y;
        for (int c = 1; c <= i; c++) if (shape.charAt(c) == STAIR) height++;
        return height;
    }

    Path reversed() {
        return new Path(x, y, z, dx, dz, across, shape, !down);
    }

    /**
     * The motion per tick of something whose feet are at the given position, or null when it is not on the escalator.
     * Whatever lies beyond the two ends is left alone.
     *
     * @param speed blocks per tick along the horizontal
     * @return x, y, z
     */
    double[] motion(double px, double py, double pz, double speed) {
        double fromX = px - (x + 0.5), fromZ = pz - (z + 0.5);
        double along = fromX * dx + fromZ * dz;
        double aside = alongX() ? fromZ : fromX;
        if (aside < Math.min(0, across) - 0.5 || aside > Math.max(0, across) + 0.5 || along < -0.5 || along >= steps() - 0.5) return null;
        double line = line(along);
        if (py < line - 1.1 || py > line + 0.6) return null;
        int way = down ? -1 : 1;
        double climb;
        if (!down) {
            // Going up, feet that only touch the corners catch on the next stair whenever they lag: keep a steady climb
            // and hold them a little above, but never past the floor at the top.
            int last = steps() - 1;
            char end = shape.charAt(last);
            double top = columnY(last) + (end == SLAB ? 0.5 : end == SLAB_UP ? 1.5 : 1);
            double now = Math.min(top, line(along)), rising = Math.min(top, line(along + speed)) - now;
            double target = rising > 0 ? Math.min(top + 0.05, now + LIFT) : now;
            climb = Math.max(-1.5 * speed, Math.min(2.5 * speed, rising + PULL * (target - py)));
        } else {
            climb = Math.max(-1.5 * speed, Math.min(1.5 * speed, line(along + way * speed) - py));
        }
        return new double[]{way * dx * speed, climb, way * dz * speed};
    }

    /** The height feet are steered along: the upper corners of stairs, the top of flat floor. */
    private double line(double along) {
        int column = Math.max(0, Math.min(steps() - 1, (int) Math.floor(along + 0.5)));
        int height = columnY(column);
        switch (shape.charAt(column)) {
            case FLAT: return height + 1;
            case SLAB: return height + 0.5;
            case SLAB_UP: return height + 1.5;
            default:
        }
        double line = height + (along - column) + 1;
        boolean flatAbove = column + 1 < steps() && (shape.charAt(column + 1) == FLAT || shape.charAt(column + 1) == SLAB);
        return flatAbove ? Math.min(line, height + 1) : line;
    }
}
