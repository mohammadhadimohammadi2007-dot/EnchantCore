package ir.mohammadhadi.enchantcore.soul;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.config.ConfigManager;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * On mob death caused by a player, roll `soul-collector.mobs.<TYPE>` (percent, 0-100)
 * and drop a Soul of that mob at the corpse location. Souls are marked with
 * NbtKeys.SOUL_MOB and will eventually be consumed to craft spawners.
 */
public final class SoulCollectorListener implements Listener {

    private final EnchantCore plugin;
    private final ConfigManager cfg;

    public SoulCollectorListener(EnchantCore plugin, ConfigManager cfg) {
        this.plugin = plugin;
        this.cfg = cfg;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent e) {
        if (!cfg.main().getBoolean("soul-collector.enabled", true)) return;
        LivingEntity victim = e.getEntity();
        Player killer = victim.getKiller();
        if (killer == null) return;

        EntityType type = victim.getType();
        var sec = cfg.main().getConfigurationSection("soul-collector.mobs");
        if (sec == null) return;

        // Each mob is its own section: `mobs.<TYPE>.chance`. A missing section = disabled.
        var mobSec = sec.getConfigurationSection(type.name());
        if (mobSec == null) return;
        double chance = mobSec.getDouble("chance", 0);
        if (chance <= 0) return;
        if (ThreadLocalRandom.current().nextDouble() * 100.0 >= chance) return;

        ItemStack soul = SoulFactory.build(cfg, type);
        e.getDrops().add(soul);

        String msg = cfg.messages().getString("soul.dropped");
        if (msg != null && !msg.isBlank()) {
            String pretty = type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
            killer.sendActionBar(ItemUtil.mm(msg.replace("<mob>", pretty)));
        }
    }
}
