package com.mystipixel.royalenchanting.config;

import com.mystipixel.royalenchanting.logic.CostTable;
import com.mystipixel.royalenchanting.logic.LevelCheck;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/** config.yml and enchants.yml, parsed once per load/reload. */
public final class Settings {

    /** Never offered unless {@code unblock-enchants} in config.yml names them. */
    public static final Set<NamespacedKey> BLOCKED_BY_DEFAULT = Set.of(
            NamespacedKey.minecraft("fortune"),
            NamespacedKey.minecraft("looting"),
            NamespacedKey.minecraft("luck_of_the_sea"));

    /** The shipped {@code rewards.job.money}, and the one shipped up to 2026.52.0. */
    public static final String JOB_MONEY = "min(%xp_points% * 0.01, %levels% * 0.5) * %job_level%";
    static final String JOB_MONEY_BEFORE = "%levels% * %job_level% * 0.5";

    /** Levels the level view has room for (two rows of five). */
    public static final int MAX_LEVELS = 10;

    public record SkillReward(boolean enabled, String skill, String amount, boolean applyMultipliers) {
    }

    public record JobReward(boolean enabled, String job, boolean requireActive, String levelPlaceholder,
                            String money, String xp) {
    }

    public record Sounds(String success, String fail, String click) {
    }

    private final int maxPower;
    private final CostTable costs;
    private final String skillId;
    private final String skillPlaceholder;
    private final boolean blockVanillaTable;
    private final boolean showDescriptions;
    private final boolean booksEnabled;
    private final SkillReward skillReward;
    private final JobReward jobReward;
    private final List<String> commands;
    private final com.mystipixel.royalenchanting.logic.Refund xpRefund;
    private final com.mystipixel.royalenchanting.logic.Refund lapisRefund;
    private final Sounds sounds;
    private final long clickCooldownMs;
    private final long confirmRemoveMs;
    private final Map<String, TableEntry> entries;
    private final Set<NamespacedKey> blocked;
    private final boolean countForQuests;
    private final List<String> questPlugins;

    public Settings(FileConfiguration config, YamlConfiguration enchants, Logger log) {
        this.maxPower = Math.max(0, config.getInt("bookshelf-power.max", 20));
        List<Integer> xp = config.getIntegerList("costs.xp-levels");
        List<Integer> lapis = config.getIntegerList("costs.lapis");
        if (xp.isEmpty()) {
            xp = List.of(5, 10, 15, 20, 30);
        }
        if (lapis.isEmpty()) {
            lapis = List.of(1, 2, 3, 4, 5);
        }
        if (xp.size() != lapis.size()) {
            log.warning("costs.xp-levels and costs.lapis have different lengths; the table offers "
                    + Math.min(xp.size(), lapis.size()) + " levels.");
        }
        if (xp.size() > MAX_LEVELS || lapis.size() > MAX_LEVELS) {
            log.warning("The table shows at most " + MAX_LEVELS + " levels; costs beyond that are ignored.");
            xp = xp.subList(0, Math.min(xp.size(), MAX_LEVELS));
            lapis = lapis.subList(0, Math.min(lapis.size(), MAX_LEVELS));
        }
        this.costs = new CostTable(xp, lapis);
        this.skillId = config.getString("skill.id", "enchanting");
        this.skillPlaceholder = config.getString("skill.placeholder", "%ecoskills_enchanting%");
        this.blockVanillaTable = config.getBoolean("block-vanilla-table", true);
        this.showDescriptions = config.getBoolean("gui.show-descriptions", true);
        this.booksEnabled = config.getBoolean("books.enabled", false);
        this.skillReward = new SkillReward(
                config.getBoolean("rewards.skill-xp.enabled", true),
                config.getString("rewards.skill-xp.skill", "enchanting"),
                config.getString("rewards.skill-xp.amount", "3.5 * %levels% ^ 1.5"),
                config.getBoolean("rewards.skill-xp.apply-multipliers", true));
        this.jobReward = new JobReward(
                config.getBoolean("rewards.job.enabled", true),
                config.getString("rewards.job.id", "enchanter"),
                config.getBoolean("rewards.job.require-active", true),
                config.getString("rewards.job.level-placeholder", "%ecojobs_enchanter_level%"),
                config.getString("rewards.job.money", JOB_MONEY),
                config.getString("rewards.job.xp", "%levels% * 0.5"));
        if (JOB_MONEY_BEFORE.equals(jobReward.money())) {
            log.info("rewards.job.money in config.yml is the default from an older version and is still used. The"
                    + " current default is: " + JOB_MONEY);
        }
        this.commands = List.copyOf(config.getStringList("rewards.commands"));
        this.xpRefund = refund(config, "refunds.xp", 10, "(%skill% - 9) * 0.5");
        this.lapisRefund = refund(config, "refunds.lapis", 20, "(%skill% - 19) * 0.75");
        this.sounds = new Sounds(
                config.getString("sounds.success", "block.enchantment_table.use"),
                config.getString("sounds.fail", "entity.villager.no"),
                config.getString("sounds.click", "ui.button.click"));
        this.clickCooldownMs = Math.max(0, Math.min(5000, config.getLong("click-protection.cooldown-ms", 400)));
        this.confirmRemoveMs = Math.max(0, Math.min(60000, config.getLong("click-protection.confirm-remove-ms", 5000)));

        Set<NamespacedKey> blocked = new HashSet<>(BLOCKED_BY_DEFAULT);
        for (String id : config.getStringList("unblock-enchants")) {
            if (!blocked.remove(key(id))) {
                log.warning("config.yml: unblock-enchants only takes fortune, looting and luck_of_the_sea; '" + id
                        + "' is ignored.");
            }
        }
        for (String id : config.getStringList("blocked-enchants")) {
            NamespacedKey key = key(id);
            if (key != null) {
                blocked.add(key);
            }
        }
        this.countForQuests = config.getBoolean("quests.count-enchants", true);
        this.questPlugins = config.isList("quests.plugins") ? List.copyOf(config.getStringList("quests.plugins"))
                : List.of("Quests", "BeautyQuests", "BetonQuest");
        this.blocked = Set.copyOf(blocked);
        this.entries = Collections.unmodifiableMap(parseEntries(enchants, blocked, costs, log));
    }

