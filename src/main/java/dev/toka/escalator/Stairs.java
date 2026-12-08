package dev.toka.escalator;

import cn.nukkit.block.Block;
import cn.nukkit.block.BlockStairs;
import cn.nukkit.level.Level;
import cn.nukkit.math.AxisAlignedBB;
import cn.nukkit.math.BlockFace;

/** Reads the floor a player has built. Only the blocks underfoot count; rails and decoration are free. */
final class Stairs {
    /** The high side of a stair by meta bits 0-1. */
    private static final BlockFace[] DIRECTIONS = {BlockFace.EAST, BlockFace.WEST, BlockFace.SOUTH, BlockFace.NORTH};

    private Stairs() {
    }

    static Path.Cells cells(Level level) {
        return (x, y, z, upX, upZ) -> {
            Block block = level.getBlock(x, y, z);
            if (block instanceof BlockStairs) return stair(block.getDamage(), upX, upZ);
            double top = top(block);
            return near(top, 1) ? Path.FLAT : near(top, 0.5) ? Path.SLAB : Path.NONE;
        };
    }

    /** An upside-down stair has a level top, so it is flat floor whichever way it faces. */
    static char stair(int meta, int upX, int upZ) {
        if ((meta & 0x04) != 0) return Path.FLAT;
        BlockFace high = DIRECTIONS[meta & 0x03];
        return high.getXOffset() == upX && high.getZOffset() == upZ ? Path.STAIR : Path.NONE;
    }

    /** How far above its position the top of a block that can be stood on lies, 0 for none. */
    private static double top(Block block) {
        if (block.canPassThrough()) return 0;
        AxisAlignedBB box = block.getBoundingBox();
        return box == null ? 0 : box.getMaxY() - block.y;
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.01;
    }

    /** A stair, full block or slab. */
    static boolean isFloor(Block block) {
        return block instanceof BlockStairs || near(top(block), 1) || near(top(block), 0.5);
    }

    /** Carpet lies on the floor, so a click on it means the block below. */
    static boolean isCarpet(Block block) {
        double top = top(block);
        return top > 0 && top < 0.1;
    }

    /** x, y, z of the first block that no longer fits, or null when all are fine. */
    static int[] firstWrong(Level level, Path path) {
        Path.Cells cells = cells(level);
        for (int i = 0; i < path.steps(); i++) {
            int y = path.blockY(i);
            for (int w = 0; w < path.width(); w++) {
                int x = path.blockX(i, w), z = path.blockZ(i, w);
                if (cells.at(x, y, z, path.dx(), path.dz()) != Path.found(path.shape().charAt(i))) return new int[]{x, y, z};
            }
        }
        return null;
    }

    static boolean loaded(Level level, Path path) {
        for (int i = 0; i < path.steps(); i++)
            for (int w = 0; w < path.width(); w++)
                if (!level.isChunkLoaded(path.blockX(i, w) >> 4, path.blockZ(i, w) >> 4)) return false;
        return true;
    }
}
