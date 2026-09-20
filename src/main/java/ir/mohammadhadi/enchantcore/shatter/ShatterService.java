package ir.mohammadhadi.enchantcore.shatter;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import ir.mohammadhadi.enchantcore.util.NbtKeys;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;

import java.util.ArrayList;
import java.util.List;

public final class ShatterService {
    private ShatterService() {}

    public static boolean isShattered(ItemStack it) {
        if (it == null) return false;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().getOrDefault(NbtKeys.SHATTERED, NbtKeys.BYTE, (byte) 0) == 1;
    }

    public static void markShattered(ItemStack it) {
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(NbtKeys.SHATTERED, NbtKeys.BYTE, (byte) 1);
        List<Component> lore = meta.lore();
        if (lore == null) lore = new ArrayList<>();
        lore.add(ItemUtil.mm("<dark_red><italic>Shattered — repair at Fracture Forge.</italic>"));
        meta.lore(lore);

        // Model data swap (optional, driven by config)
        int shatteredMd = EnchantCore.get().getConfig().getInt("shatter.shattered-model-data", 0);
        if (shatteredMd > 0) {
            int original = meta.hasCustomModelData() ? meta.getCustomModelData() : 0;
            pdc.set(NbtKeys.ORIGINAL_MODEL_DATA, NbtKeys.INT, original);
            meta.setCustomModelData(shatteredMd);
        }
        it.setItemMeta(meta);
    }

    public static void clearShattered(ItemStack it) {
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.remove(NbtKeys.SHATTERED);
        pdc.remove(NbtKeys.REPAIR_READY_AT);
        List<Component> lore = meta.lore();
        if (lore != null) {
            lore.removeIf(c -> c.toString().contains("Shattered"));
            meta.lore(lore);
        }
        // Restore original model data if we replaced it
        if (pdc.has(NbtKeys.ORIGINAL_MODEL_DATA, NbtKeys.INT)) {
            int original = pdc.getOrDefault(NbtKeys.ORIGINAL_MODEL_DATA, NbtKeys.INT, 0);
            pdc.remove(NbtKeys.ORIGINAL_MODEL_DATA);
            if (original > 0) meta.setCustomModelData(original);
            else meta.setCustomModelData(null);
        }
        it.setItemMeta(meta);
    }

    public static boolean hasProtection(ItemStack it) {
        if (it == null) return false;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().getOrDefault(NbtKeys.PROTECTION, NbtKeys.BYTE, (byte) 0) == 1;
    }

    public static void setProtection(ItemStack it, boolean has) {
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return;
        if (has) meta.getPersistentDataContainer().set(NbtKeys.PROTECTION, NbtKeys.BYTE, (byte) 1);
        else meta.getPersistentDataContainer().remove(NbtKeys.PROTECTION);
        it.setItemMeta(meta);
    }
}
