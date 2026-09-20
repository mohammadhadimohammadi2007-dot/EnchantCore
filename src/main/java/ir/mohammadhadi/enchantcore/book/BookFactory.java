package ir.mohammadhadi.enchantcore.book;

import ir.mohammadhadi.enchantcore.config.EnchantDef;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import ir.mohammadhadi.enchantcore.util.ModelData;
import ir.mohammadhadi.enchantcore.util.NbtKeys;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class BookFactory {
    private BookFactory() {}

    public static ItemStack build(EnchantDef def, int level, int tier, int shatterPercent) {
        ItemStack it = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;

        String romanLevel = roman(level);
        String title = def.displayName() + " <white>" + romanLevel;
        meta.displayName(ItemUtil.mm(title));

        List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
        if (!def.description().isBlank()) lore.add(ItemUtil.mm("<gray>" + def.description()));
        lore.add(ItemUtil.mm(""));
        lore.add(ItemUtil.mm("<dark_gray>Tier <white>" + tier));
        lore.add(ItemUtil.mm("<dark_gray>Shatter chance: <red>" + shatterPercent + "%"));
        meta.lore(lore);

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(NbtKeys.BOOK_UUID, NbtKeys.STR, UUID.randomUUID().toString());
        pdc.set(NbtKeys.BOOK_ENCHANT_ID, NbtKeys.STR, def.id());
        pdc.set(NbtKeys.BOOK_ENCHANT_LEVEL, NbtKeys.INT, level);
        pdc.set(NbtKeys.BOOK_TIER, NbtKeys.INT, tier);
        pdc.set(NbtKeys.BOOK_SHATTER_PCT, NbtKeys.INT, shatterPercent);

        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        ModelData.apply(meta, "enchanted-book");
        it.setItemMeta(meta);
        return it;
    }

    public static boolean isEnchantBook(ItemStack it) {
        if (it == null || it.getType() != Material.ENCHANTED_BOOK) return false;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().has(NbtKeys.BOOK_ENCHANT_ID, NbtKeys.STR);
    }

    public static String enchantId(ItemStack it) {
        return it.getItemMeta().getPersistentDataContainer().get(NbtKeys.BOOK_ENCHANT_ID, NbtKeys.STR);
    }

    public static int level(ItemStack it) {
        return it.getItemMeta().getPersistentDataContainer().getOrDefault(NbtKeys.BOOK_ENCHANT_LEVEL, NbtKeys.INT, 1);
    }

    public static int tier(ItemStack it) {
        return it.getItemMeta().getPersistentDataContainer().getOrDefault(NbtKeys.BOOK_TIER, NbtKeys.INT, 1);
    }

    public static int shatterPercent(ItemStack it) {
        return it.getItemMeta().getPersistentDataContainer().getOrDefault(NbtKeys.BOOK_SHATTER_PCT, NbtKeys.INT, 0);
    }

    public static void setShatterPercent(ItemStack it, int pct) {
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return;
        meta.getPersistentDataContainer().set(NbtKeys.BOOK_SHATTER_PCT, NbtKeys.INT, pct);
        // rewrite lore last line
        List<net.kyori.adventure.text.Component> lore = meta.lore();
        if (lore != null && !lore.isEmpty()) {
            lore.set(lore.size() - 1, ItemUtil.mm("<dark_gray>Shatter chance: <red>" + pct + "%"));
            meta.lore(lore);
        }
        it.setItemMeta(meta);
    }

    private static String roman(int n) {
        return switch (n) {
            case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V";
            case 6 -> "VI"; case 7 -> "VII"; case 8 -> "VIII"; case 9 -> "IX"; case 10 -> "X";
            default -> Integer.toString(n);
        };
    }
}
