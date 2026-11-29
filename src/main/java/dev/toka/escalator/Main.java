package dev.toka.escalator;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.EventPriority;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.plugin.PluginBase;
import dev.toka.i18n.Messages;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class Main extends PluginBase implements Listener {
    private static final String ADMIN = "tokaescalator.admin";

    /** A player who is clicking the two ends. */
    private static final class Pick {
        final String name;
        String world;
        int[] start;

        Pick(String name) {
            this.name = name;
        }
    }

    private final Map<UUID, Pick> picks = new HashMap<>();
    private Messages messages;
    private Escalators escalators;
    private Carrier carrier;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        messages = new Messages(getClass().getClassLoader(), getDataFolder().toPath(), getConfig().getString("language", "zh-TW"), getLogger()::warning);
        escalators = new Escalators(new File(getDataFolder(), "escalators.yml"));
        carrier = new Carrier(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().scheduleRepeatingTask(this, carrier::tick, 1);
        var completion = new Completion(this);
        completion.refresh();
        getServer().getScheduler().scheduleRepeatingTask(this, completion::refresh, 100);
    }

    Escalators escalators() {
        return escalators;
    }

    double defaultSpeed() {
        return Escalators.clampSpeed(getConfig().getDouble("speed", 3));
    }

    private void tell(CommandSender sender, String key, Object... args) {
        sender.sendMessage(messages.text(key, args));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(ADMIN)) {
            tell(sender, "cmd.noPermission");
            return true;
        }
        String action = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        try {
            switch (action) {
                case "help" -> messages.lines("help").forEach(sender::sendMessage);
                case "create" -> create(sender, args.length > 1 ? args[1] : randomName());
                case "cancel" -> {
                    if (sender instanceof Player player) picks.remove(player.getUniqueId());
                    tell(sender, "create.cancelled");
                }
                case "reverse" -> reverse(sender, args[1]);
                case "speed" -> speed(sender, args[1], args[2]);
                case "delete", "remove" -> delete(sender, args.length > 1 ? args[1] : null);
                case "list" -> list(sender);
                case "reload" -> {
                    reloadConfig();
                    messages.language(getConfig().getString("language", "zh-TW"));
                    messages.reload();
                    escalators.load();
                    carrier.forget();
                    tell(sender, "reloaded");
                }
                default -> tell(sender, "cmd.usage");
            }
        } catch (ArrayIndexOutOfBoundsException | NumberFormatException wrong) {
            tell(sender, "cmd.usage");
        }
        return true;
    }

    /** A short unused name for an escalator created without one. */
    private String randomName() {
        String name;
        do {
            name = String.format("e%04x", ThreadLocalRandom.current().nextInt(0x10000));
        } while (escalators.get(name) != null);
        return name;
    }

    private void create(CommandSender sender, String name) {
        if (!(sender instanceof Player player)) {
            tell(sender, "cmd.playerOnly");
        } else if (!Escalators.validName(name)) {
            tell(sender, "create.badName");
        } else if (escalators.get(name) != null) {
            tell(sender, "create.exists", name);
        } else {
            picks.put(player.getUniqueId(), new Pick(name));
            tell(sender, "create.start");
        }
    }

    private void reverse(CommandSender sender, String name) {
        var old = escalators.get(name);
        if (old == null) {
            tell(sender, "notFound", name);
            return;
        }
        escalators.put(name, new Escalators.Escalator(old.world(), old.path().reversed(), old.speed()));
        int rise = -old.path().rise();
        tell(sender, "reversed." + way(rise), name);
    }

    /** Without a name, deletes the escalator the player is standing on. */
    private void delete(CommandSender sender, String name) {
        if (name == null) {
            if (!(sender instanceof Player player)) {
                tell(sender, "cmd.usage");
                return;
            }
            var here = escalators.at(player.getLevel().getName(), player.x, player.y, player.z);
            if (here.size() != 1) {
                tell(sender, here.isEmpty() ? "delete.none" : "delete.many", String.join(", ", here));
                return;
            }
            name = here.get(0);
        }
        tell(sender, escalators.remove(name) ? "deleted" : "notFound", name);
    }

    private static String way(int rise) {
        return rise > 0 ? "up" : rise < 0 ? "down" : "flat";
    }

    private void speed(CommandSender sender, String name, String value) {
        var old = escalators.get(name);
        if (old == null) {
            tell(sender, "notFound", name);
            return;
        }
        double speed = 0;
        if (!value.equalsIgnoreCase("default")) {
            speed = Double.parseDouble(value);
            if (!(speed >= Escalators.MIN_SPEED && speed <= Escalators.MAX_SPEED)) {
                tell(sender, "speed.range", Escalators.MIN_SPEED, Escalators.MAX_SPEED);
                return;
            }
        }
        escalators.put(name, new Escalators.Escalator(old.world(), old.path(), speed));
        tell(sender, "speed.set", name, speed > 0 ? speed : defaultSpeed());
    }

    private void list(CommandSender sender) {
        if (escalators.all().isEmpty()) tell(sender, "list.none");
        escalators.all().forEach((name, e) -> {
            var level = getServer().getLevelByName(e.world());
            Path p = e.path();
            String state = level == null || !Stairs.loaded(level, p) ? "unloaded" : Stairs.firstWrong(level, p) == null ? "ok" : "broken";
            tell(sender, "list.line", name, e.world(), p.x(), p.y(), p.z(), messages.text(way(p.rise())),
                    p.steps(), p.width(), e.speed() > 0 ? e.speed() : defaultSpeed(), messages.text("state." + state));
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEvent event) {
        if (event.getAction() != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        Pick pick = picks.get(player.getUniqueId());
        if (pick == null) return;
        event.setCancelled(true);
        var block = event.getBlock();
        if (Stairs.isCarpet(block)) block = block.down();
        if (!Stairs.isFloor(block)) {
            tell(player, "create.notFloor");
            return;
        }
        int[] at = {block.getFloorX(), block.getFloorY(), block.getFloorZ()};
        String world = player.getLevel().getName();
        if (pick.start == null || !pick.world.equals(world)) {
            pick.start = at;
            pick.world = world;
            tell(player, "create.end");
            return;
        }
        // The client may send the same click twice.
        if (Arrays.equals(pick.start, at)) return;
        Path.Result result = Path.trace(Stairs.cells(player.getLevel()), pick.start, at);
        if (result == null) {
            tell(player, "create.badSize", Path.MAX_STEPS, Path.MAX_WIDTH);
            return;
        }
        if (result.ambiguous()) {
            tell(player, "create.ambiguous");
            return;
        }
        Path path = result.path();
        if (path == null) {
            int[] wrong = result.wrong();
            tell(player, "create.wrongStep", wrong[0], wrong[1], wrong[2]);
            return;
        }
        String other = escalators.overlapping(world, path);
        if (other != null) {
            tell(player, "create.overlap", other);
            return;
        }
        picks.remove(player.getUniqueId());
        if (escalators.get(pick.name) != null) {
            tell(player, "create.exists", pick.name);
            return;
        }
        escalators.put(pick.name, new Escalators.Escalator(world, path, 0));
        tell(player, "create.done." + way(path.rise()), pick.name, path.steps(), path.width());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        picks.remove(event.getPlayer().getUniqueId());
    }
}
