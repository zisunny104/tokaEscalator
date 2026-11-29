package dev.toka.escalator;

import cn.nukkit.block.Block;
import cn.nukkit.block.BlockStairs;
import cn.nukkit.level.Level;
import cn.nukkit.math.BlockFace;

/** Checks the stairs a player has built. Only the blocks underfoot count; rails and decoration are free. */
final class Stairs {
    /** The high side of a stair by meta bits 0-1. */
    private static final BlockFace[] DIRECTIONS = {BlockFace.EAST, BlockFace.WEST, BlockFace.SOUTH, BlockFace.NORTH};

    private Stairs() {
    }

    /** The first step that is not an upright stair block facing uphill, or -1 when all are fine. */
    static int firstWrong(Level level, Path path) {
        BlockFace uphill = uphill(path);
        for (int i = 0; i < path.steps(); i++) {
            Block block = level.getBlock(path.stepX(i), path.stepY(i), path.stepZ(i));
            if (!(block instanceof BlockStairs stairs) || (stairs.getDamage() & 0x04) != 0 || DIRECTIONS[stairs.getDamage() & 0x03] != uphill) return i;
        }
        return -1;
    }

    static BlockFace uphill(Path path) {
        int x = path.dx() * path.rise(), z = path.dz() * path.rise();
        return x > 0 ? BlockFace.EAST : x < 0 ? BlockFace.WEST : z > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    static boolean loaded(Level level, Path path) {
        for (int i = 0; i < path.steps(); i++)
            if (!level.isChunkLoaded(path.stepX(i) >> 4, path.stepZ(i) >> 4)) return false;
        return true;
    }
}
