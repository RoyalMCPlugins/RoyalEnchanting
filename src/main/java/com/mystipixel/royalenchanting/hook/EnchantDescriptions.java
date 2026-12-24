package com.mystipixel.royalenchanting.hook;

import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * EcoEnchants descriptions for the GUI lore, via {@code EcoEnchantLike.getRawDescription(int, Player)}
 * (javap, EcoEnchants 2026.38). Best effort: vanilla enchants and any failure give no description.
 */
public final class EnchantDescriptions {

    private static final Method NONE;

    static {
        try {
            NONE = Object.class.getMethod("hashCode");
        } catch (NoSuchMethodException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private final Logger log;
    private final Map<Class<?>, Method> methods = new ConcurrentHashMap<>();
    // one warning per enchant per load, so a broken description doesn't flood the log on every redraw
    private final Set<String> reported = ConcurrentHashMap.newKeySet();
    // "key#level" pairs that threw, skipped until reload instead of failing again on every redraw
    private final Set<String> failed = ConcurrentHashMap.newKeySet();

    public EnchantDescriptions(Logger log) {
        this.log = log;
    }

    /** Looks the methods up again and reports failures afresh: called on reload. */
    public void clear() {
        methods.clear();
        reported.clear();
        failed.clear();
    }

    public List<String> describe(Enchantment enchantment, int level, Player player) {
        Method method = methods.computeIfAbsent(enchantment.getClass(), EnchantDescriptions::find);
        String failure = enchantment.getKey() + "#" + level;
        if (method == NONE || failed.contains(failure)) {
            return List.of();
        }
        try {
            Object result = method.invoke(enchantment, level, player);
            if (result instanceof List<?> list) {
                List<String> out = new ArrayList<>(list.size());
                for (Object line : list) {
                    out.add(String.valueOf(line));
                }
                return out;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // Only this enchant at this level goes without text. Every EcoEnchants enchant shares one
            // class, so marking the class would blank them all.
            failed.add(failure);
            if (reported.add(enchantment.getKey().toString())) {
                Throwable cause = e instanceof java.lang.reflect.InvocationTargetException ite && ite.getCause() != null
                        ? ite.getCause() : e;
                log.log(Level.WARNING, "No description for " + enchantment.getKey() + " level " + level
                        + ": " + cause, cause);
            }
        }
        return List.of();
    }

    private static Method find(Class<?> type) {
        try {
            Method m = type.getMethod("getRawDescription", int.class, Player.class);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException | RuntimeException e) {
            return NONE;
        }
    }
}
