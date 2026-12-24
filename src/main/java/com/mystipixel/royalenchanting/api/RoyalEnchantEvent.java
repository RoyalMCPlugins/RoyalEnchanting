package com.mystipixel.royalenchanting.api;

import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Fired on the main thread when a player has clicked a level at the table, every check has passed and
 * nothing has been charged yet. Cancel it to stop the change: nothing is charged and the item is left
 * as it was. A listener at MONITOR that sees it not cancelled can count it as done, as long as no listener
 * closes the menu or takes the player's XP or lapis: the change is then dropped without a cancel, so cancel
 * the event instead of doing that.
 *
 * <p>The items are copies: changing them changes nothing at the table.
 */
public abstract class RoyalEnchantEvent extends PlayerEvent implements Cancellable {

    private final ItemStack before;
    private final ItemStack after;
    private final Enchantment enchantment;
    private final String enchantId;
    private final int level;
    private final int xpCost;
    private final int lapisCost;
    private final boolean paysRewards;
    private boolean cancelled;

    protected RoyalEnchantEvent(Player player, ItemStack before, ItemStack after, Enchantment enchantment,
                                String enchantId, int level, int xpCost, int lapisCost, boolean paysRewards) {
        super(player);
        this.before = before.clone();
        this.after = after.clone();
        this.enchantment = enchantment;
        this.enchantId = enchantId;
        this.level = level;
        this.xpCost = xpCost;
        this.lapisCost = lapisCost;
        this.paysRewards = paysRewards;
    }

    /** The item as it is in the table now. */
    public ItemStack getItemBefore() {
        return before.clone();
    }

    /** The item as it will be if the event goes through. */
    public ItemStack getItemAfter() {
        return after.clone();
    }

    public Enchantment getEnchantment() {
        return enchantment;
    }

    /** The entry's id in enchants.yml. */
    public String getEnchantId() {
        return enchantId;
    }

    /** The level clicked: the level put on for an apply, the level taken off for a remove. */
    public int getLevel() {
        return level;
    }

    public int getXpCost() {
        return xpCost;
    }

    public int getLapisCost() {
        return lapisCost;
    }

    /** Whether the table's skill and job rewards will be paid for this one. */
    public boolean paysRewards() {
        return paysRewards;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }
}
