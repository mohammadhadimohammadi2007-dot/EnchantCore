package ir.mohammadhadi.enchantcore.config;

import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public record EnchantDef(
        String id,
        String displayName,
        Set<Category> categories,
        int maxLevel,
        int weight,
        int minTier,
        String description,
        boolean custom,
        NamespacedKey vanillaKey,
        List<String> incompatible
) {
    public Enchantment vanillaEnchant() {
        if (custom || vanillaKey == null) return null;
        return org.bukkit.Registry.ENCHANTMENT.get(vanillaKey);
    }

    /** Convenience — first category (never empty by contract). */
    public Category category() { return categories.iterator().next(); }

    public boolean inCategory(Category c) {
        return categories.contains(c) || categories.contains(Category.UNIVERSAL);
    }

    public enum Category {
        SWORD, AXE, PICKAXE, SHOVEL, HOE, TRIDENT, BOW, CROSSBOW, FISHING_ROD, SPEAR,
        HELMET, CHESTPLATE, LEGGINGS, BOOTS, ELYTRA, SHIELD, UNIVERSAL
    }

    public static Set<Category> parseCategories(Object raw) {
        Set<Category> out = EnumSet.noneOf(Category.class);
        if (raw instanceof String s) {
            try { out.add(Category.valueOf(s)); } catch (Exception ignored) {}
        } else if (raw instanceof List<?> l) {
            for (Object o : l) {
                if (o instanceof String s) {
                    try { out.add(Category.valueOf(s)); } catch (Exception ignored) {}
                }
            }
        }
        if (out.isEmpty()) out.add(Category.UNIVERSAL);
        return out;
    }
}
