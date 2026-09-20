package ir.mohammadhadi.enchantcore.npc;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.config.ConfigManager;
import ir.mohammadhadi.enchantcore.shatter.ShatterService;
import ir.mohammadhadi.enchantcore.util.EconomyHook;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import ir.mohammadhadi.enchantcore.util.NbtKeys;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.Base64;
import java.util.List;

/**
 * Pebble — Fracture Forge repair. Dupe-safe by design:
 * The player's deposited item lives EXCLUSIVELY in the player's PDC while in Pebble's
 * custody. The slot is a *rendered view* of that PDC — never a second copy.
 */
public class PebbleGui implements InventoryHolder {

    public static final int SLOT_DEPOSIT = 20;
    public static final int SLOT_ACTION  = 22;
    public static final int SLOT_CLAIM   = 24;

    private Inventory inv;
    @Override public @NotNull Inventory getInventory() { return inv; }

    private static NamespacedKey pendingKey(EnchantCore plugin) {
        return new NamespacedKey(plugin, "pebble_pending");
    }

    public static void open(EnchantCore plugin, Player p) {
        PebbleGui holder = new PebbleGui();
        Inventory inv = Bukkit.createInventory(holder, 45, ItemUtil.mm("<dark_gray>Pebble — Fracture Forge"));
        holder.inv = inv;
        render(plugin, p, inv);
        p.openInventory(inv);
    }

    private static void render(EnchantCore plugin, Player p, Inventory inv) {
        ItemStack pane = ItemUtil.build(Material.BLACK_STAINED_GLASS_PANE, "<gray>", null, null);
        for (int i = 0; i < 45; i++) inv.setItem(i, pane);

        boolean econ = EconomyHook.isAvailable();
        String costLine = econ
                ? "<dark_gray>Cost: <green>$" + plugin.configManager().main().getDouble("pebble.cost-money", 500)
                : "<dark_gray>Cost: <green>" + plugin.configManager().main().getInt("pebble.cost-emeralds-fallback", 8) + " emeralds";
        int minutes = plugin.configManager().main().getInt("pebble.repair-minutes", 20);

        ItemStack pending = readPending(plugin, p);
        long ready = pending == null ? -1 : readReadyAt(pending);
        long now = System.currentTimeMillis();

        if (pending == null) {
            inv.setItem(SLOT_DEPOSIT, ItemUtil.build(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "<yellow>Place shattered item here",
                    List.of(costLine, "<dark_gray>Time: <yellow>" + minutes + " minutes",
                            "<dark_gray>Left-click with the item to deposit."), null));
            inv.setItem(SLOT_ACTION, ItemUtil.build(Material.GRAY_STAINED_GLASS_PANE, "<dark_gray>Nothing to repair", null, null));
            inv.setItem(SLOT_CLAIM, ItemUtil.build(Material.GRAY_STAINED_GLASS_PANE, "<dark_gray>Nothing to claim", null, null));
        } else if (ready <= 0) {
            // Waiting for payment
            inv.setItem(SLOT_DEPOSIT, pending);
            inv.setItem(SLOT_ACTION, ItemUtil.build(Material.LIME_STAINED_GLASS_PANE, "<green>Start repair",
                    List.of(costLine, "<dark_gray>Right-click deposit to take it back."), null));
            inv.setItem(SLOT_CLAIM, ItemUtil.build(Material.GRAY_STAINED_GLASS_PANE, "<dark_gray>Not started", null, null));
        } else if (now < ready) {
            long left = Math.max(1, (ready - now) / 60_000L);
            inv.setItem(SLOT_DEPOSIT, pending);
            inv.setItem(SLOT_ACTION, ItemUtil.build(Material.CLOCK, "<yellow>Working…",
                    List.of("<dark_gray>Come back in <yellow>" + left + " min"), null));
            inv.setItem(SLOT_CLAIM, ItemUtil.build(Material.GRAY_STAINED_GLASS_PANE, "<dark_gray>Not ready", null, null));
        } else {
            inv.setItem(SLOT_DEPOSIT, pending);
            inv.setItem(SLOT_ACTION, ItemUtil.build(Material.GRAY_STAINED_GLASS_PANE, "<dark_gray>—", null, null));
            inv.setItem(SLOT_CLAIM, ItemUtil.build(Material.LIME_STAINED_GLASS_PANE, "<green>Claim repaired item", null, null));
        }
    }

    private static String encode(ItemStack it) {
        try { return Base64.getEncoder().encodeToString(it.serializeAsBytes()); }
        catch (Throwable t) { return null; }
    }

    private static ItemStack decode(String s) {
        try { return ItemStack.deserializeBytes(Base64.getDecoder().decode(s)); }
        catch (Throwable t) { return null; }
    }

    private static ItemStack readPending(EnchantCore plugin, Player p) {
        String s = p.getPersistentDataContainer().get(pendingKey(plugin), NbtKeys.STR);
        return s == null ? null : decode(s);
    }

    private static void writePending(EnchantCore plugin, Player p, ItemStack it) {
        String s = encode(it);
        if (s == null) return;
        p.getPersistentDataContainer().set(pendingKey(plugin), NbtKeys.STR, s);
    }

    private static void clearPending(EnchantCore plugin, Player p) {
        p.getPersistentDataContainer().remove(pendingKey(plugin));
    }

    private static long readReadyAt(ItemStack it) {
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return 0;
        return meta.getPersistentDataContainer().getOrDefault(NbtKeys.REPAIR_READY_AT, NbtKeys.LONG, 0L);
    }

    private static void setReadyAt(ItemStack it, long ms) {
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return;
        meta.getPersistentDataContainer().set(NbtKeys.REPAIR_READY_AT, NbtKeys.LONG, ms);
        it.setItemMeta(meta);
    }

