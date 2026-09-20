package ir.mohammadhadi.enchantcore.util;

import ir.mohammadhadi.enchantcore.EnchantCore;
import org.bukkit.inventory.meta.ItemMeta;

/** Applies model-data from config to any item meta. */
public final class ModelData {
    private ModelData() {}

    /** Simple key lookup: model-data.<key> */
    public static void apply(ItemMeta meta, String key) {
        int val = EnchantCore.get().getConfig().getInt("model-data." + key, 0);
        if (val > 0) meta.setCustomModelData(val);
    }

    /**
     * Two-level lookup used for per-category books:
     *   model-data.<parentKey>.<childKey>   (specific)
     *   falls back to model-data.<fallbackKey>
     */
    public static void applyNested(ItemMeta meta, String parentKey, String childKey, String fallbackKey) {
        var cfg = EnchantCore.get().getConfig();
        int val = cfg.getInt("model-data." + parentKey + "." + childKey, 0);
        if (val <= 0) val = cfg.getInt("model-data." + fallbackKey, 0);
        if (val > 0) meta.setCustomModelData(val);
    }
}
