package dev.toka.escalator;

import cn.nukkit.block.Block;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;

/** Direction indicator blocks: the entrance end shows one block, the exit end the other. */
final class Lights {
    static final String ENTER = "35:5", EXIT = "35:14";
    static final int MAX = 8;

    private Lights() {
    }

    /** Reads "id" or "id:meta"; null when it is not a block. */
    static int[] parse(String spec) {
        try {
            String[] part = spec.trim().split(":");
            int id = Integer.parseInt(part[0].trim()), meta = part.length > 1 ? Integer.parseInt(part[1].trim()) : 0;
            return id > 0 && id < 1000 && part.length <= 2 ? new int[]{id, meta} : null;
        } catch (NumberFormatException wrong) {
            return null;
        }
    }

    /** Whether the end this light is at is where people step on. */
    static boolean entrance(Escalators.Escalator escalator, Escalators.Light light) {
        return light.top() == escalator.path().down();
    }

    /** Sets every light block of the escalator that is loaded and not already right. */
    static void apply(Level level, Escalators.Escalator escalator, String enter, String exit) {
        if (level == null) return;
        int[] on = parse(enter) != null ? parse(enter) : parse(ENTER), off = parse(exit) != null ? parse(exit) : parse(EXIT);
        for (var light : escalator.lights()) {
            if (!level.isChunkLoaded(light.x() >> 4, light.z() >> 4)) continue;
            int[] want = entrance(escalator, light) ? on : off;
            Block now = level.getBlock(light.x(), light.y(), light.z());
            if (now.getId() == want[0] && now.getDamage() == want[1]) continue;
            level.setBlock(new Vector3(light.x(), light.y(), light.z()), Block.get(want[0], want[1]), true, false);
        }
    }
}
