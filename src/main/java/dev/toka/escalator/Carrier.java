package dev.toka.escalator;

import cn.nukkit.AdventureSettings;
import cn.nukkit.Player;
import cn.nukkit.entity.Entity;
import cn.nukkit.entity.EntityLiving;
import cn.nukkit.entity.item.EntityItem;
import cn.nukkit.level.Level;
import cn.nukkit.math.SimpleAxisAlignedBB;
import cn.nukkit.math.Vector3;

import java.util.HashMap;
import java.util.Map;

/** Moves whatever stands on an escalator, every tick. */
final class Carrier {
    private final Main plugin;
    /** Whether each escalator's stairs are complete, looked up once a second. */
    private final Map<Escalators.Escalator, Boolean> intact = new HashMap<>();
    private int tick;

    Carrier(Main plugin) {
        this.plugin = plugin;
    }

    void forget() {
        intact.clear();
    }

    void tick() {
        if (++tick % 20 == 0) intact.clear();
        for (var escalator : plugin.escalators().all().values()) {
            Level level = plugin.getServer().getLevelByName(escalator.world());
            Path path = escalator.path();
            if (level == null || level.getPlayers().isEmpty() || !Stairs.loaded(level, path)) continue;
            if (!intact.computeIfAbsent(escalator, e -> Stairs.firstWrong(level, path) == null)) continue;
            double speed = (escalator.speed() > 0 ? escalator.speed() : plugin.defaultSpeed()) / 20;
            int last = path.steps() - 1, side = path.width() - 1;
            int farX = path.blockX(last, side), farZ = path.blockZ(last, side);
            var box = new SimpleAxisAlignedBB(
                    Math.min(path.x(), farX), Math.min(path.y(), path.stepY(last)), Math.min(path.z(), farZ),
                    Math.max(path.x(), farX) + 1, Math.max(path.y(), path.stepY(last)) + 2, Math.max(path.z(), farZ) + 1);
            for (Entity entity : level.getNearbyEntities(box)) {
                if (!carries(entity)) continue;
                double[] motion = path.motion(entity.x, entity.y, entity.z, speed);
                if (motion == null) continue;
                entity.setMotion(new Vector3(motion[0], motion[1], motion[2]));
                entity.resetFallDistance();
                if (entity instanceof Player player) player.resetInAirTicks();
            }
        }
    }

    private static boolean carries(Entity entity) {
        if (entity.riding != null || entity.isImmobile()) return false;
        if (entity instanceof Player player) return player.spawned && !player.isSpectator() && !player.isSneaking()
                && !player.getAdventureSettings().get(AdventureSettings.Type.FLYING);
        return entity instanceof EntityLiving || entity instanceof EntityItem;
    }
}
