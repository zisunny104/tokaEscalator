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

    /** Whether this stair climbs along the x axis. */
    static boolean alongX(Block stairs) {
        return (stairs.getDamage() & 0x02) == 0;
    }

    /** x, y, z of the first block that is not an upright stair facing uphill, or null when all are fine. */
    static int[] firstWrong(Level level, Path path) {
        BlockFace uphill = uphill(path);
        for (int i = 0; i < path.steps(); i++) {
            for (int w = 0; w < path.width(); w++) {
                int x = path.blockX(i, w), y = path.stepY(i), z = path.blockZ(i, w);
                Block block = level.getBlock(x, y, z);
                if (!(block instanceof BlockStairs stairs) || (stairs.getDamage() & 0x04) != 0 || DIRECTIONS[stairs.getDamage() & 0x03] != uphill)
                    return new int[]{x, y, z};
            }
        }
        return null;
    }

    static BlockFace uphill(Path path) {
        int x = path.dx() * path.rise(), z = path.dz() * path.rise();
        return x > 0 ? BlockFace.EAST : x < 0 ? BlockFace.WEST : z > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    static boolean loaded(Level level, Path path) {
        for (int i = 0; i < path.steps(); i++)
            for (int w = 0; w < path.width(); w++)
                if (!level.isChunkLoaded(path.blockX(i, w) >> 4, path.blockZ(i, w) >> 4)) return false;
        return true;
    }
}
