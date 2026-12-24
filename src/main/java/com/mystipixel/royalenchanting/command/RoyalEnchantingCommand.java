package com.mystipixel.royalenchanting.command;

import com.mystipixel.royalcommon.config.BadYamlException;
import com.mystipixel.royalenchanting.RoyalEnchantingPlugin;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** {@code /royalenchanting reload | import | open <player> [power]}. */
public final class RoyalEnchantingCommand implements TabExecutor {

    private final RoyalEnchantingPlugin plugin;

    public RoyalEnchantingCommand(RoyalEnchantingPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("royalenchanting.admin")) {
            plugin.messages().send(sender, "no-permission-admin");
            return true;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("reload") && args.length == 1) {
            // a file that failed has already been reported to the sender
            if (plugin.reload(sender)) {
                plugin.messages().send(sender, "reloaded", "enchants",
                        Integer.toString(plugin.settings().entries().size()));
            }
        } else if ((sub.equals("import") && args.length == 1) || (sub.equals("open") && (args.length == 2 || args.length == 3))) {
            if (plugin.isLocked()) {
                plugin.messages().send(sender, "table-unavailable");
            } else if (sub.equals("import")) {
                importEnchants(sender);
            } else {
                open(sender, args[1], args.length == 3 ? args[2] : "0");
            }
        } else {
            plugin.messages().send(sender, "usage", "label", label);
        }
        return true;
    }

    private void importEnchants(CommandSender sender) {
        try {
            int added = plugin.importEnchants().size();
            if (added == 0) {
                plugin.messages().send(sender, "import-none");
            } else {
                plugin.messages().send(sender, "import-done", "count", Integer.toString(added));
            }
        } catch (BadYamlException | IOException e) {
            plugin.messages().send(sender, "import-failed", "reason", String.valueOf(e.getMessage()));
        }
    }

    private void open(CommandSender sender, String name, String rawPower) {
        Player target = Bukkit.getPlayerExact(name);
        if (target == null) {
            plugin.messages().send(sender, "open-not-found", "player", name);
            return;
        }
        int power = power(rawPower);
        if (power < 0) {
            plugin.messages().send(sender, "open-bad-power", "power", rawPower);
            return;
        }
        if (!target.hasPermission("royalenchanting.use")) {
            plugin.messages().send(sender, "open-no-permission", "player", target.getName());
            return;
        }
        if (target.isDead()) {
            plugin.messages().send(sender, "open-dead", "player", target.getName());
            return;
        }
        // next tick: NPC and menu plugins run this from inside a click, where opening a menu isn't safe
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (target.isOnline() && !target.isDead() && !plugin.isLocked()) {
                plugin.menus().openAnywhere(target, power);
            }
        });
        // the console stays quiet, or every click on an NPC would log a line
        if (sender instanceof Player && !sender.equals(target)) {
            plugin.messages().send(sender, "opened", "player", target.getName(), "power",
                    Integer.toString(Math.min(power, plugin.settings().maxPower())));
        }
    }

    // -1 when it isn't a whole number from 0
    static int power(String raw) {
        try {
            return Math.max(-1, Integer.parseInt(raw));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("royalenchanting.admin")) {
            return List.of();
        }
        Stream<String> options = switch (args.length) {
            case 1 -> Stream.of("reload", "import", "open");
            case 2 -> args[0].equalsIgnoreCase("open")
                    ? Bukkit.getOnlinePlayers().stream().map(Player::getName) : Stream.empty();
            default -> Stream.empty();
        };
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.filter(o -> o.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
