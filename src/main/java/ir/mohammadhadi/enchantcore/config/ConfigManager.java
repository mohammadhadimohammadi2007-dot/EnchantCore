package ir.mohammadhadi.enchantcore.config;

import ir.mohammadhadi.enchantcore.EnchantCore;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

public class ConfigManager {
    private final EnchantCore plugin;

    private FileConfiguration main;
    private FileConfiguration enchants;
    private FileConfiguration books;
    private FileConfiguration runes;
    private FileConfiguration slots;
    private FileConfiguration tomes;
    private FileConfiguration messages;

    public ConfigManager(EnchantCore plugin) { this.plugin = plugin; }

    public void reloadAll() {
        plugin.reloadConfig();
        main = plugin.getConfig();
        enchants = load("enchants.yml");
        books = load("books.yml");
        runes = load("runes.yml");
        slots = load("slots.yml");
        tomes = load("tomes.yml");
        messages = load("messages.yml");
    }

    private FileConfiguration load(String name) {
        File f = new File(plugin.getDataFolder(), name);
        return YamlConfiguration.loadConfiguration(f);
    }

    public FileConfiguration main() { return main; }
    public FileConfiguration enchants() { return enchants; }
    public FileConfiguration books() { return books; }
    public FileConfiguration runes() { return runes; }
    public FileConfiguration slots() { return slots; }
    public FileConfiguration tomes() { return tomes; }
    public FileConfiguration messages() { return messages; }

    public String msg(String path) {
        String s = messages.getString(path);
        return s == null ? "<red>missing: " + path : s;
    }
}
