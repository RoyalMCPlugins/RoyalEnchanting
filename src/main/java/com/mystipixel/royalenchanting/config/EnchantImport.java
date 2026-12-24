package com.mystipixel.royalenchanting.config;

import com.mystipixel.royalcommon.config.BadYamlException;
import com.mystipixel.royalcommon.config.Yaml;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Adds the enchants enchants.yml doesn't list yet, switched off, so owners don't write the list by hand. */
public final class EnchantImport {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private EnchantImport() {
    }

    /**
     * Adds to the file on disk. The file from before is kept as
     * {@code enchants.yml.before-import-<date>}, a new one each time. Nothing is written when there
     * is nothing to add or the file doesn't parse.
     *
     * @param found the server's enchants and their display names, in the order to add them
     * @return the ids added
     */
    public static List<String> run(File file, Map<NamespacedKey, String> found, Set<NamespacedKey> blocked)
            throws BadYamlException, IOException {
        YamlConfiguration yaml = Yaml.parse(file, file.getName());
        List<String> added = add(yaml, found, blocked);
        if (added.isEmpty()) {
            return added;
        }
        yaml.options().width(4096);
        Path target = file.toPath();
        Path fresh = target.resolveSibling(file.getName() + ".new");
        Files.writeString(fresh, yaml.saveToString(), StandardCharsets.UTF_8);
        Files.copy(target, target.resolveSibling(
                file.getName() + ".before-import-" + LocalDateTime.now().format(STAMP)), StandardCopyOption.REPLACE_EXISTING);
        Files.move(fresh, target, StandardCopyOption.REPLACE_EXISTING);
        return added;
    }

    static List<String> add(YamlConfiguration yaml, Map<NamespacedKey, String> found, Set<NamespacedKey> blocked) {
        ConfigurationSection section = yaml.getConfigurationSection("enchants");
        if (section == null) {
            section = yaml.createSection("enchants");
        }
        // switched-off entries count as listed
        Set<NamespacedKey> listed = new HashSet<>();
        for (String id : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(id);
            listed.add(Settings.key(entry == null ? id : entry.getString("key", id)));
        }
        List<String> added = new ArrayList<>();
        for (Map.Entry<NamespacedKey, String> e : found.entrySet()) {
            NamespacedKey key = e.getKey();
            if (listed.contains(key) || blocked.contains(key)) {
                continue;
            }
            String id = freeId(section, key);
            ConfigurationSection entry = section.createSection(id);
            if (!key.equals(Settings.key(id))) {
                entry.set("key", key.toString());
            }
            entry.set("name", e.getValue());
            entry.set("skill-level", 0);
            entry.set("bookshelf-power", 0);
            entry.set("enabled", false);
            added.add(id);
        }
        return added;
    }

    // a dot would nest the entry, and a colon needs quoting
    private static String freeId(ConfigurationSection section, NamespacedKey key) {
        String base = key.getKey().replaceAll("[./]", "_");
        String id = base;
        if (section.contains(id)) {
            id = key.getNamespace().replace('.', '_') + "_" + base;
        }
        for (int n = 2; section.contains(id); n++) {
            id = base + "_" + n;
        }
        return id;
    }
}
