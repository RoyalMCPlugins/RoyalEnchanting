package com.mystipixel.royalenchanting.hook;

import org.bukkit.Bukkit;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * EcoEnchants descriptions for the GUI lore, via {@code EcoEnchantLike.getRawDescription(int, Player)}.
 * Up to EcoEnchants 2026.38 the registered enchantment has that method itself. In 2026.51 eco registers a
 * wrapper, and the EcoEnchants object is behind {@code CustomEnchantments.getCustomEnchantment}.
 * Best effort: vanilla enchants and any failure give no description.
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
    // eco's CustomEnchantments.getCustomEnchantment, NONE without it, null until looked up
    private Method unwrap;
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
        unwrap = null;
        methods.clear();
        reported.clear();
        failed.clear();
    }

    public List<String> describe(Enchantment enchantment, int level, Player player) {
        Object source = enchantment;
        Method method = methods.computeIfAbsent(source.getClass(), EnchantDescriptions::find);
        if (method == NONE) {
            source = custom(enchantment);
            method = source == null ? NONE : methods.computeIfAbsent(source.getClass(), EnchantDescriptions::find);
        }
        String failure = enchantment.getKey() + "#" + level;
        if (method == NONE || failed.contains(failure)) {
            return List.of();
        }
        try {
            Object result = method.invoke(source, level, player);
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

    /** The EcoEnchants object behind eco's wrapper, null for a vanilla enchant or an eco without wrappers. */
    private Object custom(Enchantment enchantment) {
        if (unwrap == null) {
            unwrap = findUnwrap();
        }
        if (unwrap == NONE) {
            return null;
        }
        try {
            return unwrap.invoke(null, enchantment);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static Method findUnwrap() {
        Plugin eco = Bukkit.getPluginManager().getPlugin("eco");
        if (eco == null) {
            return NONE;
        }
        try {
            return Class.forName("com.willfp.eco.core.enchant.CustomEnchantments", true, eco.getClass().getClassLoader())
                    .getMethod("getCustomEnchantment", Enchantment.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            return NONE;
        }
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
