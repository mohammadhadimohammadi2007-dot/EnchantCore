package ir.mohammadhadi.enchantcore.table;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.gui.TableRootGui;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;

public class TableInteractListener implements Listener {
    private final EnchantCore plugin;
    private final TableService svc;

    public TableInteractListener(EnchantCore plugin, TableService svc) {
        this.plugin = plugin;
        this.svc = svc;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getClickedBlock() == null) return;
        if (e.getClickedBlock().getType() != Material.ENCHANTING_TABLE) return;
        if (!plugin.configManager().main().getBoolean("override-vanilla-table", true)) return;
        if (e.getPlayer().isSneaking()) return; // let sneak allow placing blocks
        e.setCancelled(true);
        TableRootGui.openRoot(plugin, e.getPlayer(), e.getClickedBlock().getLocation());
    }
}
