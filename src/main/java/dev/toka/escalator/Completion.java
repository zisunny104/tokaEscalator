package dev.toka.escalator;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.data.CommandEnum;
import cn.nukkit.command.data.CommandParamType;
import cn.nukkit.command.data.CommandParameter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/** The Tab completion of /escalator; built again when the names change. */
final class Completion {
    private final Main plugin;
    private List<String> shown;

    Completion(Main plugin) {
        this.plugin = plugin;
    }

    void refresh() {
        List<String> names = List.copyOf(plugin.escalators().all().keySet());
        if (names.equals(shown) || !(plugin.getCommand("escalator") instanceof Command command)) return;
        shown = names;
        var forms = new ArrayList<CommandParameter[]>();
        forms.add(new CommandParameter[]{word("action", "TokaEscalatorHelpPage", "help"), CommandParameter.newType("page", true, CommandParamType.INT)});
        forms.add(new CommandParameter[]{word("action", "TokaEscalatorBasic", "help", "list", "status", "cancel", "reload")});
        forms.add(new CommandParameter[]{word("action", "TokaEscalatorCreate", "create"),
                CommandParameter.newType("name", true, CommandParamType.STRING)});
        var name = named("name", "TokaEscalatorName", names);
        // Without a name, the one stood on is deleted.
        forms.add(new CommandParameter[]{word("action", "TokaEscalatorDelete", "delete")});
        forms.add(new CommandParameter[]{word("action", "TokaEscalatorDeleteNamed", "delete"), name});
        forms.add(new CommandParameter[]{word("action", "TokaEscalatorReverse", "reverse"), name});
        var speed = word("action", "TokaEscalatorSpeed", "speed");
        forms.add(new CommandParameter[]{speed, name, CommandParameter.newType("speed", CommandParamType.FLOAT)});
        forms.add(new CommandParameter[]{speed, name, word("default", "TokaEscalatorDefault", "default")});
        var light = word("action", "TokaEscalatorLight", "light");
        forms.add(new CommandParameter[]{light, name, word("do", "TokaEscalatorLightAdd", "add"), word("end", "TokaEscalatorLightEnd", "bottom", "top")});
        forms.add(new CommandParameter[]{light, name, word("do", "TokaEscalatorLightMore", "remove", "clear")});
        var built = new HashMap<String, CommandParameter[]>();
        for (int i = 0; i < forms.size(); i++) built.put("form" + i, forms.get(i));
        // Swapped in whole: the network thread encodes the command list at any moment.
        command.setCommandParameters(built);
        plugin.getServer().getOnlinePlayers().values().forEach(Player::sendCommandData);
    }

    private static CommandParameter word(String label, String name, String... values) {
        return CommandParameter.newEnum(label, false, new CommandEnum(name, values));
    }

    /** The names that exist now as a list to pick from; plain text while there are none. */
    private static CommandParameter named(String label, String name, List<String> names) {
        // The client refuses a list with a capital letter in it (and crashes); the lookup ignores case.
        List<String> offered = names.stream().map(n -> n.toLowerCase(Locale.ROOT)).distinct().sorted().toList();
        return offered.isEmpty() ? CommandParameter.newType(label, CommandParamType.STRING)
                : CommandParameter.newEnum(label, false, new CommandEnum(name, offered));
    }
}
