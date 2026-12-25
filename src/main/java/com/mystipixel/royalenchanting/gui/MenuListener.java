package com.mystipixel.royalenchanting.gui;

import com.mystipixel.royalenchanting.RoyalEnchantingPlugin;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/** Opens the menu from enchanting tables, and keeps every click inside it under control. */
public final class MenuListener implements Listener {

    private final RoyalEnchantingPlugin plugin;
    private final MenuService menus;

    public MenuListener(RoyalEnchantingPlugin plugin, MenuService menus) {
        this.plugin = plugin;
        this.menus = menus;
    }

    // HIGHEST, so every protection plugin (RoyalGarden's runs at HIGH) has already denied the interaction
    // where the player may not use this table.
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.ENCHANTING_TABLE) {
            return;
        }
        if (event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        Player player = event.getPlayer();
        // Sneaking with something in hand uses the item instead of the block, as in vanilla.
        if (player.isSneaking() && (!player.getInventory().getItemInMainHand().getType().isAir()
                || !player.getInventory().getItemInOffHand().getType().isAir())) {
            return;
        }
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        if (event.getHand() != EquipmentSlot.HAND) {
            return; // the off-hand pass of the same click: the main hand already opened (or refused)
        }
        if (!player.hasPermission("royalenchanting.use")) {
            plugin.messages().send(player, "no-permission");
            return;
        }
        if (plugin.isLocked()) {
            plugin.messages().send(player, "table-unavailable");
            return;
        }
        menus.open(player, block);
    }

    // a vanilla enchanting screen reached any other way would hand out Fortune
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVanillaOpen(InventoryOpenEvent event) {
        if (event.getInventory().getType() == InventoryType.ENCHANTING
                && (plugin.isLocked() || plugin.settings().blockVanillaTable())) {
            event.setCancelled(true);
        }
    }

    // HIGHEST: decides the final cancelled state, so no later listener can let vanilla move items across.
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof EnchantMenu menu)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            event.setCancelled(true);
            return;
        }
        Inventory clicked = event.getClickedInventory();
        ClickType click = event.getClick();
        // Another plugin already refused this click (RoyalJoin pins its items this way). Nothing may go
        // into the table then, or the item would leave the inventory and come back out as a real drop.
        // The buttons and taking the item back out still work.
        boolean refusedElsewhere = event.isCancelled();
        Where where = clicked == null ? Where.OUTSIDE
                : clicked.getHolder(false) instanceof EnchantMenu ? Where.MENU : Where.OWN_INVENTORY;
        switch (decide(where, click, refusedElsewhere)) {
            case TOP_CLICK, TOP_SHIFT_CLICK -> {
                event.setCancelled(true);
                menus.clickTop(player, menu, event.getSlot(), click.isShiftClick(), !refusedElsewhere);
            }
            case INSERT -> {
                event.setCancelled(true);
                menus.insertFromInventory(player, menu, clicked, event.getSlot());
            }
            case REFUSE_INSERT -> {
                event.setCancelled(true);
                menus.refused(player);
            }
            case CANCEL -> event.setCancelled(true);
            case ALLOW -> {
                // Plain clicks in the player's own inventory are left alone: that's how items reach the
                // cursor. Already cancelled stays cancelled.
            }
        }
    }

    /** Where the click landed: the menu, the player's own inventory below it, or outside the window. */
    enum Where {
        MENU,
        OWN_INVENTORY,
        OUTSIDE
    }

    /** What a click with the menu open does. */
    enum Decision {
        TOP_CLICK,
        TOP_SHIFT_CLICK,
        INSERT,
        REFUSE_INSERT,
        CANCEL,
        ALLOW
    }

    /**
     * Inside the menu only plain and shift clicks act. A double-click arrives as LEFT, LEFT, DOUBLE_CLICK:
     * the DOUBLE_CLICK (and every other click type) does nothing, and the repeated LEFT on a level is
     * dropped by MenuService's click cooldown. In the player's own inventory a shift-click moves one item
     * in, while double-click collect and hotbar swaps could pull items across the boundary and are blocked.
     */
    static Decision decide(Where where, ClickType click, boolean refusedElsewhere) {
        if (where == Where.OUTSIDE) {
            return Decision.CANCEL;
        }
        if (where == Where.MENU) {
            if (click == ClickType.LEFT || click == ClickType.RIGHT) {
                return Decision.TOP_CLICK;
            }
            if (click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT) {
                return Decision.TOP_SHIFT_CLICK;
            }
            return Decision.CANCEL;
        }
        if (click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT) {
            return refusedElsewhere ? Decision.REFUSE_INSERT : Decision.INSERT;
        }
        if (click == ClickType.DOUBLE_CLICK || click == ClickType.NUMBER_KEY || click == ClickType.SWAP_OFFHAND) {
            return Decision.CANCEL;
        }
        return Decision.ALLOW;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof EnchantMenu)) {
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        for (int raw : event.getRawSlots()) {
            if (raw < topSize) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder(false) instanceof EnchantMenu menu
                && event.getPlayer() instanceof Player player) {
            menus.finish(player, menu);
        }
    }

    // hand the item back before quit's own close, so it is in the inventory when player data is saved
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        menus.menuOf(player).ifPresent(menu -> menus.finish(player, menu));
        menus.forget(player.getUniqueId());
    }

    // LOWEST, before anything decides what is kept: from here on the item is one the player carries, so
    // keep-on-death enchants, graves and keepInventory treat it like the rest.
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDeathFirst(PlayerDeathEvent event) {
        Player player = event.getEntity();
        ItemStack item = menus.returnForDeath(player);
        if (item == null) {
            return;
        }
        // the drops were collected before this event; vanilla leaves Curse of Vanishing out of them
        if (!event.getKeepInventory() && !item.containsEnchantment(Enchantment.VANISHING_CURSE)) {
            event.getDrops().add(item.clone());
        }
        plugin.holderRefresh().now(player);
    }

    // For an item that found no free slot. MONITOR, once keepInventory is final. Dropped directly rather than
    // via the drop list, which other listeners may have cleared. A death another plugin cancelled (duels, arenas)
    // leaves the player alive with the menu open, so the item stays in it.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        ItemStack item = menus.takeForDeath(player);
        if (item == null || item.getType().isAir()) {
            return;
        }
        if (event.getKeepInventory()) {
            Map<Integer, ItemStack> left = player.getInventory().addItem(item);
            left.values().forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
        } else if (!item.containsEnchantment(Enchantment.VANISHING_CURSE)) {
            player.getWorld().dropItemNaturally(player.getLocation(), item);
        }
    }
}