    private static Map<String, TableEntry> parseEntries(YamlConfiguration file, Set<NamespacedKey> blocked,
                                                        CostTable shared, Logger log) {
        Map<String, TableEntry> out = new LinkedHashMap<>();
        ConfigurationSection section = file.getConfigurationSection("enchants");
        if (section == null) {
            log.warning("enchants.yml has no 'enchants' section; the table offers nothing.");
            return out;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection e = section.getConfigurationSection(id);
            if (e == null || !e.getBoolean("enabled", true)) {
                continue;
            }
            NamespacedKey key = key(e.getString("key", id));
            if (key == null) {
                log.warning("enchants.yml: '" + id + "' is not a valid enchantment key; skipped.");
                continue;
            }
            if (blocked.contains(key)) {
                log.warning("enchants.yml: '" + id + "' is blocked from the table and is not offered"
                        + (BLOCKED_BY_DEFAULT.contains(key) ? " (see unblock-enchants in config.yml)." : "."));
                continue;
            }
            LevelCheck.Requirement requirement = new LevelCheck.Requirement(
                    Math.max(0, e.getInt("skill-level", 0)),
                    Math.max(0, e.getInt("bookshelf-power", 0)));
            CostTable costs = ownCosts(e, shared);
            if (costs == null) {
                // never offered at a guessed price
                log.warning("enchants.yml: the costs of '" + id + "' must be xp-levels and lapis, as lists of whole"
                        + " numbers; it is not offered until they are fixed.");
                continue;
            }
            String name = e.getString("name", prettify(key.getKey()));
            out.put(id, new TableEntry(id, key, name, requirement, Math.max(0, e.getInt("max-level", 0)), costs));
        }
        return out;
    }

    private static final Set<String> COST_KEYS = Set.of("xp-levels", "lapis");

