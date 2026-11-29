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
            if (block instanceof BlockStairs) {
                BlockFace high = DIRECTIONS[block.getDamage() & 0x03];
                boolean fits = (block.getDamage() & 0x04) == 0 && high.getXOffset() == upX && high.getZOffset() == upZ;
                return fits ? Path.STAIR : Path.NONE;
            }
            return isFloor(block) ? Path.FLAT : Path.NONE;
        };
    }

    /** A block whose top is exactly one above its position; stairs are handled apart. */
    static boolean isFloor(Block block) {
        if (block.canPassThrough()) return false;
        AxisAlignedBB box = block.getBoundingBox();
        return box != null && Math.abs(box.getMaxY() - (block.y + 1)) < 0.01;
    }

    /** x, y, z of the first block that no longer fits, or null when all are fine. */
    static int[] firstWrong(Level level, Path path) {
        Path.Cells cells = cells(level);
        for (int i = 0; i < path.steps(); i++) {
            int y = path.columnY(i);
            for (int w = 0; w < path.width(); w++) {
                int x = path.blockX(i, w), z = path.blockZ(i, w);
                if (cells.at(x, y, z, path.dx(), path.dz()) != path.shape().charAt(i)) return new int[]{x, y, z};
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
