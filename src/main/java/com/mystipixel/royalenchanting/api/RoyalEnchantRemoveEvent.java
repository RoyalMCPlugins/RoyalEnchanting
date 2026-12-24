package com.mystipixel.royalenchanting.api;

import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;

/** An enchant is about to be taken off an item. See {@link RoyalEnchantEvent}. */
public final class RoyalEnchantRemoveEvent extends RoyalEnchantEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public RoyalEnchantRemoveEvent(Player player, ItemStack before, ItemStack after, Enchantment enchantment,
                                   String enchantId, int level, int xpCost, int lapisCost, boolean paysRewards) {
        super(player, before, after, enchantment, enchantId, level, xpCost, lapisCost, paysRewards);
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
