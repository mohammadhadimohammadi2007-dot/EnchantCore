package ir.mohammadhadi.enchantcore.rune;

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

public final class RuneFactory {
    private RuneFactory() {}

    public enum Type { POWER, SLOT, PROTECTION }

    public static ItemStack build(ConfigManager cfg, Type t) {
        ConfigurationSection sec = cfg.runes().getConfigurationSection("runes." + t.name());
        if (sec == null) return null;
        Material mat = Material.valueOf(sec.getString("material", "AMETHYST_SHARD"));
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;
        meta.displayName(ItemUtil.mm(sec.getString("name", t.name())));
        List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
        for (String l : sec.getStringList("lore")) lore.add(ItemUtil.mm(l));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(NbtKeys.RUNE_ID, NbtKeys.STR, t.name());
        meta.getPersistentDataContainer().set(NbtKeys.RUNE_UUID, NbtKeys.STR, UUID.randomUUID().toString());
        ModelData.apply(meta, "rune-" + t.name().toLowerCase());
        it.setItemMeta(meta);
        return it;
    }

    public static Type typeOf(ItemStack it) {
        if (it == null) return null;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return null;
        String id = meta.getPersistentDataContainer().get(NbtKeys.RUNE_ID, NbtKeys.STR);
        if (id == null) return null;
        try { return Type.valueOf(id); } catch (Exception ex) { return null; }
    }
}
