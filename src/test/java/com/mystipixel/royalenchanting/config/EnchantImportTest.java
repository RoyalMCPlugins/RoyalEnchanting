package com.mystipixel.royalenchanting.config;

import com.mystipixel.royalcommon.config.BadYamlException;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnchantImportTest {

    @TempDir
    Path folder;

    private File file(String text) throws Exception {
        return Files.writeString(folder.resolve("enchants.yml"), text).toFile();
    }

    private List<String> backups() throws Exception {
        List<String> out = new ArrayList<>();
        try (var files = Files.newDirectoryStream(folder, "enchants.yml.before-import-*")) {
            for (Path backup : files) {
                out.add(Files.readString(backup));
            }
        }
        return out;
    }

    private static Map<NamespacedKey, String> found(String... keys) {
        Map<NamespacedKey, String> out = new LinkedHashMap<>();
        for (String key : keys) {
            out.put(NamespacedKey.fromString(key), "Name of " + key);
        }
        return out;
    }

    @Test
    void addsOnlyWhatIsMissingSwitchedOff() throws Exception {
        String before = """
                # my notes
                enchants:
                  # keep this one first
                  sharpness:
                    name: "Sharp"
                    skill-level: 4
                  hidden:
                    key: minecraft:smite
                    enabled: false
                """;
        File file = file(before);
        List<String> added = EnchantImport.run(file, found("minecraft:sharpness", "minecraft:smite",
                "minecraft:fortune", "minecraft:mending", "other:sharpness", "other:a.b"), Settings.BLOCKED_BY_DEFAULT);
        assertEquals(List.of("mending", "other_sharpness", "a_b"), added);

        String text = Files.readString(file.toPath());
        assertTrue(text.contains("# my notes") && text.contains("# keep this one first"), text);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        assertEquals(4, yaml.getInt("enchants.sharpness.skill-level"));
        assertFalse(yaml.getBoolean("enchants.mending.enabled", true));
        assertFalse(yaml.contains("enchants.mending.key"));
        assertEquals("other:sharpness", yaml.getString("enchants.other_sharpness.key"));
        assertEquals("other:a.b", yaml.getString("enchants.a_b.key"));
        assertEquals(List.of(before), backups());

        // a second run finds everything listed and leaves the file alone
        assertTrue(EnchantImport.run(file, found("minecraft:mending", "other:sharpness", "other:a.b"), Set.of()).isEmpty());
        assertEquals(text, Files.readString(file.toPath()));
    }

    @Test
    void aBrokenFileIsNotTouched() throws Exception {
        String broken = "enchants:\n  a: [1\n b: 2\n";
        File file = file(broken);
        assertThrows(BadYamlException.class, () -> EnchantImport.run(file, found("minecraft:mending"), Set.of()));
        assertEquals(broken, Files.readString(file.toPath()));
        assertTrue(backups().isEmpty());
    }
}
