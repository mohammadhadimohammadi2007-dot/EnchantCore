package ir.mohammadhadi.enchantcore;

import ir.mohammadhadi.enchantcore.anvil.AnvilListener;
import ir.mohammadhadi.enchantcore.book.CategoryBookFactory;
import ir.mohammadhadi.enchantcore.command.EcTabCompleter;
import ir.mohammadhadi.enchantcore.config.ConfigManager;
import ir.mohammadhadi.enchantcore.config.EnchantRegistry;
import ir.mohammadhadi.enchantcore.enchant.CustomEnchantEngine;
import ir.mohammadhadi.enchantcore.gui.EnchantIndexGui;
import ir.mohammadhadi.enchantcore.gui.GuiItems;
import ir.mohammadhadi.enchantcore.gui.TableRootGui;
import ir.mohammadhadi.enchantcore.npc.PebbleGui;
import ir.mohammadhadi.enchantcore.npc.PhineasGui;
import ir.mohammadhadi.enchantcore.slot.CraftListener;
import ir.mohammadhadi.enchantcore.slot.SlotService;
import ir.mohammadhadi.enchantcore.table.TableInteractListener;
import ir.mohammadhadi.enchantcore.table.TableService;
import ir.mohammadhadi.enchantcore.table.VanillaTableListener;
import ir.mohammadhadi.enchantcore.util.NbtKeys;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

public final class EnchantCore extends JavaPlugin {

    private static EnchantCore instance;
    private ConfigManager configManager;
    private EnchantRegistry enchantRegistry;
    private SlotService slotService;
    private TableService tableService;

    public static EnchantCore get() { return instance; }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        saveDefault("enchants.yml");
        saveDefault("books.yml");
        saveDefault("runes.yml");
        saveDefault("slots.yml");
        saveDefault("tomes.yml");
        saveDefault("messages.yml");
        saveDefault("gui.yml");

        NbtKeys.init(this);
        CategoryBookFactory.init(this);
        GuiItems.reload(this);

        this.configManager = new ConfigManager(this);
        this.configManager.reloadAll();

        this.enchantRegistry = new EnchantRegistry(this, configManager);
        this.enchantRegistry.load();

        this.slotService = new SlotService(this, configManager);
        this.tableService = new TableService(this, configManager, enchantRegistry);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new CraftListener(this, slotService), this);
        pm.registerEvents(new TableInteractListener(this, tableService), this);
        pm.registerEvents(new TableRootGui.Listener(this), this);
        pm.registerEvents(new EnchantIndexGui.Listener(this), this);
        pm.registerEvents(new VanillaTableListener(this, configManager, enchantRegistry), this);
        pm.registerEvents(new AnvilListener(this, slotService, enchantRegistry, configManager), this);
        pm.registerEvents(new PebbleGui.Listener(this, configManager), this);
        pm.registerEvents(new PhineasGui.Listener(this, configManager), this);
        pm.registerEvents(new CustomEnchantEngine(this, enchantRegistry), this);
        pm.registerEvents(new ir.mohammadhadi.enchantcore.shatter.ShatteredItemListener(this, configManager), this);
        pm.registerEvents(new ir.mohammadhadi.enchantcore.soul.SoulCollectorListener(this, configManager), this);

        var cmd = getCommand("enchantcore");
        if (cmd != null) cmd.setTabCompleter(new EcTabCompleter(this));

        getLogger().info("EnchantCore enabled.");
    }

    @Override
    public void onDisable() {
        getLogger().info("EnchantCore disabled.");
    }

    private void saveDefault(String name) {
        if (!new java.io.File(getDataFolder(), name).exists()) {
            saveResource(name, false);
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String label, @NotNull String[] args) {
        if (!cmd.getName().equalsIgnoreCase("enchantcore")) return false;
        if (!sender.hasPermission("enchantcore.admin")) {
            sender.sendMessage("§cNo permission.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§b/ec §7<reload|give|pebble|phineas|slots>");
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "reload" -> {
                reloadConfig();
                configManager.reloadAll();
                enchantRegistry.load();
                GuiItems.reload(this);
                sender.sendMessage("§aReloaded.");
            }
            case "pebble" -> {
                if (sender instanceof Player p) PebbleGui.open(this, p);
                else sender.sendMessage("§cPlayer only.");
            }
            case "phineas" -> {
                if (sender instanceof Player p) PhineasGui.open(this, p);
                else sender.sendMessage("§cPlayer only.");
            }
            case "give" -> ir.mohammadhadi.enchantcore.command.GiveCommand.run(this, enchantRegistry, sender, args);
            case "slots" -> {
                if (sender instanceof Player p) {
                    int m = slotService.getMaxSlots(p.getInventory().getItemInMainHand());
                    int u = slotService.getUsedSlots(p.getInventory().getItemInMainHand());
                    sender.sendMessage("§bSlots: §f" + u + "§7/§f" + m);
                } else sender.sendMessage("§cPlayer only.");
            }
            default -> sender.sendMessage("§cUnknown.");
        }
        return true;
    }

    public ConfigManager configManager() { return configManager; }
    public EnchantRegistry enchantRegistry() { return enchantRegistry; }
    public SlotService slotService() { return slotService; }
    public TableService tableService() { return tableService; }
}
