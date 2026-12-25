package com.mystipixel.royalenchanting.hook;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Makes libreforge look at a player's items now instead of a tick later. Its keep-on-death effect (EcoEnchants'
 * Soulbound) only knows items from the last look, and an item that comes back out of the table for a death is
 * newer than that. Reached by reflection: {@code HolderProviderKt.forceRefreshHolders} and {@code flushHolders},
 * checked against the 2026.51 source. Older versions refresh at once and have no flush.
 */
public final class HolderRefresh {

    private final Logger log;
    private boolean warned;

    public HolderRefresh(Logger log) {
        this.log = log;
    }

    public void now(Player player) {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("libreforge");
        if (plugin == null || !plugin.isEnabled()) {
            return;
        }
        try {
            ClassLoader loader = plugin.getClass().getClassLoader();
            Class<?> dispatcher = Class.forName("com.willfp.libreforge.Dispatcher", true, loader);
            Class<?> holders = Class.forName("com.willfp.libreforge.HolderProviderKt", true, loader);
            Object target = Class.forName("com.willfp.libreforge.DispatcherKt", true, loader)
                    .getMethod("toDispatcher", Entity.class).invoke(null, player);
            List<Method> steps = new ArrayList<>();
            Method refresh = find(holders, "forceRefreshHolders", dispatcher);
            steps.add(refresh != null ? refresh : holders.getMethod("refreshHolders", dispatcher));
            Method flush = find(holders, "flushHolders", dispatcher);
            if (flush != null) {
                steps.add(flush);
            }
            for (Method step : steps) {
                step.invoke(null, target);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                log.log(Level.WARNING, "libreforge could not be told about an item from the table on a death; an"
                        + " Eco keep-on-death enchant on it may not work. (not logged again)", e);
            }
        }
    }

    private static Method find(Class<?> type, String name, Class<?> parameter) {
        try {
            return type.getMethod(name, parameter);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }
}
