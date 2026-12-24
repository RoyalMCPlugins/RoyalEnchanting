package com.mystipixel.royalenchanting.hook;

import com.mystipixel.royalcommon.hooks.EconGuardReporter;
import com.mystipixel.royalcommon.hooks.VaultEconomy;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.logging.Logger;

/**
 * The optional integrations, detected on enable and on reload. Every accessor copes with the plugin
 * being absent; nothing here is required to open the table.
 */
public final class Hooks {

    private final Logger log;
    private EcoSkillsHook skills;
    private EcoJobsHook jobs;
    private boolean papi;
    private final VaultEconomy economy;
    private final EconGuardReporter econGuard;

    public Hooks(Plugin plugin) {
        this.log = plugin.getLogger();
        this.economy = new VaultEconomy(plugin);
        this.econGuard = new EconGuardReporter(log);
    }

    public void detect() {
        this.skills = EcoSkillsHook.create(log);
        this.jobs = EcoJobsHook.create(log);
        this.papi = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
        economy.isReady(); // names the economy in the log when there already is one
        log.info("Hooks: EcoSkills " + state(skills != null) + ", EcoJobs " + state(jobs != null)
                + ", PlaceholderAPI " + state(papi) + ", Vault " + state(Bukkit.getPluginManager().isPluginEnabled("Vault"))
                + ", EconGuard " + state(econGuard.isPresent())
                + ", EcoEnchants " + state(Bukkit.getPluginManager().isPluginEnabled("EcoEnchants")));
    }

    private static String state(boolean on) {
        return on ? "found" : "not found";
    }

    public EcoSkillsHook skills() {
        return skills;
    }

    public EcoJobsHook jobs() {
        return jobs;
    }

    /** Tells EconGuard about enchanter job money. Does nothing when EconGuard is missing. */
    public void reportJobPay(Player player, double amount) {
        econGuard.record(player.getUniqueId(), player.getName(), "other", "enchanting_job", amount, true,
                Double.NaN, null, null, null, null);
    }

    public boolean hasPlaceholderApi() {
        return papi;
    }

    /** Resolves PlaceholderAPI placeholders when it is installed; otherwise returns the text unchanged. */
    public String placeholders(Player player, String text) {
        if (!papi || text == null || text.indexOf('%') < 0) {
            return text;
        }
        try {
            return PlaceholderAPI.setPlaceholders(player, text);
        } catch (RuntimeException | LinkageError e) {
            return text;
        }
    }

    /** Pays through Vault. False when there is no economy or it refused. */
    public boolean deposit(OfflinePlayer player, double amount) {
        return economy.isReady() && economy.deposit(player, amount);
    }
}
