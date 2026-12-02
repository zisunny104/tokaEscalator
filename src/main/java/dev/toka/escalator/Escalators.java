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
    record Escalator(String world, Path path, double speed, List<Light> lights) {
        Escalator(String world, Path path, double speed) {
            this(world, path, speed, List.of());
        }

        Escalator withPath(Path other) {
            return new Escalator(world, other, speed, lights);
        }

        Escalator withSpeed(double other) {
            return new Escalator(world, path, other, lights);
        }

        Escalator withLights(List<Light> other) {
            return new Escalator(world, path, speed, List.copyOf(other));
        }
    }

    /** A direction indicator block beside the lower end or the upper end. */
    record Light(int x, int y, int z, boolean top) {
        static Light parse(String text) {
            String[] part = text.split(",");
            try {
                return part.length == 4 ? new Light(Integer.parseInt(part[0].trim()), Integer.parseInt(part[1].trim()),
                        Integer.parseInt(part[2].trim()), part[3].trim().equals("top")) : null;
            } catch (NumberFormatException wrong) {
                return null;
            }
        }

        @Override
        public String toString() {
            return x + "," + y + "," + z + "," + (top ? "top" : "bottom");
        }
    }

    private final File file;

    /** The file's modification time as this object last read or wrote it; a hand edit makes it differ. */
    private long stamp;

    boolean changedOnDisk() {
        return file.exists() && file.lastModified() != stamp;
    }

    private void touched() {
        stamp = file.exists() ? file.lastModified() : 0;
    }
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
        touched();
        if (!file.exists()) return;
        Config config = new Config(file, Config.YAML);
        for (String name : config.getKeys(false)) {
            ConfigSection one = config.getSection(name);
            List<Integer> a = one.getIntegerList("start"), b = one.getIntegerList("end");
            if (!validName(name) || a.size() != 3 || b.size() != 3) continue;
            Path path;
            String shape = one.getString("shape", "");
            if (shape.isEmpty()) {
                // Files from before flat floor hold the two ends in the order of travel, with stairs all the way.
                boolean down = b.get(1) < a.get(1);
                List<Integer> low = down ? b : a, high = down ? a : b;
                String axis = one.getString("axis", a.get(0).equals(b.get(0)) ? "z" : "x");
                path = path(low, high, axis.equals("x"), Path.STAIR + "", down);
            } else {
                path = path(a, b, one.getString("axis").equals("x"), shape, one.getBoolean("down"));
            }
            double speed = one.getDouble("speed", 0);
            var lights = one.getStringList("lights").stream().map(Light::parse).filter(java.util.Objects::nonNull).toList();
            if (path != null) all.put(name, new Escalator(one.getString("world"), path, speed <= 0 ? 0 : clampSpeed(speed), lights));
        }
    }

    /** From the corners at the lower and upper end. A one-letter shape is repeated for the whole length. */
    private static Path path(List<Integer> low, List<Integer> high, boolean alongX, String shape, boolean down) {
        int run = high.get(alongX ? 0 : 2) - low.get(alongX ? 0 : 2), across = high.get(alongX ? 2 : 0) - low.get(alongX ? 2 : 0);
        int steps = Math.abs(run) + 1;
        if (shape.length() == 1) shape = shape.repeat(steps);
        if (steps < 2 || steps > Path.MAX_STEPS || shape.length() != steps || Math.abs(across) >= Path.MAX_WIDTH) return null;
        return new Path(low.get(0), low.get(1), low.get(2), alongX ? Integer.signum(run) : 0, alongX ? 0 : Integer.signum(run), across, shape, down);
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
                            if (path.blockX(i, w) == other.blockX(j, v) && path.blockY(i) == other.blockY(j) && path.blockZ(i, w) == other.blockZ(j, v))
                                return entry.getKey();
        }
        return null;
    }

    /** The names of the escalators someone with feet here is standing on. */
    List<String> at(String world, double x, double y, double z) {
        return all.entrySet().stream()
                .filter(e -> e.getValue().world().equals(world) && e.getValue().path().motion(x, y, z, 0.1) != null)
                .map(Map.Entry::getKey).toList();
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
            one.put("end", List.of(p.blockX(last, side), p.blockY(last), p.blockZ(last, side)));
            one.put("axis", p.alongX() ? "x" : "z");
            one.put("shape", p.shape());
            one.put("down", p.down());
            one.put("speed", e.speed());
            if (!e.lights().isEmpty()) one.put("lights", e.lights().stream().map(Light::toString).toList());
            data.put(name, one);
        });
        config.setAll(data);
        config.save();
        touched();
    }
}