    /** The entry's own prices, {@code shared} without any, or null when they can't be read. */
    private static CostTable ownCosts(ConfigurationSection entry, CostTable shared) {
        if (!entry.contains("costs")) {
            return shared;
        }
        ConfigurationSection own = entry.getConfigurationSection("costs");
        // a misspelt key would otherwise mean the shared price, without a word
        if (own == null || own.getKeys(false).isEmpty() || !COST_KEYS.containsAll(own.getKeys(false))) {
            return null;
        }
        List<Integer> xp = own.contains("xp-levels") ? wholeNumbers(own, "xp-levels") : shared.xpLevels();
        List<Integer> lapis = own.contains("lapis") ? wholeNumbers(own, "lapis") : shared.lapis();
        if (xp == null || lapis == null) {
            return null;
        }
        // with only one of the two set, the shared list's last price covers the extra levels
        if (!own.contains("lapis")) {
            lapis = extended(lapis, xp.size());
        }
        if (!own.contains("xp-levels")) {
            xp = extended(xp, lapis.size());
        }
        return new CostTable(xp.subList(0, Math.min(xp.size(), MAX_LEVELS)),
                lapis.subList(0, Math.min(lapis.size(), MAX_LEVELS)));
    }

    private static List<Integer> wholeNumbers(ConfigurationSection section, String path) {
        List<?> raw = section.getList(path);
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        List<Integer> out = new ArrayList<>();
        for (Object value : raw) {
            if (!(value instanceof Integer number) || number < 0) {
                return null;
            }
            out.add(number);
        }
        return out;
    }

    private static List<Integer> extended(List<Integer> values, int size) {
        List<Integer> out = new ArrayList<>(values);
        while (out.size() < size) {
            out.add(values.getLast());
        }
        return out;
    }

    // "harvesting" and "minecraft:harvesting" are the same key; anything else keeps its namespace
    static NamespacedKey key(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        try {
            return s.contains(":") ? NamespacedKey.fromString(s) : NamespacedKey.minecraft(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String prettify(String id) {
        List<String> words = new ArrayList<>();
        for (String part : id.split("_")) {
            if (!part.isEmpty()) {
                words.add(Character.toUpperCase(part.charAt(0)) + part.substring(1));
            }
        }
        return String.join(" ", words);
    }

    public int maxPower() {
        return maxPower;
    }

    /** Enchants never offered: {@link #BLOCKED_BY_DEFAULT} without the unblocked ones, and config.yml's own list. */
    public Set<NamespacedKey> blocked() {
        return blocked;
    }

    /** Whether an enchant at the table counts for "enchant an item" tasks. */
    public boolean countForQuests() {
        return countForQuests;
    }

    /** Quest plugins that are told about an enchant through EnchantItemEvent. */
    public List<String> questPlugins() {
        return questPlugins;
    }

    /** What a level costs for an enchant without its own prices. */
    public CostTable costs() {
        return costs;
    }

    public String skillId() {
        return skillId;
    }

    public String skillPlaceholder() {
        return skillPlaceholder;
    }

    public boolean blockVanillaTable() {
        return blockVanillaTable;
    }

    public boolean showDescriptions() {
        return showDescriptions;
    }

    /** Whether a plain book can be made into an enchanted book at the table. */
    public boolean booksEnabled() {
        return booksEnabled;
    }

    private static com.mystipixel.royalenchanting.logic.Refund refund(FileConfiguration config, String path,
                                                                      int minSkill, String chance) {
        if (!config.isConfigurationSection(path)) {
            return com.mystipixel.royalenchanting.logic.Refund.NONE;
        }
        return new com.mystipixel.royalenchanting.logic.Refund(
                config.getBoolean(path + ".enabled", true),
                config.getInt(path + ".min-skill", minSkill),
                config.getString(path + ".chance", chance));
    }

    public com.mystipixel.royalenchanting.logic.Refund xpRefund() {
        return xpRefund;
    }

    public com.mystipixel.royalenchanting.logic.Refund lapisRefund() {
        return lapisRefund;
    }

    public SkillReward skillReward() {
        return skillReward;
    }

    public JobReward jobReward() {
        return jobReward;
    }

    public List<String> commands() {
        return commands;
    }

    public Sounds sounds() {
        return sounds;
    }

    /** Level clicks closer together than this (ms) are ignored after the first. 0 turns it off. */
    public long clickCooldownMs() {
        return clickCooldownMs;
    }

    /** How long (ms) a removal waits for its confirming second click. 0 removes on the first click. */
    public long confirmRemoveMs() {
        return confirmRemoveMs;
    }

    /** In config order, which is the GUI's default sort. */
    public Map<String, TableEntry> entries() {
        return entries;
    }
}
