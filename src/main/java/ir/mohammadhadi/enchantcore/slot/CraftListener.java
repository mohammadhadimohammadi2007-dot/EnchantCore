package ir.mohammadhadi.enchantcore.slot;

import ir.mohammadhadi.enchantcore.EnchantCore;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.inventory.ItemStack;

public class CraftListener implements Listener {

    private final EnchantCore plugin;
    private final SlotService service;

    public CraftListener(EnchantCore plugin, SlotService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(CraftItemEvent e) {
        // Handle asynchronously via next tick to see the final result cursor
        ItemStack result = e.getCurrentItem();
        if (result == null) return;
        // We can't mutate the CraftingInventory result directly in a safe way for shift-click,
        // so we wrap in a task that scans the player's inventory once.
        var player = e.getWhoClicked();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            ItemStack[] contents = player.getInventory().getContents();
            for (int i = 0; i < contents.length; i++) {
                ItemStack it = contents[i];
                if (it == null) continue;
                if (service.ensureBaseSlots(it)) contents[i] = it;
            }
            player.getInventory().setContents(contents);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFurnaceExtract(FurnaceExtractEvent e) {
        var player = e.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            ItemStack[] contents = player.getInventory().getContents();
            for (int i = 0; i < contents.length; i++) {
                ItemStack it = contents[i];
                if (it == null) continue;
                if (service.ensureBaseSlots(it)) contents[i] = it;
            }
            player.getInventory().setContents(contents);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof org.bukkit.entity.Player)) return;
        ItemStack it = e.getItem().getItemStack();
        service.ensureBaseSlots(it);
        e.getItem().setItemStack(it);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJoin(PlayerJoinEvent e) {
        // one-shot retrofit for existing inventories
        ItemStack[] contents = e.getPlayer().getInventory().getContents();
        boolean changed = false;
        for (int i = 0; i < contents.length; i++) {
            ItemStack it = contents[i];
            if (it == null) continue;
            if (service.ensureBaseSlots(it)) changed = true;
        }
        if (changed) e.getPlayer().getInventory().setContents(contents);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInvClick(InventoryClickEvent e) {
        // catch anvil/smith/loot pickups
        ItemStack cur = e.getCurrentItem();
        if (cur == null) return;
        service.ensureBaseSlots(cur);
    }

    @EventHandler public void unused(PlayerPickupArrowEvent e) { /* keep import stable */ }
}
