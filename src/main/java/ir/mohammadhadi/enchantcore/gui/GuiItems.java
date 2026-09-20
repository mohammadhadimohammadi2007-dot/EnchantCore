package ir.mohammadhadi.enchantcore.gui;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Loads GUI item templates from gui.yml. */
public final class GuiItems {
    private static FileConfiguration cfg;

    private GuiItems() {}

    public static void reload(EnchantCore plugin) {
        File f = new File(plugin.getDataFolder(), "gui.yml");
        if (!f.exists()) plugin.saveResource("gui.yml", false);
        cfg = YamlConfiguration.loadConfiguration(f);
    }

    /** Build the item from gui.yml key, optionally overriding lore lines. */
    public static ItemStack of(String key) { return of(key, null); }

    public static ItemStack of(String key, List<String> loreOverride) {
        if (cfg == null) reload(EnchantCore.get());
        ConfigurationSection sec = cfg.getConfigurationSection("items." + key);
        if (sec == null) return new ItemStack(Material.STONE);
        Material mat;
        try { mat = Material.valueOf(sec.getString("material", "STONE")); }
        catch (Exception ex) { mat = Material.STONE; }
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;

        String name = sec.getString("name");
        if (name != null) meta.displayName(ItemUtil.mm(name));

        List<String> loreCfg = loreOverride != null ? loreOverride : sec.getStringList("lore");
        if (loreCfg != null && !loreCfg.isEmpty()) {
            List<net.kyori.adventure.text.Component> comps = new ArrayList<>();
            for (String l : loreCfg) comps.add(ItemUtil.mm(l));
            meta.lore(comps);
        }

        int md = sec.getInt("model-data", 0);
        if (md > 0) meta.setCustomModelData(md);

        it.setItemMeta(meta);
        return it;
    }
}
