package ir.mohammadhadi.enchantcore.config;

import ir.mohammadhadi.enchantcore.EnchantCore;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;

import java.util.*;

public class EnchantRegistry {
    private final EnchantCore plugin;
    private final ConfigManager cfg;

    private final Map<String, EnchantDef> byId = new LinkedHashMap<>();
    private final Map<EnchantDef.Category, List<Material>> applyMap = new EnumMap<>(EnchantDef.Category.class);

    public EnchantRegistry(EnchantCore plugin, ConfigManager cfg) {
        this.plugin = plugin;
        this.cfg = cfg;
    }

    public void load() {
        byId.clear();
        applyMap.clear();

        ConfigurationSection enchSection = cfg.enchants().getConfigurationSection("enchants");
        if (enchSection != null) {
            for (String id : enchSection.getKeys(false)) {
                ConfigurationSection s = enchSection.getConfigurationSection(id);
                if (s == null) continue;
                try {
                    Object rawCat = s.get("categories");
                    if (rawCat == null) rawCat = s.get("category");
                    Set<EnchantDef.Category> cats = EnchantDef.parseCategories(rawCat);
                    String vanilla = s.getString("vanilla");
                    NamespacedKey vk = vanilla == null ? null : NamespacedKey.fromString(vanilla);
                    EnchantDef def = new EnchantDef(
                            id,
                            s.getString("name", id),
                            cats,
                            s.getInt("max", 1),
                            s.getInt("weight", 1),
                            s.getInt("min-tier", 1),
                            s.getString("description", ""),
                            s.getBoolean("custom", false),
                            vk,
                            s.getStringList("incompatible")
                    );
                    byId.put(id, def);
                } catch (Exception ex) {
                    plugin.getLogger().warning("Failed to load enchant " + id + ": " + ex.getMessage());
                }
            }
        }

        ConfigurationSection apply = cfg.books().getConfigurationSection("apply-map");
        if (apply != null) {
            for (String catName : apply.getKeys(false)) {
                EnchantDef.Category cat;
                try { cat = EnchantDef.Category.valueOf(catName); }
                catch (Exception ex) { continue; }
                List<Material> mats = new ArrayList<>();
                for (String m : apply.getStringList(catName)) {
                    try { mats.add(Material.valueOf(m)); }
                    catch (Exception ex) { plugin.getLogger().warning("Unknown material: " + m); }
                }
                applyMap.put(cat, mats);
            }
        }
    }

    public EnchantDef get(String id) { return byId.get(id); }
    public Collection<EnchantDef> all() { return byId.values(); }

    public List<EnchantDef> byCategory(EnchantDef.Category cat) {
        List<EnchantDef> out = new ArrayList<>();
        for (EnchantDef d : byId.values()) if (d.inCategory(cat)) out.add(d);
        return out;
    }

    /** Enchants unlocked at this tier. */
    public List<EnchantDef> rollable(int tier) {
        List<EnchantDef> out = new ArrayList<>();
        for (EnchantDef d : byId.values()) if (d.minTier() <= tier) out.add(d);
        return out;
    }

    public boolean canApply(EnchantDef def, Material mat) {
        for (EnchantDef.Category c : def.categories()) {
            if (c == EnchantDef.Category.UNIVERSAL) {
                for (List<Material> l : applyMap.values()) if (l.contains(mat)) return true;
                continue;
            }
            List<Material> l = applyMap.get(c);
            if (l != null && l.contains(mat)) return true;
        }
        return false;
    }
}
