package ir.mohammadhadi.enchantcore.soul;

import ir.mohammadhadi.enchantcore.config.ConfigManager;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import ir.mohammadhadi.enchantcore.util.NbtKeys;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class SoulFactory {
    private SoulFactory() {}

    /**
     * Build a Soul item for a given mob. Each mob's material / model-data / name / lore
     * come from its own `soul-collector.mobs.<TYPE>` section. Any missing field is
     * inherited from `soul-collector.default`.
     */
    public static ItemStack build(ConfigManager cfg, EntityType type) {
        ConfigurationSection def  = cfg.main().getConfigurationSection("soul-collector.default");
        ConfigurationSection mob  = cfg.main().getConfigurationSection("soul-collector.mobs." + type.name());

        String matName = pick(mob, def, "material", "GHAST_TEAR");
        Material mat = Material.matchMaterial(matName);
        if (mat == null) mat = Material.GHAST_TEAR;

        int modelData = pickInt(mob, def, "model-data", 0);
        String nameFmt = pick(mob, def, "name", "<gradient:#dd88ff:#88aaff>Soul of <mob></gradient>");
        List<String> loreFmt = pickStringList(mob, def, "lore");

        String pretty = pretty(type.name());

        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;

        meta.displayName(ItemUtil.mm(nameFmt.replace("<mob>", pretty)));

        if (!loreFmt.isEmpty()) {
            List<Component> lore = new ArrayList<>(loreFmt.size());
            for (String l : loreFmt) lore.add(ItemUtil.mm(l.replace("<mob>", pretty)));
            meta.lore(lore);
        }

        if (modelData > 0) meta.setCustomModelData(modelData);

        meta.getPersistentDataContainer().set(NbtKeys.SOUL_MOB, NbtKeys.STR, type.name());
        it.setItemMeta(meta);
        return it;
    }

    public static boolean isSoul(ItemStack it) {
        if (it == null) return false;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().has(NbtKeys.SOUL_MOB, NbtKeys.STR);
    }

    public static EntityType mobOf(ItemStack it) {
        if (!isSoul(it)) return null;
        String s = it.getItemMeta().getPersistentDataContainer().get(NbtKeys.SOUL_MOB, NbtKeys.STR);
        if (s == null) return null;
        try { return EntityType.valueOf(s); } catch (Exception ex) { return null; }
    }

    private static String pick(ConfigurationSection mob, ConfigurationSection def, String key, String fallback) {
        if (mob != null && mob.isString(key)) return mob.getString(key, fallback);
        if (def != null && def.isString(key)) return def.getString(key, fallback);
        return fallback;
    }

    private static int pickInt(ConfigurationSection mob, ConfigurationSection def, String key, int fallback) {
        if (mob != null && mob.contains(key)) return mob.getInt(key, fallback);
        if (def != null && def.contains(key)) return def.getInt(key, fallback);
        return fallback;
    }

    private static List<String> pickStringList(ConfigurationSection mob, ConfigurationSection def, String key) {
        if (mob != null && mob.isList(key)) return mob.getStringList(key);
        if (def != null && def.isList(key)) return def.getStringList(key);
        return List.of();
    }

    private static String pretty(String name) {
        String[] parts = name.toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isEmpty()) continue;
            if (i > 0) sb.append(' ');
            sb.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
        }
        return sb.toString();
    }
}