    public static class Listener implements org.bukkit.event.Listener {
        private final EnchantCore plugin;
        private final ConfigManager cfg;
        public Listener(EnchantCore plugin, ConfigManager cfg) { this.plugin = plugin; this.cfg = cfg; }

        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof PebbleGui)) return;
            if (!(e.getWhoClicked() instanceof Player p)) return;
            // Block shift-click / drag / double-click that could hit the GUI top-half:
            if (e.getClick() == ClickType.SHIFT_LEFT || e.getClick() == ClickType.SHIFT_RIGHT || e.getClick() == ClickType.DOUBLE_CLICK) {
                e.setCancelled(true);
                return;
            }
            // Let the player interact freely with their own inventory (picking up the axe, etc.)
            if (e.getClickedInventory() != e.getInventory()) return;
            e.setCancelled(true); // clicks on the GUI itself are managed by us

            int slot = e.getRawSlot();
            ItemStack pending = readPending(plugin, p);

            if (slot == SLOT_DEPOSIT) {
                ItemStack cursor = e.getCursor();
                long ready = pending == null ? -1 : readReadyAt(pending);

                // Left-click with shattered item on cursor → deposit
                if (pending == null && cursor != null && !cursor.getType().isAir()) {
                    if (!ShatterService.isShattered(cursor)) {
                        p.sendMessage(ItemUtil.mm(cfg.msg("pebble.not-shattered")));
                        return;
                    }
                    // Take exactly 1 from cursor into PDC
                    ItemStack one = cursor.clone();
                    one.setAmount(1);
                    writePending(plugin, p, one);
                    cursor.setAmount(cursor.getAmount() - 1);
                    p.setItemOnCursor(cursor.getAmount() > 0 ? cursor : null);
                    render(plugin, p, e.getInventory());
                    return;
                }

                // Right-click on deposited item BEFORE payment → take it back
                if (pending != null && ready <= 0 && e.getClick() == ClickType.RIGHT) {
                    var leftover = p.getInventory().addItem(pending);
                    for (ItemStack it : leftover.values()) p.getWorld().dropItemNaturally(p.getLocation(), it);
                    clearPending(plugin, p);
                    render(plugin, p, e.getInventory());
                    return;
                }
                return;
            }

            if (slot == SLOT_ACTION) {
                if (pending == null) return;
                long ready = readReadyAt(pending);
                if (ready > 0) return; // already started

                if (EconomyHook.isAvailable()) {
                    double cost = cfg.main().getDouble("pebble.cost-money", 500);
                    if (!EconomyHook.has(p, cost) || !EconomyHook.withdraw(p, cost)) {
                        p.sendMessage(ItemUtil.mm(cfg.msg("pebble.cost").replace("<n>", "$" + cost)));
                        return;
                    }
                } else {
                    int cost = cfg.main().getInt("pebble.cost-emeralds-fallback", 8);
                    if (!consumeEmeralds(p, cost)) {
                        p.sendMessage(ItemUtil.mm(cfg.msg("pebble.cost").replace("<n>", String.valueOf(cost))));
                        return;
                    }
                }
                int minutes = cfg.main().getInt("pebble.repair-minutes", 20);
                setReadyAt(pending, System.currentTimeMillis() + minutes * 60_000L);
                writePending(plugin, p, pending);
                p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6f, 1.2f);
                p.sendMessage(ItemUtil.mm(cfg.msg("pebble.taken").replace("<minutes>", String.valueOf(minutes))));
                render(plugin, p, e.getInventory());
                return;
            }

            if (slot == SLOT_CLAIM) {
                if (pending == null) return;
                long ready = readReadyAt(pending);
                if (ready <= 0) return;
                if (System.currentTimeMillis() < ready) {
                    long left = Math.max(1, (ready - System.currentTimeMillis()) / 60_000L);
                    p.sendMessage(ItemUtil.mm(cfg.msg("pebble.not-ready").replace("<n>", String.valueOf(left))));
                    return;
                }
                // Repair and hand back
                ItemStack repaired = pending.clone();
                ShatterService.clearShattered(repaired);
                // strip the ready-at NBT too
                ItemMeta meta = repaired.getItemMeta();
                if (meta != null) {
                    meta.getPersistentDataContainer().remove(NbtKeys.REPAIR_READY_AT);
                    repaired.setItemMeta(meta);
                }
                clearPending(plugin, p); // must remove BEFORE giving to prevent double-claim races
                var leftover = p.getInventory().addItem(repaired);
                for (ItemStack it : leftover.values()) p.getWorld().dropItemNaturally(p.getLocation(), it);
                p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.6f, 1.3f);
                p.sendMessage(ItemUtil.mm(cfg.msg("pebble.ready")));
                render(plugin, p, e.getInventory());
                return;
            }
        }

        @EventHandler
        public void onDrag(InventoryDragEvent e) {
            if (e.getInventory().getHolder() instanceof PebbleGui) e.setCancelled(true);
        }

        private boolean consumeEmeralds(Player p, int amount) {
            int need = amount;
            var inv = p.getInventory();
            ItemStack[] contents = inv.getContents();
            for (int i = 0; i < contents.length && need > 0; i++) {
                ItemStack it = contents[i];
                if (it == null || it.getType() != Material.EMERALD) continue;
                int take = Math.min(need, it.getAmount());
                need -= take;
                it.setAmount(it.getAmount() - take);
                if (it.getAmount() <= 0) contents[i] = null;
            }
            if (need > 0) return false;
            inv.setContents(contents);
            return true;
        }
    }
}
