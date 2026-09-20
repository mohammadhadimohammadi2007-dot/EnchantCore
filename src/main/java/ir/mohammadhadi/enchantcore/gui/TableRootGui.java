package ir.mohammadhadi.enchantcore.gui;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.config.EnchantDef;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class TableRootGui implements InventoryHolder {

    public enum Filter { ALL, WEAPONS, TOOLS, ARMOR }
    public enum Sort { CATEGORY, NAME, TIER }
    public enum Mode { ROOT, INDEX }

    private static final Set<EnchantDef.Category> WEAPONS = EnumSet.of(
            EnchantDef.Category.SWORD, EnchantDef.Category.AXE, EnchantDef.Category.BOW,
            EnchantDef.Category.CROSSBOW, EnchantDef.Category.TRIDENT, EnchantDef.Category.SPEAR);
    private static final Set<EnchantDef.Category> TOOLS = EnumSet.of(
            EnchantDef.Category.PICKAXE, EnchantDef.Category.SHOVEL, EnchantDef.Category.HOE,
            EnchantDef.Category.FISHING_ROD, EnchantDef.Category.SHIELD);
    private static final Set<EnchantDef.Category> ARMOR = EnumSet.of(
            EnchantDef.Category.HELMET, EnchantDef.Category.CHESTPLATE, EnchantDef.Category.LEGGINGS,
            EnchantDef.Category.BOOTS, EnchantDef.Category.ELYTRA);

    private final Location tableLoc;
    private final Mode mode;
    private Filter filter = Filter.ALL;
    private Sort sort = Sort.CATEGORY;
    private int page = 0;
    private Inventory inv;

    public TableRootGui(Location tableLoc, Mode mode) {
        this.tableLoc = tableLoc;
        this.mode = mode;
    }

    public Location tableLoc() { return tableLoc; }
    @Override public @NotNull Inventory getInventory() { return inv; }

    public static void openRoot(EnchantCore plugin, Player p, Location tableLoc) {
        TableRootGui holder = new TableRootGui(tableLoc, Mode.ROOT);
        Inventory inv = Bukkit.createInventory(holder, 27,
                ItemUtil.mm(plugin.configManager().messages().getString("table.gui-title", "Enchanting")));
        holder.inv = inv;
        renderRoot(inv);
        p.openInventory(inv);
    }

    public static void openIndex(EnchantCore plugin, Player p, Location tableLoc) {
        openIndex(plugin, p, tableLoc, Filter.ALL, Sort.CATEGORY, 0);
    }

    public static void openIndex(EnchantCore plugin, Player p, Location tableLoc, Filter f, Sort s, int page) {
        TableRootGui holder = new TableRootGui(tableLoc, Mode.INDEX);
        holder.filter = f;
        holder.sort = s;
        holder.page = page;
        Inventory inv = Bukkit.createInventory(holder, 54,
                ItemUtil.mm(plugin.configManager().messages().getString("table.index-title", "Enchants")));
        holder.inv = inv;
        renderIndex(plugin, holder);
        p.openInventory(inv);
    }

    private static void renderRoot(Inventory inv) {
        ItemStack pane = GuiItems.of("filler");
        for (int i = 0; i < 27; i++) inv.setItem(i, pane);
        inv.setItem(11, GuiItems.of("root-enchants"));
        inv.setItem(15, GuiItems.of("root-enchant"));
    }

    private static void renderIndex(EnchantCore plugin, TableRootGui holder) {
        Inventory inv = holder.getInventory();
        ItemStack pane = GuiItems.of("filler");
        for (int i = 0; i < 54; i++) inv.setItem(i, pane);

        // Bottom row: only Back / Sort-chest / Prev / Next.
        inv.setItem(45, GuiItems.of("back"));
        inv.setItem(49, GuiItems.of("sort", List.of(
                "<gray>Click to cycle filter & sort",
                "<dark_gray>Filter: <yellow>" + holder.filter.name(),
                "<dark_gray>Sort: <yellow>" + holder.sort.name())));
        inv.setItem(48, GuiItems.of("prev"));
        inv.setItem(50, GuiItems.of("next"));

        // Enchant list
        List<EnchantDef> shown = new ArrayList<>();
        for (EnchantDef d : plugin.enchantRegistry().all()) {
            if (matchesFilter(d.categories(), holder.filter)) shown.add(d);
        }
        switch (holder.sort) {
            case CATEGORY -> shown.sort((a, b) -> {
                int c = a.categories().iterator().next().name().compareTo(b.categories().iterator().next().name());
                if (c != 0) return c;
                return a.id().compareTo(b.id());
            });
            case NAME -> shown.sort((a, b) -> a.id().compareTo(b.id()));
            case TIER -> shown.sort((a, b) -> Integer.compare(a.minTier(), b.minTier()));
        }

        int perPage = 28;
        int start = holder.page * perPage;
        int end = Math.min(start + perPage, shown.size());
        int[] slots = new int[perPage];
        int idx = 0;
        for (int r = 1; r <= 4; r++)
            for (int c = 1; c <= 7; c++) slots[idx++] = r * 9 + c;

        for (int i = start; i < end; i++) {
            EnchantDef d = shown.get(i);
            int slot = slots[i - start];
            StringBuilder catList = new StringBuilder();
            for (EnchantDef.Category c : d.categories()) {
                if (catList.length() > 0) catList.append(", ");
                catList.append(c.name());
            }
            List<String> lore = List.of(
                    "<gray>" + d.description(),
                    "",
                    "<dark_gray>Categories: <white>" + catList,
                    "<dark_gray>Max level: <white>" + d.maxLevel(),
                    "<dark_gray>Min tier: <white>" + d.minTier()
            );
            ItemStack it = new ItemStack(org.bukkit.Material.ENCHANTED_BOOK);
            var meta = it.getItemMeta();
            meta.displayName(ItemUtil.mm(d.displayName()));
            List<net.kyori.adventure.text.Component> loreComps = new ArrayList<>();
            for (String l : lore) loreComps.add(ItemUtil.mm(l));
            meta.lore(loreComps);
            it.setItemMeta(meta);
            inv.setItem(slot, it);
        }
    }

    private static ItemStack filterButton(String key, boolean active) {
        ItemStack base = GuiItems.of(key);
        if (active) {
            var meta = base.getItemMeta();
            if (meta != null) {
                var name = meta.displayName();
                meta.displayName(ItemUtil.mm("<green>▶ ").append(name == null ? ItemUtil.mm(key) : name));
                base.setItemMeta(meta);
            }
        }
        return base;
    }

    private static boolean matchesFilter(Set<EnchantDef.Category> cats, Filter f) {
        if (f == Filter.ALL) return true;
        if (cats.contains(EnchantDef.Category.UNIVERSAL)) return true;
        return switch (f) {
            case WEAPONS -> cats.stream().anyMatch(WEAPONS::contains);
            case TOOLS -> cats.stream().anyMatch(TOOLS::contains);
            case ARMOR -> cats.stream().anyMatch(ARMOR::contains);
            default -> true;
        };
    }

    public static class Listener implements org.bukkit.event.Listener {
        private final EnchantCore plugin;
        public Listener(EnchantCore plugin) { this.plugin = plugin; }

        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof TableRootGui holder)) return;
            e.setCancelled(true);
            if (e.getClickedInventory() != e.getInventory()) return;
            if (!(e.getWhoClicked() instanceof Player p)) return;

            if (holder.mode == Mode.ROOT) {
                if (e.getSlot() == 11) openIndex(plugin, p, holder.tableLoc);
                else if (e.getSlot() == 15) { p.closeInventory(); p.openEnchanting(holder.tableLoc, true); }
                return;
            }

            switch (e.getSlot()) {
                case 45 -> openRoot(plugin, p, holder.tableLoc);
                case 49 -> {
                    // Cycle filter, wrapping through sort at each full lap
                    Filter nextFilter = switch (holder.filter) {
                        case ALL -> Filter.WEAPONS;
                        case WEAPONS -> Filter.TOOLS;
                        case TOOLS -> Filter.ARMOR;
                        case ARMOR -> Filter.ALL;
                    };
                    Sort nextSort = holder.sort;
                    if (nextFilter == Filter.ALL) {
                        nextSort = switch (holder.sort) {
                            case CATEGORY -> Sort.NAME;
                            case NAME -> Sort.TIER;
                            case TIER -> Sort.CATEGORY;
                        };
                    }
                    openIndex(plugin, p, holder.tableLoc, nextFilter, nextSort, 0);
                }
                case 48 -> { if (holder.page > 0) openIndex(plugin, p, holder.tableLoc, holder.filter, holder.sort, holder.page - 1); }
                case 50 -> openIndex(plugin, p, holder.tableLoc, holder.filter, holder.sort, holder.page + 1);
            }
        }

        @EventHandler
        public void onDrag(InventoryDragEvent e) {
            if (e.getInventory().getHolder() instanceof TableRootGui) e.setCancelled(true);
        }
    }
}
