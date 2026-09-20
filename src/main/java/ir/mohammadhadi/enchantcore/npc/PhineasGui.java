package ir.mohammadhadi.enchantcore.npc;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.book.BookFactory;
import ir.mohammadhadi.enchantcore.config.ConfigManager;
import ir.mohammadhadi.enchantcore.tome.TomeFactory;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** Phineas — trade an enchanted book for Ashes o' Enchanting. */
public class PhineasGui implements InventoryHolder {

    public static final int SLOT_DEPOSIT = 20;
    public static final int SLOT_ACTION  = 22;
    public static final int SLOT_OUTPUT  = 24;

    private Inventory inv;
    @Override public @NotNull Inventory getInventory() { return inv; }

    public static void open(EnchantCore plugin, Player p) {
        PhineasGui holder = new PhineasGui();
        Inventory inv = Bukkit.createInventory(holder, 45, ItemUtil.mm("<dark_gray>Phineas — The Phoenix"));
        holder.inv = inv;
        for (int i = 0; i < 45; i++) inv.setItem(i, ItemUtil.build(Material.BLACK_STAINED_GLASS_PANE, "<gray>", null, null));
        int per = plugin.configManager().main().getInt("phineas.books-per-trade", 1);
        int give = plugin.configManager().main().getInt("phineas.ashes-per-trade", 2);
        inv.setItem(SLOT_DEPOSIT, ItemUtil.build(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "<yellow>Place enchanted book here",
                List.of("<dark_gray>Give me " + per + " book, get " + give + " ashes."), null));
        inv.setItem(SLOT_ACTION, ItemUtil.build(Material.LIME_STAINED_GLASS_PANE, "<green>Click to trade", null, null));
        inv.setItem(SLOT_OUTPUT, ItemUtil.build(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "<yellow>Output", null, null));
        p.openInventory(inv);
    }

    public static class Listener implements org.bukkit.event.Listener {
        private final EnchantCore plugin;
        private final ConfigManager cfg;
        public Listener(EnchantCore plugin, ConfigManager cfg) { this.plugin = plugin; this.cfg = cfg; }

        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof PhineasGui)) return;
            if (!(e.getWhoClicked() instanceof Player p)) return;
            // Block shift-click and drag-style clicks that could smash items into our GUI
            if (e.getClick() == org.bukkit.event.inventory.ClickType.SHIFT_LEFT
                    || e.getClick() == org.bukkit.event.inventory.ClickType.SHIFT_RIGHT
                    || e.getClick() == org.bukkit.event.inventory.ClickType.DOUBLE_CLICK) {
                e.setCancelled(true);
                return;
            }
            if (e.getClickedInventory() != e.getInventory()) return;
            e.setCancelled(true);

            int slot = e.getRawSlot();
            if (slot != SLOT_DEPOSIT && slot != SLOT_ACTION && slot != SLOT_OUTPUT) {
                return;
            }

            if (slot == SLOT_DEPOSIT) {
                ItemStack cursor = e.getCursor();
                ItemStack current = e.getCurrentItem();
                if (cursor != null && !cursor.getType().isAir()) {
                    if (!BookFactory.isEnchantBook(cursor)) {
                        e.setCancelled(true);
                        p.sendMessage(ItemUtil.mm(cfg.msg("phineas.need-book")));
                        return;
                    }
                    if (current != null && current.getType() == Material.LIGHT_GRAY_STAINED_GLASS_PANE) {
                        e.getInventory().setItem(SLOT_DEPOSIT, cursor.clone());
                        p.setItemOnCursor(null);
                        e.setCancelled(true);
                        return;
                    }
                }
                e.setCancelled(true);
                return;
            }

            if (slot == SLOT_ACTION) {
                e.setCancelled(true);
                ItemStack in = e.getInventory().getItem(SLOT_DEPOSIT);
                if (in == null || !BookFactory.isEnchantBook(in)) {
                    p.sendMessage(ItemUtil.mm(cfg.msg("phineas.need-book")));
                    return;
                }
                int per = cfg.main().getInt("phineas.books-per-trade", 1);
                int give = cfg.main().getInt("phineas.ashes-per-trade", 2);
                if (in.getAmount() < per) {
                    p.sendMessage(ItemUtil.mm(cfg.msg("phineas.need-book")));
                    return;
                }
                in.setAmount(in.getAmount() - per);
                if (in.getAmount() <= 0) e.getInventory().setItem(SLOT_DEPOSIT, ItemUtil.build(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "<yellow>Place enchanted book here", null, null));
                else e.getInventory().setItem(SLOT_DEPOSIT, in);

                ItemStack ash = TomeFactory.ash(cfg);
                ash.setAmount(give);
                var leftover = p.getInventory().addItem(ash);
                for (ItemStack it : leftover.values()) p.getWorld().dropItemNaturally(p.getLocation(), it);
                p.sendMessage(ItemUtil.mm(cfg.msg("phineas.traded").replace("<n>", String.valueOf(give))));
                return;
            }

            if (slot == SLOT_OUTPUT) {
                e.setCancelled(true);
            }
        }

        @EventHandler
        public void onDrag(InventoryDragEvent e) {
            if (e.getInventory().getHolder() instanceof PhineasGui) e.setCancelled(true);
        }

        @EventHandler
        public void onClose(InventoryCloseEvent e) {
            if (!(e.getInventory().getHolder() instanceof PhineasGui)) return;
            if (!(e.getPlayer() instanceof Player p)) return;
            ItemStack in = e.getInventory().getItem(PhineasGui.SLOT_DEPOSIT);
            if (in == null || in.getType() == Material.LIGHT_GRAY_STAINED_GLASS_PANE) return;
            // hand back
            var leftover = p.getInventory().addItem(in);
            for (ItemStack it : leftover.values()) p.getWorld().dropItemNaturally(p.getLocation(), it);
            e.getInventory().setItem(PhineasGui.SLOT_DEPOSIT, null);
        }
    }
}
