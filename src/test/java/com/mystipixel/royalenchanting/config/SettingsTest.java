package com.mystipixel.royalenchanting.config;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shipped config.yml and enchants.yml, parsed the way the plugin parses them. */
class SettingsTest {

    private static final Logger LOG = Logger.getLogger("SettingsTest");

    private static YamlConfiguration resource(String name) {
        var in = SettingsTest.class.getClassLoader().getResourceAsStream(name);
        assertNotNull(in, name);
        return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    private static Settings shipped() {
        return new Settings(resource("config.yml"), resource("enchants.yml"), LOG);
    }

    // the approved unlock table: id -> {Enchanting level, Bookshelf Power}
    private static final Map<String, int[]> APPROVED = new java.util.LinkedHashMap<>();

    static {
        tier(0, 0, "harvesting", "prosperity", "sylvan_fortune", "swift_reel", "critical", "growth",
                "efficiency", "unbreaking", "sharpness", "power", "protection");
        tier(3, 4, "tremor", "sirens_call", "magic_seeker", "rooted", "stonebound", "barkskin", "tidebound");
        tier(5, 8, "green_thumb", "woodworker", "angler", "vicious", "sugar_rush", "smite", "bane_of_arthropods");
        tier(8, 12, "replenish", "timber", "arborist", "frail", "spiked_hook", "lifesteal", "scavenger",
                "infinite_quiver");
        tier(12, 16, "leafblower", "executioner", "giant_killer", "cleave", "snipe", "overload", "rejuvenate");
        tier(16, 20, "thunderlord", "smelting_touch");
    }

    private static void tier(int skill, int power, String... ids) {
        for (String id : ids) {
            APPROVED.put(id, new int[]{skill, power});
        }
    }

    @Test
    void shippedTableIsExactlyTheApprovedOne() {
        Map<String, TableEntry> entries = shipped().entries();
        assertEquals(List.copyOf(APPROVED.keySet()), List.copyOf(entries.keySet()));
        for (Map.Entry<String, int[]> e : APPROVED.entrySet()) {
            TableEntry entry = entries.get(e.getKey());
            assertEquals(e.getValue()[0], entry.requirement().skillLevel(), e.getKey());
            assertEquals(e.getValue()[1], entry.requirement().bookshelfPower(), e.getKey());
            assertEquals(NamespacedKey.minecraft(e.getKey()), entry.key());
            assertFalse(e.getKey().startsWith("turbo_"));
        }
        assertEquals("Siren's Call", entries.get("sirens_call").name());
    }

    @Test
    void shippedCostsAndRewards() {
        Settings s = shipped();
        assertEquals(20, s.maxPower());
        assertEquals(List.of(5, 10, 15, 20, 30), s.costs().xpLevels());
        assertEquals(List.of(0, 0, 0, 0, 0), s.costs().lapis());   // XP only, like Hypixel
        assertFalse(s.lapisRefund().enabled());
        assertEquals("enchanting", s.skillId());
        assertEquals("3.5 * %levels% ^ 1.5", s.skillReward().amount());
        assertEquals("enchanter", s.jobReward().job());
        assertEquals(Settings.JOB_MONEY, s.jobReward().money());
        assertTrue(s.countForQuests());
        assertEquals(List.of("Quests", "BeautyQuests", "BetonQuest"), s.questPlugins());
        assertTrue(s.jobReward().requireActive());
    }

    @Test
    void namedOnesOfTheThreeAreOffered() {
        YamlConfiguration enchants = new YamlConfiguration();
        for (String id : List.of("fortune", "looting", "luck_of_the_sea", "mending")) {
            enchants.set("enchants." + id + ".skill-level", 0);
        }
        YamlConfiguration config = resource("config.yml");
        config.set("unblock-enchants", List.of("Fortune", "minecraft:looting", "mending"));
        config.set("blocked-enchants", List.of("looting", "mending"));
        Settings s = new Settings(config, enchants, LOG);
        // blocked-enchants wins, and unblocking works on nothing but the three
        assertEquals(List.of("fortune"), List.copyOf(s.entries().keySet()));
        assertFalse(s.blocked().contains(NamespacedKey.minecraft("fortune")));
    }

    @Test
    void fortuneLootingAndLuckOfTheSeaAreNotOfferedByDefault() {
        YamlConfiguration enchants = new YamlConfiguration();
        enchants.set("enchants.fortune.skill-level", 0);
        enchants.set("enchants.looting.skill-level", 0);
        enchants.set("enchants.luck_of_the_sea.skill-level", 0);
        enchants.set("enchants.sneaky.key", "minecraft:fortune");
        enchants.set("enchants.sharpness.skill-level", 0);
        enchants.set("enchants.silk_touch.skill-level", 0);
        YamlConfiguration config = resource("config.yml");
        config.set("blocked-enchants", List.of("silk_touch"));
        Map<String, TableEntry> entries = new Settings(config, enchants, LOG).entries();
        assertEquals(List.of("sharpness"), List.copyOf(entries.keySet()));
    }

    @Test
    void optionalFields() {
        YamlConfiguration enchants = new YamlConfiguration();
        enchants.set("enchants.sugar_rush.max-level", 2);
        enchants.set("enchants.off.enabled", false);
        enchants.set("enchants.other:thing.skill-level", 1);
        Map<String, TableEntry> entries = new Settings(resource("config.yml"), enchants, LOG).entries();
        assertEquals("Sugar Rush", entries.get("sugar_rush").name());
        assertEquals(2, entries.get("sugar_rush").maxLevel());
        assertFalse(entries.containsKey("off"));
        assertEquals(NamespacedKey.fromString("other:thing"), entries.get("other:thing").key());
    }

    @Test
    void clickProtection() {
        Settings s = shipped();
        assertEquals(400, s.clickCooldownMs());
        assertEquals(5000, s.confirmRemoveMs());
        // missing keys fall back to the same defaults; nonsense is clamped
        YamlConfiguration config = new YamlConfiguration();
        assertEquals(400, new Settings(config, resource("enchants.yml"), LOG).clickCooldownMs());
        config.set("click-protection.cooldown-ms", -5);
        config.set("click-protection.confirm-remove-ms", 0);
        Settings off = new Settings(config, resource("enchants.yml"), LOG);
        assertEquals(0, off.clickCooldownMs());
        assertEquals(0, off.confirmRemoveMs());
    }

    private static Map<String, TableEntry> entriesOf(String enchants) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(enchants);
        return new Settings(resource("config.yml"), yaml, LOG).entries();
    }

