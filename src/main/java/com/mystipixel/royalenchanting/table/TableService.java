package com.mystipixel.royalenchanting.table;

import com.mystipixel.royalcommon.hooks.RoyalItemsCheck;
import com.mystipixel.royalenchanting.config.Settings;
import com.mystipixel.royalenchanting.config.TableEntry;
import com.mystipixel.royalenchanting.hook.EcoSkillsHook;
import com.mystipixel.royalenchanting.hook.Hooks;
import com.mystipixel.royalenchanting.logic.BookshelfCounter;
import com.mystipixel.royalenchanting.logic.LevelCheck;
import com.mystipixel.royalenchanting.reward.RewardService;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.logging.Logger;

/**
 * Which enchants go on an item, bookshelf power, and the player's skill, XP and lapis.
 *
 * <p>Enchants go through the Bukkit registry only: EcoEnchants (2026.38, checked with javap) registers its
 * enchants as {@code minecraft:<id>}, with max level, conflicts and target checks taken from its config.
 */
public final class TableService {

    /** One enchant the table can offer for the current item. */
    public record Option(TableEntry entry, Enchantment enchantment, int tableMax, int currentLevel) {
    }

    private final Logger log;
    private final Hooks hooks;
    private final Set<String> missingReported = new HashSet<>();

    public TableService(Logger log, Hooks hooks) {
        this.log = log;
        this.hooks = hooks;
    }

    public void clearReports() {
        missingReported.clear();
    }

