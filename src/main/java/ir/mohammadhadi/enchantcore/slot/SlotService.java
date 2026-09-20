package ir.mohammadhadi.enchantcore.slot;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.config.ConfigManager;
import ir.mohammadhadi.enchantcore.config.EnchantDef;
import ir.mohammadhadi.enchantcore.config.EnchantRegistry;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import ir.mohammadhadi.enchantcore.util.NbtKeys;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public class SlotService {

    private final EnchantCore plugin;
    private final ConfigManager cfg;

    public SlotService(EnchantCore plugin, ConfigManager cfg) {
        this.plugin = plugin;
        this.cfg = cfg;
    }

    public boolean ensureBaseSlots(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (pdc.has(NbtKeys.SLOT_MAX, NbtKeys.INT)) return false;

        Integer slots = lookupCustomItem(pdc);
        if (slots == null) slots = lookupMaterial(item);
        if (slots == null || slots <= 0) return false;

        pdc.set(NbtKeys.SLOT_MAX, NbtKeys.INT, slots);
        pdc.set(NbtKeys.SLOT_USED, NbtKeys.INT, 0);
        writeLore(meta);
        item.setItemMeta(meta);
        return true;
    }

    private Integer lookupCustomItem(PersistentDataContainer pdc) {
        ConfigurationSection sec = cfg.slots().getConfigurationSection("custom-items");
        if (sec == null) return null;
        for (String key : sec.getKeys(false)) {
            NamespacedKey k = NamespacedKey.fromString(key);
            if (k == null) continue;
            if (pdc.has(k)) return sec.getInt(key);
        }
        return null;
    }

    private Integer lookupMaterial(ItemStack item) {
        ConfigurationSection sec = cfg.slots().getConfigurationSection("defaults");
        if (sec == null) return null;
        String name = item.getType().name();
        if (sec.contains(name)) return sec.getInt(name);
        return null;
    }

    public int getMaxSlots(ItemStack item) {
        if (item == null) return 0;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return 0;
        return meta.getPersistentDataContainer().getOrDefault(NbtKeys.SLOT_MAX, NbtKeys.INT, 0);
    }

    public int getUsedSlots(ItemStack item) {
        if (item == null) return 0;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return 0;
        return meta.getPersistentDataContainer().getOrDefault(NbtKeys.SLOT_USED, NbtKeys.INT, 0);
    }

    public boolean addOneSlot(ItemStack item) {
        int cap = cfg.main().getInt("runes.slot-cap", 12);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        int cur = pdc.getOrDefault(NbtKeys.SLOT_MAX, NbtKeys.INT, 0);
        if (cur >= cap) return false;
        pdc.set(NbtKeys.SLOT_MAX, NbtKeys.INT, cur + 1);
        writeLore(meta);
        item.setItemMeta(meta);
        return true;
    }

    public boolean useOneSlot(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        int max = pdc.getOrDefault(NbtKeys.SLOT_MAX, NbtKeys.INT, 0);
        int used = pdc.getOrDefault(NbtKeys.SLOT_USED, NbtKeys.INT, 0);
        if (used >= max) return false;
        pdc.set(NbtKeys.SLOT_USED, PersistentDataType.INTEGER, used + 1);
        writeLore(meta);
        item.setItemMeta(meta);
        return true;
    }

    public void refreshLore(ItemStack item) {
        if (item == null) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        writeLore(meta);
        item.setItemMeta(meta);
    }

    /**
     * Removes the trailing block we previously wrote (per LORE_MANAGED_COUNT PDC),
     * then appends a freshly-built block. No invisible markers — just an integer count.
     */
    private void writeLore(ItemMeta meta) {
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        int max = pdc.getOrDefault(NbtKeys.SLOT_MAX, NbtKeys.INT, 0);
        int used = pdc.getOrDefault(NbtKeys.SLOT_USED, NbtKeys.INT, 0);
        String csv = pdc.getOrDefault(NbtKeys.ENCHANT_LIST, NbtKeys.STR, "");

        // Trim previously-managed lines from end
        List<Component> lore = meta.lore();
        List<Component> base;
        if (lore == null) base = new ArrayList<>();
        else base = new ArrayList<>(lore);
        int previous = pdc.getOrDefault(NbtKeys.LORE_MANAGED_COUNT, NbtKeys.INT, 0);
        if (previous > 0 && previous <= base.size()) {
            base.subList(base.size() - previous, base.size()).clear();
        }

        if (max <= 0) {
            meta.lore(base);
            pdc.remove(NbtKeys.LORE_MANAGED_COUNT);
            return;
        }

        // Build new block
        List<Component> block = new ArrayList<>();
        block.add(ItemUtil.mm(""));
        block.add(ItemUtil.mm("<yellow>Enchant Slots: <gold>(<yellow>" + used + "<gold>/<yellow>" + max + "<gold>)"));

        EnchantRegistry reg = plugin.enchantRegistry();
        int rendered = 0;
        if (!csv.isBlank()) {
            for (String s : csv.split(",")) {
                if (s.isBlank()) continue;
                String[] p = s.split(":");
                if (p.length != 2) continue;
                EnchantDef def = reg == null ? null : reg.get(p[0]);
                String label = def == null ? p[0] : def.displayName();
                int lvl;
                try { lvl = Integer.parseInt(p[1]); } catch (Exception ex) { lvl = 1; }
                block.add(ItemUtil.mm(label + " <white>" + roman(lvl)));
                rendered++;
            }
        }
        for (int i = rendered; i < max; i++) {
            block.add(ItemUtil.mm("<dark_gray>+ Available Slot"));
        }

        base.addAll(block);
        meta.lore(base);
        pdc.set(NbtKeys.LORE_MANAGED_COUNT, NbtKeys.INT, block.size());

        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        try { meta.setEnchantmentGlintOverride(rendered > 0 ? Boolean.TRUE : null); } catch (Throwable ignored) {}
    }

    private static String roman(int n) {
        return switch (n) {
            case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V";
            case 6 -> "VI"; case 7 -> "VII"; case 8 -> "VIII"; case 9 -> "IX"; case 10 -> "X";
            default -> Integer.toString(n);
        };
    }
}
