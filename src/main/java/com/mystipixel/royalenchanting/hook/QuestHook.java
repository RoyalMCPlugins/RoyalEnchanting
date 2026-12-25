package com.mystipixel.royalenchanting.hook;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.util.Vector;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * Lets "enchant an item" tasks count enchants from the table.
 *
 * <p>EnchantItemEvent is not fired for the whole server: EcoSkills and EcoJobs would pay a second time next to
 * our own rewards, and EcoEnchants would roll extra enchants. Only the quest plugins named in config.yml get it,
 * and libreforge (EcoQuests, EcoBattlepass) gets its {@code enchant_item} trigger without any item effects.
 *
 * <p>libreforge is reached by reflection. Names checked against the 2026.51 source:
 * <pre>
 *   com.willfp.libreforge.triggers.impl.TriggerEnchantItem.INSTANCE
 *   com.willfp.libreforge.triggers.Trigger.dispatch(Dispatcher, TriggerData, Collection, boolean)
 *   com.willfp.libreforge.DispatcherKt.toDispatcher(Entity) -> Dispatcher
 * </pre>
 */
public final class QuestHook implements Listener {

    private static final String LIBREFORGE = "libreforge";

    private final Plugin plugin;
    private final Logger log;
    private final Set<String> reported = new HashSet<>();
    private Libreforge libreforge;
    private boolean counting;

