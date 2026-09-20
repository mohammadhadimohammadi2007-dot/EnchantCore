package ir.mohammadhadi.enchantcore.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class ItemUtil {
    private ItemUtil() {}

    private static final MiniMessage MM = MiniMessage.miniMessage();

    public static Component mm(String s) {
        return MM.deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    public static ItemStack build(Material mat, String name, List<String> lore, Consumer<PersistentDataContainer> pdc) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            if (name != null) meta.displayName(mm(name));
            if (lore != null) {
                List<Component> comps = new ArrayList<>(lore.size());
                for (String l : lore) comps.add(mm(l));
                meta.lore(comps);
            }
            if (pdc != null) pdc.accept(meta.getPersistentDataContainer());
            it.setItemMeta(meta);
        }
        return it;
    }

    public static ItemStack filler(Material mat) {
        return build(mat, "<gray>", null, null);
    }

    public static Component name(String s, NamedTextColor color) {
        return Component.text(s, color).decoration(TextDecoration.ITALIC, false);
    }
}