    @Test
    void anEnchantCanHaveItsOwnCosts() throws Exception {
        Map<String, TableEntry> entries = entriesOf("""
                enchants:
                  plain: {skill-level: 0}
                  own: {costs: {xp-levels: [30, 40], lapis: [3, 4]}}
                  long: {costs: {xp-levels: [1, 2, 3, 4, 5, 6, 7]}}
                  lapis_only: {costs: {lapis: [1, 1, 1, 1, 1, 1]}}
                """);
        assertEquals(List.of(5, 10, 15, 20, 30), entries.get("plain").costs().xpLevels());
        assertEquals(List.of(30, 40), entries.get("own").costs().xpLevels());
        assertEquals(List.of(3, 4), entries.get("own").costs().lapis());
        assertEquals(2, entries.get("own").costs().tableMax(5, 0));
        // the shared lapis list is stretched over the extra levels
        assertEquals(7, entries.get("long").costs().tableMax(10, 0));
        assertEquals(0, entries.get("long").costs().lapis(7));
        assertEquals(30, entries.get("lapis_only").costs().xp(6));
    }

    @Test
    void anEnchantWithUnreadableCostsIsNotOffered() throws Exception {
        Map<String, TableEntry> entries = entriesOf("""
                enchants:
                  fine: {skill-level: 0}
                  a: {costs: 30}
                  b: {costs: {xp-levels: 30}}
                  c: {costs: {xp-levels: [30, "40 levels"]}}
                  d: {costs: {xp-levels: [-5]}}
                  e: {costs: {lapis: []}}
                  f: {costs: {xp-level: [90]}}
                  g: {costs: {}}
                """);
        assertEquals(List.of("fine"), List.copyOf(entries.keySet()));
    }
}
