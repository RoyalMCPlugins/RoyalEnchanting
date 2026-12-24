package com.mystipixel.royalenchanting.message;

import com.mystipixel.royalenchanting.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Player-facing text from {@code messages.yml}. The jar's copy backs every missing key; blank text
 * silences a chat message.
 */
public final class MessageManager {

    // Lines earlier jars shipped, word for word. A server file still holding one of them gets the current
    // default instead, so an untouched messages.yml picks up fixes such as the lapis wording.
    private static final Map<String, Set<String>> OLD_DEFAULTS = Map.of(
            "applied", Set.of(
                    "&aYou enchanted your item with &d%enchant%&a for &3%xp% Exp Levels&a.",
                    "&aYou enchanted your item with &d%enchant%&a for &3%xp% Exp Levels&a and &9%lapis% Lapis Lazuli&a."),
            "removed", Set.of(
                    "&aYou removed &d%enchant%&a from your item for &3%xp% Exp Levels&a and &9%lapis% Lapis Lazuli&a."),
            "confirm-remove", Set.of(
                    "&eClick &d%enchant%&e again to remove it for &3%xp% Exp Levels&e."));
    private static final Map<String, List<String>> OLD_DEFAULT_LISTS = Map.of(
            "gui.level.cost", List.of("&7Cost", "&3%xp% Exp Levels", "&9%lapis% Lapis Lazuli"));

    private final JavaPlugin plugin;
    private YamlConfiguration messages;

    public MessageManager(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        try (InputStream in = plugin.getResource("messages.yml")) {
            if (in != null) {
                loaded.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
            }
        } catch (java.io.IOException ignored) {
            // Defaults are a convenience; the server file alone still works.
        }
        this.messages = loaded;
    }

    /** One line, with {@code %key%} replacements given as alternating key/value pairs (keys without %). */
    public String get(String key, String... replacements) {
        return replace(raw(key), replacements);
    }

    /** Whether the server's list for {@code key} uses {@code %placeholder%} itself. */
    public boolean listUses(String key, String placeholder) {
        String token = "%" + placeholder + "%";
        for (String line : rawList(key)) {
            if (line.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private List<String> rawList(String key) {
        List<String> value = messages.getStringList(key);
        List<String> old = OLD_DEFAULT_LISTS.get(key);
        if (value.equals(old) && messages.getDefaults() != null) {
            return messages.getDefaults().getStringList(key);
        }
        return value;
    }

    private String raw(String key) {
        String value = messages.getString(key);
        Set<String> old = OLD_DEFAULTS.get(key);
        if (value != null && old != null && old.contains(value) && messages.getDefaults() != null) {
            String current = messages.getDefaults().getString(key);
            if (current != null) {
                return current;
            }
        }
        return value;
    }

    public List<String> list(String key, String... replacements) {
        List<String> out = new ArrayList<>();
        for (String line : rawList(key)) {
            out.add(replace(line, replacements));
        }
        return out;
    }

    public void send(CommandSender target, String key, String... replacements) {
        String raw = get(key, replacements);
        if (raw == null || raw.isBlank()) {
            return;
        }
        String prefix = messages.getString("prefix");
        target.sendMessage(Text.chat((prefix == null ? "" : prefix) + raw));
    }

    private static String replace(String raw, String... replacements) {
        if (raw == null) {
            return "";
        }
        String out = raw;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            out = out.replace("%" + replacements[i] + "%", replacements[i + 1]);
        }
        return out;
    }
}
