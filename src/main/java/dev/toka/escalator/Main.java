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

    /** A player who is about to click a block to add or remove a light. */
    private record LightPick(String name, boolean top, boolean remove) {
    }

    private final Map<UUID, Pick> picks = new HashMap<>();
    private final Map<UUID, LightPick> lightPicks = new HashMap<>();
    private final Map<UUID, Long> lastLightClick = new HashMap<>();
    private Messages messages;
    private Escalators escalators;
    private Carrier carrier;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        messages = new Messages(getClass().getClassLoader(), getDataFolder().toPath(), getConfig().getString("language", "zh-TW"), getLogger()::warning);
        registerCommand("escalator", null, messages.text("registration.escalator.description"), messages.text("registration.escalator.usage"), "esc");
        escalators = new Escalators(new File(getDataFolder(), "escalators.yml"));
        carrier = new Carrier(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().scheduleRepeatingTask(this, carrier::tick, 1);
        var completion = new Completion(this);
        completion.refresh();
        getServer().getScheduler().scheduleRepeatingTask(this, completion::refresh, 100);
        // A hand edit of escalators.yml is picked up without /escalator reload.
        getServer().getScheduler().scheduleRepeatingTask(this, () -> {
            if (escalators.changedOnDisk()) {
                escalators.load();
                carrier.forget();
                lights();
                writeStatus();
                getLogger().info("§bescalators.yml §a已重新讀取，共 §a" + escalators.all().size() + " §b座");
            }
        }, 100);
    }

    Escalators escalators() {
        return escalators;
    }

    /** The text told to someone stepping on, from config.yml. */
    String announcement(String way) {
        String fallback = switch (way) {
            case "up" -> "§e手扶梯上行，請緊握扶手，站穩踏階。";
            case "down" -> "§e手扶梯下行，請緊握扶手，站穩踏階。";
            default -> "§e電動步道，請緊握扶手，站穩踏階。";
        };
        return getConfig().getString("announce." + way, fallback);
    }

    /** Sets the indicator blocks of every escalator to match its direction. */
    void lights() {
        escalators.all().values().forEach(this::lights);
    }

    void lights(Escalators.Escalator escalator) {
        if (escalator.lights().isEmpty()) return;
        Lights.apply(getServer().getLevelByName(escalator.world()), escalator,
                getConfig().getString("light.enter", Lights.ENTER), getConfig().getString("light.exit", Lights.EXIT));
    }

    double defaultSpeed() {
        return Escalators.clampSpeed(getConfig().getDouble("speed", 3));
    }

    /** Read-only state for the administrator: plugins/tokaEscalator/status.json. */
    void writeStatus() {
        var json = new java.util.LinkedHashMap<String, Object>();
        json.put("version", getDescription().getVersion());
        json.put("time", java.time.Instant.now().toString());
        json.put("escalators", escalators.all().size());
        json.put("names", new java.util.ArrayList<>(escalators.all().keySet()));
        try {
            java.nio.file.Files.writeString(new File(getDataFolder(), "status.json").toPath(),
                    new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(json), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException | RuntimeException failed) {
            getLogger().warning("status.json: " + failed.getMessage());
        }
    }

    private void tell(CommandSender sender, String key, Object... args) {
        sender.sendMessage(messages.text("prefix") + messages.text(key, args));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(ADMIN)) {
            tell(sender, "cmd.noPermission");
            return true;
        }
        if (args.length == 0) {
            tell(sender,"entry.description");
            tell(sender,"entry.help");
            return true;
        }
        String action = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        try {
            switch (action) {
                case "help" -> {
                    if(args.length>2){tell(sender,"entry.help");return true;}
                    var lines=new java.util.ArrayList<>(messages.lines("help"));
                    if(!lines.isEmpty())sender.sendMessage(lines.removeFirst());
                    var page=dev.toka.i18n.Pager.of(lines,6,dev.toka.i18n.Pager.parse(args.length>1?args[1]:null,1));
                    page.lines().forEach(sender::sendMessage);
                    tell(sender,"entry.page",page.page(),page.pages());
                }
                case "create" -> create(sender, args.length > 1 ? args[1] : randomName());
                case "cancel" -> {
                    if (sender instanceof Player player) {
                        picks.remove(player.getUniqueId());
                        lightPicks.remove(player.getUniqueId());
                    }
                    tell(sender, "create.cancelled");
                }
                case "reverse" -> reverse(sender, args[1]);
                case "speed" -> speed(sender, args[1], args[2]);
                case "delete", "remove" -> delete(sender, args.length > 1 ? args[1] : null);
                case "list" -> list(sender);
                case "status" -> status(sender);
                case "light" -> light(sender, args);
                case "reload" -> {
                    reloadConfig();
                    messages.language(getConfig().getString("language", "zh-TW"));
                    messages.reload();
                    escalators.load();
                    carrier.forget();
                    lights();
                    writeStatus();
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
        var reversed = old.withPath(old.path().reversed());
        escalators.put(name, reversed);
        lights(reversed);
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

    static String way(int rise) {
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
        escalators.put(name, old.withSpeed(speed));
        tell(sender, "speed.set", name, speed > 0 ? speed : defaultSpeed());
    }

    /** "ok", "broken" or "unloaded", and the first block that no longer fits. */
    private record Health(String state, int[] wrong) {
    }

    private Health health(Escalators.Escalator e) {
        var level = getServer().getLevelByName(e.world());
        if (level == null || !Stairs.loaded(level, e.path())) return new Health("unloaded", null);
        int[] wrong = Stairs.firstWrong(level, e.path());
        return new Health(wrong == null ? "ok" : "broken", wrong);
    }

    private void status(CommandSender sender) {
        writeStatus();
        int ok = 0, broken = 0, unloaded = 0, lights = 0;
        var problems = new java.util.ArrayList<String>();
        for (var entry : escalators.all().entrySet()) {
            Health h = health(entry.getValue());
            lights += entry.getValue().lights().size();
            switch (h.state()) {
                case "ok" -> ok++;
                case "unloaded" -> unloaded++;
                default -> {
                    broken++;
                    problems.add(messages.text("prefix") + messages.text("status.problem", entry.getKey(), h.wrong()[0], h.wrong()[1], h.wrong()[2]));
                }
            }
        }
        tell(sender, "status.line", escalators.all().size(), ok, broken, unloaded, lights, String.format(Locale.ROOT, "%.1f", defaultSpeed()));
        problems.forEach(sender::sendMessage);
    }

    /** /escalator light <name> add <bottom|top> | remove | clear */
    private void light(CommandSender sender, String[] args) {
        var escalator = escalators.get(args[1]);
        if (escalator == null) {
            tell(sender, "notFound", args[1]);
            return;
        }
        String name = args[1], action = args[2].toLowerCase(Locale.ROOT);
        switch (action) {
            case "clear" -> {
                escalators.put(name, escalator.withLights(java.util.List.of()));
                tell(sender, "light.cleared", name);
            }
            case "add", "remove" -> {
                if (!(sender instanceof Player player)) {
                    tell(sender, "cmd.playerOnly");
                    return;
                }
                boolean remove = action.equals("remove");
                String end = remove ? "bottom" : args[3].toLowerCase(Locale.ROOT);
                if (!end.equals("bottom") && !end.equals("top")) {
                    tell(sender, "cmd.usage");
                    return;
                }
                if (!remove && escalator.lights().size() >= Lights.MAX) {
                    tell(sender, "light.full", Lights.MAX);
                    return;
                }
                picks.remove(player.getUniqueId());
                lightPicks.put(player.getUniqueId(), new LightPick(name, end.equals("top"), remove));
                tell(sender, remove ? "light.pickRemove" : "light.pickAdd", name, messages.text("end." + end));
            }
            default -> tell(sender, "cmd.usage");
        }
    }

    /** Handles the click that adds or removes a light. */
    private void lightClick(Player player, LightPick pick, cn.nukkit.block.Block block) {
        // The client may send the same click twice.
        long now = System.currentTimeMillis();
        Long before = lastLightClick.put(player.getUniqueId(), now);
        if (before != null && now - before < 300) return;
        var escalator = escalators.get(pick.name());
        lightPicks.remove(player.getUniqueId());
        if (escalator == null) {
            tell(player, "notFound", pick.name());
            return;
        }
        var here = new Escalators.Light(block.getFloorX(), block.getFloorY(), block.getFloorZ(), pick.top());
        var lights = new java.util.ArrayList<>(escalator.lights());
        if (pick.remove()) {
            boolean removed = lights.removeIf(l -> l.x() == here.x() && l.y() == here.y() && l.z() == here.z());
            if (removed) escalators.put(pick.name(), escalator.withLights(lights));
            tell(player, removed ? "light.removed" : "light.notLight", pick.name());
            return;
        }
        if (!player.getLevel().getName().equals(escalator.world())) {
            tell(player, "light.otherWorld", escalator.world());
            return;
        }
        Path p = escalator.path();
        for (int i = 0; i < p.steps(); i++)
            for (int w = 0; w < p.width(); w++)
                if (p.blockX(i, w) == here.x() && p.blockY(i) == here.y() && p.blockZ(i, w) == here.z()) {
                    tell(player, "light.onStep");
                    return;
                }
        if (lights.stream().anyMatch(l -> l.x() == here.x() && l.y() == here.y() && l.z() == here.z())) {
            tell(player, "light.exists");
            return;
        }
        lights.add(here);
        var updated = escalator.withLights(lights);
        escalators.put(pick.name(), updated);
        lights(updated);
        tell(player, "light.added", pick.name(), messages.text("end." + (pick.top() ? "top" : "bottom")), lights.size());
    }

    private void list(CommandSender sender) {
        if (escalators.all().isEmpty()) tell(sender, "list.none");
        escalators.all().forEach((name, e) -> {
            Path p = e.path();
            String state = health(e).state();
            tell(sender, "list.line", name, e.world(), p.x(), p.y(), p.z(), messages.text(way(p.rise())),
                    p.steps(), p.width(), e.speed() > 0 ? e.speed() : defaultSpeed(), messages.text("state." + state));
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEvent event) {
        if (event.getAction() != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        LightPick lightPick = lightPicks.get(player.getUniqueId());
        if (lightPick != null) {
            event.setCancelled(true);
            lightClick(player, lightPick, event.getBlock());
            return;
        }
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
        lightPicks.remove(event.getPlayer().getUniqueId());
        lastLightClick.remove(event.getPlayer().getUniqueId());
        carrier.leave(event.getPlayer().getUniqueId());
    }

    /** Commands are registered here, not in plugin.yml, so that their texts come from the language files. */
    private void registerCommand(String name, String permission, String description, String usage, String... aliases) {
        if (getCommand(name) != null) return;
        var command = new cn.nukkit.command.PluginCommand<>(name, this);
        command.setDescription(description);
        command.setUsage(usage);
        if (permission != null) command.setPermission(permission);
        if (aliases.length > 0) command.setAliases(aliases);
        getServer().getCommandMap().register(getDescription().getName(), command);
    }
}
