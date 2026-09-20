package ir.mohammadhadi.enchantcore.book;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.config.EnchantDef;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import ir.mohammadhadi.enchantcore.util.ModelData;
import ir.mohammadhadi.enchantcore.util.NbtKeys;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * "Book of X" — the ONLY item accepted as input in the enchanting-table slot.
 * Each book locks the enchant offers to the corresponding category.
 */
public final class CategoryBookFactory {
    private CategoryBookFactory() {}

    private static NamespacedKey KEY_CATEGORY;
    private static NamespacedKey KEY_UUID;

    public static void init(EnchantCore plugin) {
        KEY_CATEGORY = new NamespacedKey(plugin, "book_category");
        KEY_UUID = new NamespacedKey(plugin, "book_category_uuid");
    }

    public static ItemStack build(EnchantCore plugin, EnchantDef.Category cat) {
        // Universal input is simply the vanilla minecraft:book — no PDC needed.
        if (cat == EnchantDef.Category.UNIVERSAL) return new ItemStack(Material.BOOK);
        var main = plugin.getConfig();
        String matName = main.getString("category-books.material", "BOOK");
        Material mat;
        try { mat = Material.valueOf(matName); } catch (Exception ex) { mat = Material.BOOK; }
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;

        String catName = pretty(cat);
        String nameFmt = main.getString("category-books.name-format", "<gold>Book of <cat>");
        meta.displayName(ItemUtil.mm(nameFmt.replace("<cat>", catName)));

        List<Component> lore = new ArrayList<>();
        for (String l : main.getStringList("category-books.lore")) {
            lore.add(ItemUtil.mm(l.replace("<cat>", catName)));
        }
        meta.lore(lore);

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(KEY_CATEGORY, PersistentDataType.STRING, cat.name());
        // NO per-item UUID → CategoryBooks of the same category stack up to 64.

        // Per-category model-data first, falls back to the generic category-book value.
        ModelData.applyNested(meta, "category-books", cat.name(), "category-book");
        it.setItemMeta(meta);
        return it;
    }

    public static EnchantDef.Category categoryOf(ItemStack it) {
        if (it == null) return null;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return null;
        String s = meta.getPersistentDataContainer().get(KEY_CATEGORY, PersistentDataType.STRING);
        if (s == null) return null;
        try { return EnchantDef.Category.valueOf(s); } catch (Exception ex) { return null; }
    }

    public static boolean isCategoryBook(ItemStack it) {
        return categoryOf(it) != null;
    }

    private static String pretty(EnchantDef.Category c) {
        String n = c.name().toLowerCase().replace('_', ' ');
        StringBuilder out = new StringBuilder();
        boolean cap = true;
        for (char ch : n.toCharArray()) {
            if (cap && Character.isLetter(ch)) { out.append(Character.toUpperCase(ch)); cap = false; }
            else out.append(ch);
            if (ch == ' ') cap = true;
        }
        return out.toString() + "s";
    }
}