    /** Looked up on every use: an EcoEnchants reload re-registers its enchants. */
    private static Enchantment resolve(TableEntry entry) {
        Registry<Enchantment> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);
        return registry.get(entry.key());
    }

    public static boolean isBook(ItemStack item) {
        Material type = item.getType();
        return type == Material.BOOK || type == Material.ENCHANTED_BOOK || type == Material.WRITABLE_BOOK
                || type == Material.WRITTEN_BOOK || type == Material.KNOWLEDGE_BOOK;
    }

    // enchant key -> highest level the table has paid rewards for on this item; kept through removes
    private static final NamespacedKey REWARDED = new NamespacedKey("royalenchanting", "rewarded");
    private static final RoyalItemsCheck ROYALITEMS = new RoyalItemsCheck();

    static {
        // our own tag is on a book that came back out of a grindstone
        ROYALITEMS.ignoreDataFrom(List.of(REWARDED.getNamespace()));
    }

    /**
     * A plain book the table may turn into an enchanted one. Books that carry another plugin's data (a quest
     * book, a menu item, an EcoItems ingredient) are left alone, because the result is a new vanilla item.
     */
    public static boolean isPlainBook(ItemStack item) {
        if (item == null || item.getType() != Material.BOOK) {
            return false;
        }
        return ROYALITEMS.isPlain(item);
    }

    /** Every enchant registered on this server with its display name, sorted by key. */
    public static Map<NamespacedKey, String> registered() {
        Map<NamespacedKey, String> out = new TreeMap<>(Comparator.comparing(NamespacedKey::toString));
        for (Enchantment enchantment : RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)) {
            NamespacedKey key = enchantment.getKey();
            Component name = enchantment.description();
            // vanilla names are translation keys, which the server can't turn into text
            String plain = name instanceof TranslatableComponent ? ""
                    : PlainTextComponentSerializer.plainText().serialize(name).replaceAll("[&\u00a7].", "").trim();
            out.put(key, plain.isEmpty() ? Settings.prettify(key.getKey()) : plain);
        }
        return out;
    }

    /** Every table enchant that can go on this kind of item, in config order. */
    public List<Option> options(Settings settings, ItemStack item) {
        List<Option> out = new ArrayList<>();
        if (item == null || item.getType().isAir()) {
            return out;
        }
        boolean book = isBook(item);
        if (book && !(settings.booksEnabled() && isPlainBook(item))) {
            return out;
        }
        ItemStack bare = stripped(item);
        List<TableEntry> missing = new ArrayList<>();
        for (TableEntry entry : settings.entries().values()) {
            Enchantment enchantment = resolve(entry);
            if (enchantment == null && missingReported.add(entry.id())) {
                missing.add(entry);
            }
            // a book takes every enchant the table offers
            if (enchantment == null || (!book && !enchantment.canEnchantItem(bare))) {
                continue;
            }
            int tableMax = entry.costs().tableMax(enchantment.getMaxLevel(), entry.maxLevel());
            if (tableMax < 1) {
                continue;
            }
            out.add(new Option(entry, enchantment, tableMax, item.getEnchantmentLevel(enchantment)));
        }
        reportMissing(missing);
        return out;
    }

    private void reportMissing(List<TableEntry> missing) {
        if (missing.isEmpty()) {
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("EcoEnchants")) {
            // most of the shipped enchants.yml, on a server that never had EcoEnchants
            log.info("EcoEnchants is not installed or not enabled, so " + missing.size() + " enchants from enchants.yml are not"
                    + " offered: " + String.join(", ", missing.stream().map(TableEntry::id).toList()) + ".");
            return;
        }
        for (TableEntry entry : missing) {
            log.warning("enchants.yml: no enchantment is registered as " + entry.key()
                    + " (is the id right?); '" + entry.id() + "' is not offered.");
        }
    }

    // one of the item with every enchant taken off: "does this enchant fit this item at all"
    private static ItemStack stripped(ItemStack item) {
        ItemStack bare = item.clone();
        bare.setAmount(1);
        for (Enchantment e : new ArrayList<>(bare.getEnchantments().keySet())) {
            bare.removeEnchantment(e);
        }
        return bare;
    }

    /** The item's enchants that applying {@code enchantment} would replace. */
    public static Map<Enchantment, Integer> conflicts(ItemStack item, Enchantment enchantment) {
        Map<Enchantment, Integer> out = new LinkedHashMap<>();
        for (Map.Entry<Enchantment, Integer> e : item.getEnchantments().entrySet()) {
            Enchantment other = e.getKey();
            if (!other.equals(enchantment)
                    && (enchantment.conflictsWith(other) || other.conflictsWith(enchantment))) {
                out.put(other, e.getValue());
            }
        }
        return out;
    }

    /**
     * The conflicting enchants above their own max level (Smite VII from a boss book): an apply that
     * would delete one is refused. A per-entry {@code max-level} cap doesn't count here, so ordinary
     * Protection IV from a villager is still replaced as before when the table only sells up to III.
     */
    public static Map<Enchantment, Integer> conflictsAboveMax(Map<Enchantment, Integer> conflicts) {
        Map<Enchantment, Integer> out = new LinkedHashMap<>();
        for (Map.Entry<Enchantment, Integer> e : conflicts.entrySet()) {
            if (e.getValue() > e.getKey().getMaxLevel()) {
                out.put(e.getKey(), e.getValue());
            }
        }
        return out;
    }

    /** What the item's other enchants do to an apply of {@code option}. */
    public static LevelCheck.Blocks blocks(ItemStack item, Option option) {
        Map<Enchantment, Integer> conflicts = conflicts(item, option.enchantment());
        boolean aboveMax = !conflictsAboveMax(conflicts).isEmpty();
        // the level is irrelevant to the check: applied() asks canEnchantItem with the enchant taken off
        boolean incompatible = applied(item, option.enchantment(), 1) == null;
        return new LevelCheck.Blocks(aboveMax, incompatible);
    }

    /**
     * The item with {@code enchantment} at {@code level}, conflicting enchants removed; null when the
     * enchant still can't go on (an EcoEnchants type limit, required enchant or enchant-count limit).
     */
    public static ItemStack applied(ItemStack item, Enchantment enchantment, int level) {
        if (item.getType() == Material.BOOK) {
            return enchantedBook(item, enchantment, level);
        }
        ItemStack result = item.clone();
        for (Enchantment conflict : conflicts(item, enchantment).keySet()) {
            result.removeEnchantment(conflict);
        }
        result.removeEnchantment(enchantment);
        if (!enchantment.canEnchantItem(result)) {
            return null;
        }
        result.addUnsafeEnchantment(enchantment, level);
        return result;
    }

    // A new item, so a dressed book's name and lore don't stay on it; only the record of paid rewards
    // moves over, or a grindstone would turn one book into endless first-time rewards.
    private static ItemStack enchantedBook(ItemStack book, Enchantment enchantment, int level) {
        ItemStack result = new ItemStack(Material.ENCHANTED_BOOK);
        if (!(result.getItemMeta() instanceof EnchantmentStorageMeta meta)) {
            return null;
        }
        meta.addStoredEnchant(enchantment, level, true);
        PersistentDataContainer paid = book.getPersistentDataContainer()
                .get(REWARDED, PersistentDataType.TAG_CONTAINER);
        if (paid != null) {
            meta.getPersistentDataContainer().set(REWARDED, PersistentDataType.TAG_CONTAINER, paid);
        }
        result.setItemMeta(meta);
        return result;
    }

    public static ItemStack removed(ItemStack item, Enchantment enchantment) {
        ItemStack result = item.clone();
        result.removeEnchantment(enchantment);
        return result;
    }

    /** The highest level of {@code enchant} this item has earned rewards for at the table, 0 if none. */
    public static int rewardedLevel(ItemStack item, NamespacedKey enchant) {
        if (!item.hasItemMeta()) {
            return 0;
        }
        // the read-only view avoids a full meta copy
        PersistentDataContainer rewarded = item.getPersistentDataContainer()
                .get(REWARDED, PersistentDataType.TAG_CONTAINER);
        if (rewarded == null) {
            return 0;
        }
        Integer level = rewarded.get(enchant, PersistentDataType.INTEGER);
        return level == null ? 0 : level;
    }

    public static void markRewarded(ItemStack item, NamespacedKey enchant, int level) {
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        PersistentDataContainer rewarded = pdc.get(REWARDED, PersistentDataType.TAG_CONTAINER);
        if (rewarded == null) {
            rewarded = pdc.getAdapterContext().newPersistentDataContainer();
        }
        rewarded.set(enchant, PersistentDataType.INTEGER, level);
        pdc.set(REWARDED, PersistentDataType.TAG_CONTAINER, rewarded);
        item.setItemMeta(meta);
    }

    public static int bookshelfPower(Block table, int maxPower) {
        return BookshelfCounter.power(new BookshelfCounter.Probe() {
            @Override
            public boolean isProvider(int dx, int dy, int dz) {
                return Tag.ENCHANTMENT_POWER_PROVIDER.isTagged(table.getRelative(dx, dy, dz).getType());
            }

            @Override
            public boolean isTransmitter(int dx, int dy, int dz) {
                return Tag.ENCHANTMENT_POWER_TRANSMITTER.isTagged(table.getRelative(dx, dy, dz).getType());
            }
        }, maxPower);
    }

    public LevelCheck.State state(Player player, Settings settings, int power) {
        return new LevelCheck.State(skillLevel(player, settings), power, player.getLevel(), lapis(player));
    }

    public int skillLevel(Player player, Settings settings) {
        EcoSkillsHook skills = hooks.skills();
        if (skills != null) {
            OptionalInt level = skills.level(player, settings.skillId());
            if (level.isPresent()) {
                return level.getAsInt();
            }
        }
        return RewardService.parseInt(hooks.placeholders(player, settings.skillPlaceholder())).orElse(0);
    }


    private static final org.bukkit.NamespacedKey ROYALITEMS_ID = new org.bukkit.NamespacedKey("royalitems", "item_id");

    // Not by name or lore: RoyalItems dresses plain lapis and tags it royalitems:item_id = lapis_lazuli,
    // while EcoItems' enchanted lapis must not be spent as lapis.
    private static boolean isLapis(ItemStack item) {
        if (item == null || item.getType() != Material.LAPIS_LAZULI) {
            return false;
        }
        if (!item.hasItemMeta()) {
            return true;
        }
        // the read-only view: this runs for every inventory slot on every menu render
        var pdc = item.getPersistentDataContainer();
        for (org.bukkit.NamespacedKey key : pdc.getKeys()) {
            if (key.getNamespace().equals("ecoitems")) {
                return false;
            }
        }
        String royalId = pdc.get(ROYALITEMS_ID, org.bukkit.persistence.PersistentDataType.STRING);
        return royalId == null || royalId.equals("lapis_lazuli");
    }

    public static int lapis(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (isLapis(item)) {
                count += item.getAmount();
            }
        }
        return count;
    }

    /** Takes {@code amount} plain lapis; the caller has checked there is enough. */
    public static void takeLapis(Player player, int amount) {
        PlayerInventory inv = player.getInventory();
        ItemStack[] storage = inv.getStorageContents();
        int left = amount;
        for (int slot = 0; slot < storage.length && left > 0; slot++) {
            ItemStack item = storage[slot];
            if (!isLapis(item)) {
                continue;
            }
            int take = Math.min(left, item.getAmount());
            left -= take;
            if (take == item.getAmount()) {
                inv.setItem(slot, null);
            } else {
                item.setAmount(item.getAmount() - take);
                inv.setItem(slot, item);
            }
        }
    }
}
