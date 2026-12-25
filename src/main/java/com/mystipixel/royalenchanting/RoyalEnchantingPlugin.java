package com.mystipixel.royalenchanting;

import com.mystipixel.royalcommon.config.BadYamlException;
import com.mystipixel.royalcommon.config.ConfigFile;
import com.mystipixel.royalcommon.config.MissingKeys;
import com.mystipixel.royalcommon.util.StartupLock;
import com.mystipixel.royalenchanting.command.RoyalEnchantingCommand;
import com.mystipixel.royalenchanting.config.EnchantImport;
import com.mystipixel.royalenchanting.config.Settings;
import com.mystipixel.royalenchanting.gui.MenuListener;
import com.mystipixel.royalenchanting.gui.MenuService;
import com.mystipixel.royalenchanting.hook.EnchantDescriptions;
import com.mystipixel.royalenchanting.hook.HolderRefresh;
import com.mystipixel.royalenchanting.hook.Hooks;
import com.mystipixel.royalenchanting.hook.QuestHook;
import com.mystipixel.royalenchanting.message.MessageManager;
import com.mystipixel.royalenchanting.reward.RewardService;
import com.mystipixel.royalenchanting.table.TableService;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.List;

public final class RoyalEnchantingPlugin extends JavaPlugin {

    private ConfigFile config;
    private ConfigFile enchants;
    private StartupLock lock;
    private Settings settings; // null only while locked
    private MessageManager messages;
    private Hooks hooks;
    private TableService table;
    private RewardService rewards;
    private EnchantDescriptions descriptions;
    private MenuService menus;
    private QuestHook quests;
    private HolderRefresh holderRefresh;

    @Override
    public void onEnable() {
        this.config = ConfigFile.of(this, "config.yml").build();
        // a list file: an enchant the owner deleted must not come back from the jar
        this.enchants = ConfigFile.of(this, "enchants.yml").defaultsFromJar(false).build();
        this.lock = new StartupLock(this);
        this.messages = new MessageManager(this);
        this.hooks = new Hooks(this);
        this.table = new TableService(getLogger(), hooks);
        this.rewards = new RewardService(getLogger(), hooks);
        this.descriptions = new EnchantDescriptions(getLogger());
        this.quests = new QuestHook(this);
        this.holderRefresh = new HolderRefresh(getLogger());
        this.menus = new MenuService(this);
        try {
            config.load();
            enchants.load();
            addNewSettings();
            readSettings();
        } catch (BadYamlException broken) {
            // Not disabled: without this plugin the vanilla table would open and roll Fortune and Looting.
            lock.lock(broken.getMessage());
        }
        hooks.detect();
        // once every plugin is up: libreforge comes with whichever Eco plugin loads first
        getServer().getScheduler().runTask(this, quests::detect);

        getServer().getPluginManager().registerEvents(new MenuListener(this, menus), this);
        PluginCommand command = getCommand("royalenchanting");
        if (command != null) {
            RoyalEnchantingCommand executor = new RoyalEnchantingCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
        if (!isLocked()) {
            getLogger().info("RoyalEnchanting enabled with " + settings.entries().size() + " table enchants.");
        }
    }

    @Override
    public void onDisable() {
        if (menus != null) {
            menus.closeAll();
        }
    }

    /**
     * Reads the three files again. A file that doesn't parse keeps its last good copy, and {@code sender} is
     * told which one and why.
     *
     * @return true when all three were read
     */
    public boolean reload(CommandSender sender) {
        boolean text = messages.reload(sender);
        boolean files = ConfigFile.reloadAll(sender, config, enchants);
        if (isLocked() && !files) {
            return false; // nothing good to run on yet
        }
        readSettings();
        lock.unlock();
        hooks.detect();
        quests.detect();
        table.clearReports();
        rewards.clearReports();
        descriptions.clear();
        menus.refreshAll();
        return text && files;
    }

    /** Adds the enchants enchants.yml doesn't list yet, switched off. Returns the ids added. */
    public List<String> importEnchants() throws BadYamlException, IOException {
        return EnchantImport.run(enchants.file(), TableService.registered(), settings.blocked());
    }

    private void readSettings() {
        this.settings = new Settings(config.yaml(), enchants.yaml(), getLogger());
    }

    private void addNewSettings() throws BadYamlException {
        try {
            MissingKeys.Result added = MissingKeys.in(config).apply();
            if (!added.keys().isEmpty()) {
                getLogger().info("Added new settings to config.yml: " + String.join(", ", added.keys())
                        + " (backup: " + added.backup().getName() + ").");
            }
        } catch (IOException e) {
            getLogger().warning("New settings could not be added to config.yml (" + e.getMessage()
                    + "); their defaults are used.");
        }
    }

    /** True while config.yml or enchants.yml has never loaded: every table stays shut. */
    public boolean isLocked() {
        return lock.isLocked();
    }

    public Settings settings() {
        return settings;
    }

    public MessageManager messages() {
        return messages;
    }

    public TableService table() {
        return table;
    }

    public RewardService rewards() {
        return rewards;
    }

    public MenuService menus() {
        return menus;
    }

    public QuestHook quests() {
        return quests;
    }

    public HolderRefresh holderRefresh() {
        return holderRefresh;
    }

    public EnchantDescriptions descriptions() {
        return descriptions;
    }
}
