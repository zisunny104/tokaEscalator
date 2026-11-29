package dev.toka.escalator;

import cn.nukkit.utils.Config;
import cn.nukkit.utils.ConfigSection;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** The escalators, kept in escalators.yml. */
final class Escalators {
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N}_-]{1,24}");
    static final double MIN_SPEED = 0.5, MAX_SPEED = 6;

    /** @param speed blocks per second, 0 for the configured default */
    record Escalator(String world, Path path, double speed) {
    }

    private final File file;
    private final Map<String, Escalator> all = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    Escalators(File file) {
        this.file = file;
        load();
    }

    static boolean validName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    static double clampSpeed(double speed) {
        return Math.max(MIN_SPEED, Math.min(MAX_SPEED, speed));
    }

    void load() {
        all.clear();
        if (!file.exists()) return;
        Config config = new Config(file, Config.YAML);
        for (String name : config.getKeys(false)) {
            ConfigSection one = config.getSection(name);
            List<Integer> a = one.getIntegerList("start"), b = one.getIntegerList("end");
            if (!validName(name) || a.size() != 3 || b.size() != 3) continue;
            // Files from before wide escalators have no axis; their two ends differ along one horizontal axis only.
            String axis = one.getString("axis", a.get(0).equals(b.get(0)) ? "z" : "x");
            Path path = Path.between(a.get(0), a.get(1), a.get(2), b.get(0), b.get(1), b.get(2), axis.equals("x"));
            double speed = one.getDouble("speed", 0);
            if (path != null) all.put(name, new Escalator(one.getString("world"), path, speed <= 0 ? 0 : clampSpeed(speed)));
        }
    }

    Map<String, Escalator> all() {
        return all;
    }

    Escalator get(String name) {
        return all.get(name);
    }

    /** The name of an escalator that already uses one of these steps, or null. */
    String overlapping(String world, Path path) {
        for (var entry : all.entrySet()) {
            if (!entry.getValue().world().equals(world)) continue;
            Path other = entry.getValue().path();
            for (int i = 0; i < path.steps(); i++)
                for (int w = 0; w < path.width(); w++)
                    for (int j = 0; j < other.steps(); j++)
                        for (int v = 0; v < other.width(); v++)
                            if (path.blockX(i, w) == other.blockX(j, v) && path.stepY(i) == other.stepY(j) && path.blockZ(i, w) == other.blockZ(j, v))
                                return entry.getKey();
        }
        return null;
    }

    void put(String name, Escalator escalator) {
        all.put(name, escalator);
        save();
    }

    boolean remove(String name) {
        if (all.remove(name) == null) return false;
        save();
        return true;
    }

    private void save() {
        Config config = new Config(file, Config.YAML);
        var data = new LinkedHashMap<String, Object>();
        all.forEach((name, e) -> {
            Path p = e.path();
            int last = p.steps() - 1, side = p.width() - 1;
            var one = new LinkedHashMap<String, Object>();
            one.put("world", e.world());
            one.put("start", List.of(p.x(), p.y(), p.z()));
            one.put("end", List.of(p.blockX(last, side), p.stepY(last), p.blockZ(last, side)));
            one.put("axis", p.alongX() ? "x" : "z");
            one.put("speed", e.speed());
            data.put(name, one);
        });
        config.setAll(data);
        config.save();
    }
}
