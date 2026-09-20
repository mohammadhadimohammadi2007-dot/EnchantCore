package ir.mohammadhadi.enchantcore.tome;

import ir.mohammadhadi.enchantcore.config.ConfigManager;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import ir.mohammadhadi.enchantcore.util.ModelData;
import ir.mohammadhadi.enchantcore.util.NbtKeys;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class TomeFactory {
    private TomeFactory() {}

    public enum Type { RENEWAL, REVERSAL }

    public static ItemStack build(ConfigManager cfg, Type t) {
        ConfigurationSection sec = cfg.tomes().getConfigurationSection("tomes." + t.name());
        Material mat = Material.valueOf(sec.getString("material", "WRITTEN_BOOK"));
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;
        meta.displayName(ItemUtil.mm(sec.getString("name", t.name())));
        List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
        for (String l : sec.getStringList("lore")) lore.add(ItemUtil.mm(l));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(NbtKeys.TOME_ID, NbtKeys.STR, t.name());
        meta.getPersistentDataContainer().set(NbtKeys.TOME_UUID, NbtKeys.STR, UUID.randomUUID().toString());
        ModelData.apply(meta, "tome-" + t.name().toLowerCase());
        it.setItemMeta(meta);
        return it;
    }

    public static Type typeOf(ItemStack it) {
        if (it == null) return null;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return null;
        String id = meta.getPersistentDataContainer().get(NbtKeys.TOME_ID, NbtKeys.STR);
        if (id == null) return null;
        try { return Type.valueOf(id); } catch (Exception ex) { return null; }
    }

    public static ItemStack ash(ConfigManager cfg) {
        ConfigurationSection sec = cfg.tomes().getConfigurationSection("ash");
        Material mat = Material.valueOf(sec.getString("material", "GUNPOWDER"));
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;
        meta.displayName(ItemUtil.mm(sec.getString("name", "Ashes o' Enchanting")));
        List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
        for (String l : sec.getStringList("lore")) lore.add(ItemUtil.mm(l));
        meta.lore(lore);
        // Use a stable marker byte instead of a per-item UUID so ashes stack together.
        meta.getPersistentDataContainer().set(NbtKeys.ASH_UUID, NbtKeys.BYTE, (byte) 1);
        ModelData.apply(meta, "ash");
        it.setItemMeta(meta);
        return it;
    }

    public static boolean isAsh(ItemStack it) {
        if (it == null) return false;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().has(NbtKeys.ASH_UUID);
    }
}
