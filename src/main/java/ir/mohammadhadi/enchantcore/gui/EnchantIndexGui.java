package ir.mohammadhadi.enchantcore.gui;

import ir.mohammadhadi.enchantcore.EnchantCore;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

/** Kept as a placeholder — the index is rendered inside TableRootGui.Tab.ENCHANTS. */
public class EnchantIndexGui {
    public static class Listener implements org.bukkit.event.Listener {
        private final EnchantCore plugin;
        public Listener(EnchantCore plugin) { this.plugin = plugin; }
        @EventHandler public void ignore(InventoryClickEvent e) { /* handled by TableRootGui.Listener */ }
    }
}