    public QuestHook(Plugin plugin) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
    }

    /** Finds libreforge, again after a reload. */
    public void detect() {
        reported.clear();
        HandlerList.unregisterAll(this);
        libreforge = Libreforge.find(this::reportOnce);
        if (libreforge != null) {
            holdBackPay("EcoSkills", "com.willfp.ecoskills.api.event.PlayerSkillXPGainEvent", "setGainedXP");
            holdBackPay("EcoJobs", "com.willfp.ecojobs.api.event.PlayerJobExpGainEvent", "setAmount");
        }
    }

    /** What the player enchanted: the item before, and the enchant that went on it. */
    public record Enchanted(Block table, ItemStack before, Enchantment enchantment, int level, int xpLevels) {
    }

    /** Counts one finished enchant. Never throws: the enchant is already paid for. */
    public void count(Player player, Enchanted what, Collection<String> plugins) {
        EnchantItemEvent event;
        try {
            event = event(player, what);
        } catch (RuntimeException | LinkageError e) {
            reportOnce("event", "Enchants at the table can't be counted for quests.", e);
            return;
        }
        for (RegisteredListener listener : EnchantItemEvent.getHandlerList().getRegisteredListeners()) {
            Plugin owner = listener.getPlugin();
            if (!owner.isEnabled() || owner.getName().equalsIgnoreCase(LIBREFORGE)
                    || plugins.stream().noneMatch(owner.getName()::equalsIgnoreCase)) {
                continue;
            }
            try {
                listener.callEvent(event);
            } catch (Exception | LinkageError e) {
                reportOnce(owner.getName(), owner.getName() + " could not count an enchant from the table.", e);
            }
        }
        if (libreforge != null) {
            counting = true;
            try {
                // its own event: a quest plugin above may have cancelled or emptied the first one
                libreforge.trigger(player, event(player, what), what);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                Throwable cause = e instanceof InvocationTargetException && e.getCause() != null ? e.getCause() : e;
                reportOnce(LIBREFORGE, "Eco quest plugins could not count an enchant from the table.", cause);
            } finally {
                counting = false;
            }
        }
    }

    private static EnchantItemEvent event(Player player, Enchanted what) {
        Block block = what.table() != null ? what.table() : player.getLocation().getBlock();
        Map<Enchantment, Integer> enchants = new HashMap<>();
        enchants.put(what.enchantment(), what.level());
        return new EnchantItemEvent(player, player.getOpenInventory(), block, what.before().clone(),
                what.xpLevels(), enchants, what.enchantment(), what.level(), 0);
    }

    /**
     * EcoSkills and EcoJobs count the same trigger. The table pays them itself (rewards in config.yml), so what
     * they would add for this trigger is refused. XP that a finished quest gives in the same moment is not.
     */
    private void holdBackPay(String owner, String eventName, String setter) {
        Plugin target = Bukkit.getPluginManager().getPlugin(owner);
        if (target == null || !target.isEnabled()) {
            return;
        }
        try {
            Class<? extends Event> type = Class.forName(eventName, true, target.getClass().getClassLoader())
                    .asSubclass(Event.class);
            Method amount = type.getMethod(setter, double.class);
            Bukkit.getPluginManager().registerEvent(type, this, EventPriority.LOWEST, (listener, event) -> {
                if (counting && event instanceof Cancellable gain && fromCounter()) {
                    gain.setCancelled(true);
                    try {
                        amount.invoke(event, 0.0); // EcoSkills' action bar adds up cancelled gains too
                    } catch (ReflectiveOperationException e) {
                        reportOnce(owner, "The XP shown by " + owner + " may be too high.", e);
                    }
                }
            }, plugin, true);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // without this the enchant would pay twice, so rather count nothing
            libreforge = null;
            reportOnce(owner, "This version of " + owner + " is not supported for counting enchants; Eco quest"
                    + " plugins don't count enchants from the table.", e);
        }
    }

    // SkillXPAccumulator and JobXPAccumulator are what the trigger feeds. A quest's reward doesn't pass them, and
    // a job that pays for finishing a quest is reached through a second trigger.
    private static boolean fromCounter() {
        List<StackWalker.StackFrame> frames = StackWalker.getInstance().walk(Stream::toList);
        return frames.stream().anyMatch(f -> isPayCounter(f.getClassName()))
                && frames.stream().filter(QuestHook::isDispatch).count() <= 1;
    }

    private static boolean isDispatch(StackWalker.StackFrame frame) {
        return frame.getMethodName().equals("dispatchOnEffects")
                && frame.getClassName().equals("com.willfp.libreforge.triggers.Trigger");
    }

    private static boolean isPayCounter(String className) {
        return (className.startsWith("com.willfp.ecoskills.") || className.startsWith("com.willfp.ecojobs."))
                && className.contains("Accumulator");
    }

    private void reportOnce(String key, String message, Throwable cause) {
        if (reported.add(key)) {
            log.log(Level.WARNING, message + " (not logged again until a reload)", cause);
        }
    }

    @FunctionalInterface
    private interface Report {
        void send(String key, String message, Throwable cause);
    }

    private record Libreforge(Object trigger, Method dispatch, Method toDispatcher, Constructor<?> data,
                              Class<?> dispatcherType, Object noHolder) {

        static Libreforge find(Report report) {
            Plugin plugin = Bukkit.getPluginManager().getPlugin(LIBREFORGE);
            if (plugin == null || !plugin.isEnabled()) {
                return null;
            }
            try {
                ClassLoader loader = plugin.getClass().getClassLoader();
                Object trigger = type(loader, "triggers.impl.TriggerEnchantItem").getField("INSTANCE").get(null);
                Class<?> dispatcher = type(loader, "Dispatcher");
                Class<?> data = type(loader, "triggers.TriggerData");
                Class<?> holder = type(loader, "ProvidedHolder");
                return new Libreforge(trigger,
                        type(loader, "triggers.Trigger").getMethod("dispatch", dispatcher, data,
                                Collection.class, boolean.class),
                        type(loader, "DispatcherKt").getMethod("toDispatcher", Entity.class),
                        constructor(data, dispatcher, holder), dispatcher,
                        type(loader, "EmptyProvidedHolder").getField("INSTANCE").get(null));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                report.send(LIBREFORGE, "This version of libreforge is not supported for counting enchants; Eco quest"
                        + " plugins don't count enchants from the table.", e);
                return null;
            }
        }

        private static Class<?> type(ClassLoader loader, String name) throws ClassNotFoundException {
            return Class.forName("com.willfp.libreforge." + name, true, loader);
        }

        // the one without Kotlin's marker parameters: every parameter is something we can fill
        private static Constructor<?> constructor(Class<?> data, Class<?> dispatcher, Class<?> holder)
                throws NoSuchMethodException {
            Constructor<?> best = null;
            for (Constructor<?> c : data.getConstructors()) {
                boolean known = c.getParameterCount() > 0;
                for (Class<?> p : c.getParameterTypes()) {
                    known &= p == dispatcher || p == holder || p == double.class
                            || Entity.class.isAssignableFrom(p) || p == Block.class || p == Event.class
                            || p == Location.class || p == Vector.class || p == ItemStack.class || p == String.class;
                }
                if (known && (best == null || c.getParameterCount() > best.getParameterCount())) {
                    best = c;
                }
            }
            if (best == null) {
                throw new NoSuchMethodException("TriggerData constructor");
            }
            return best;
        }

        void trigger(Player player, EnchantItemEvent event, Enchanted what) throws ReflectiveOperationException {
            Object dispatcher = toDispatcher.invoke(null, player);
            Class<?>[] types = data.getParameterTypes();
            Object[] values = new Object[types.length];
            boolean valueSet = false;
            for (int i = 0; i < types.length; i++) {
                Class<?> p = types[i];
                if (p == dispatcherType) {
                    values[i] = dispatcher;
                } else if (p == Player.class) {
                    values[i] = player;
                } else if (p == Event.class) {
                    values[i] = event;
                } else if (p == Location.class) {
                    values[i] = player.getLocation();
                } else if (p == Vector.class) {
                    values[i] = player.getVelocity();
                } else if (p == ItemStack.class) {
                    values[i] = event.getItem();
                } else if (p == double.class) {
                    values[i] = valueSet ? 1.0 : (double) what.xpLevels();
                    valueSet = true;
                } else if (p.isInstance(noHolder)) {
                    values[i] = noHolder;
                }
            }
            // no holders, so no item effect runs; tasks listen to the trigger itself. Two enchants of the same
            // item within a tick are both real.
            dispatch.invoke(trigger, dispatcher, data.newInstance(values), List.of(), true);
        }
    }
}
