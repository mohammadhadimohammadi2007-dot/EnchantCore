package ir.mohammadhadi.enchantcore.table;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.config.ConfigManager;
import ir.mohammadhadi.enchantcore.config.EnchantDef;
import ir.mohammadhadi.enchantcore.config.EnchantRegistry;
import ir.mohammadhadi.enchantcore.util.NbtKeys;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;

import java.util.*;

/**
 * Per-player table state.
 * State is stored on the Player's PDC keyed by table world+coords, so it survives reloads
 * and cannot be dupe-exploited from an in-memory map that a bad plugin restart would clear.
 */
public class TableService {
    private final EnchantCore plugin;
    private final ConfigManager cfg;
    private final EnchantRegistry reg;
    private final Random random = new Random();

    public TableService(EnchantCore plugin, ConfigManager cfg, EnchantRegistry reg) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.reg = reg;
    }

    public record Offer(String enchantId, int level, int tier) {
        public String serialize() { return enchantId + ":" + level + ":" + tier; }
        public static Offer deserialize(String s) {
            String[] p = s.split(":");
            return new Offer(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]));
        }
    }

    /** Returns key like "table:world:x:y:z" */
    private NamespacedKey key(Location loc, String suffix) {
        String s = "tbl_" + loc.getWorld().getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_")
                + "_" + loc.getBlockX() + "_" + loc.getBlockY() + "_" + loc.getBlockZ()
                + "_" + suffix;
        return new NamespacedKey(plugin, s);
    }

    public int tierFromBookshelves(Block table) {
        int count = 0;
        // vanilla check region: 5x5 ring at same y and y+1
        Location center = table.getLocation();
        for (int y = 0; y <= 1; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.abs(x) == 2 || Math.abs(z) == 2) {
                        Block b = center.clone().add(x, y, z).getBlock();
                        if (b.getType() == Material.BOOKSHELF) count++;
                    }
                }
            }
        }
        int t3 = cfg.main().getInt("table.bookshelves-tier3", 20);
        int t2 = cfg.main().getInt("table.bookshelves-tier2", 12);
        int t1 = cfg.main().getInt("table.bookshelves-tier1", 3);
        if (count >= t3) return 3;
        if (count >= t2) return 2;
        if (count >= t1) return 1;
        return 0;
    }

    public List<Offer> getOrRollOffers(Player p, Location tableLoc) {
        var pdc = p.getPersistentDataContainer();
        String csv = pdc.get(key(tableLoc, "cur"), NbtKeys.STR);
        if (csv != null && !csv.isBlank()) {
            List<Offer> out = new ArrayList<>();
            for (String s : csv.split(",")) if (!s.isBlank()) out.add(Offer.deserialize(s));
            if (!out.isEmpty()) return out;
        }
        return rollAndStore(p, tableLoc);
    }

    /** Reroll (Tome of Renewal). Previous offers are archived so Reversal can bring them back. */
    public List<Offer> reroll(Player p, Location tableLoc) {
        var pdc = p.getPersistentDataContainer();
        String cur = pdc.get(key(tableLoc, "cur"), NbtKeys.STR);
        if (cur != null) pdc.set(key(tableLoc, "prev"), NbtKeys.STR, cur);
        return rollAndStore(p, tableLoc);
    }

    /** Reverse to previous set (Tome of Reversal). Returns null if none. */
    public List<Offer> revert(Player p, Location tableLoc) {
        var pdc = p.getPersistentDataContainer();
        String prev = pdc.get(key(tableLoc, "prev"), NbtKeys.STR);
        if (prev == null || prev.isBlank()) return null;
        String cur = pdc.get(key(tableLoc, "cur"), NbtKeys.STR);
        pdc.set(key(tableLoc, "cur"), NbtKeys.STR, prev);
        if (cur != null) pdc.set(key(tableLoc, "prev"), NbtKeys.STR, cur);
        List<Offer> out = new ArrayList<>();
        for (String s : prev.split(",")) if (!s.isBlank()) out.add(Offer.deserialize(s));
        return out;
    }

    /** Called after the player consumes one offer — clears offers so a fresh roll happens next visit. */
    public void consumeOffers(Player p, Location tableLoc) {
        var pdc = p.getPersistentDataContainer();
        pdc.remove(key(tableLoc, "cur"));
        // keep prev for one more reversal cycle
    }

    private List<Offer> rollAndStore(Player p, Location tableLoc) {
        int maxTier = tierFromBookshelves(tableLoc.getBlock());
        int per = Math.max(1, cfg.main().getInt("table.options-per-tier", 3));
        List<Offer> offers = new ArrayList<>();
        // Roll one option for each tier (1..maxTier). If maxTier<3, higher tier slots are empty.
        for (int tier = 1; tier <= 3; tier++) {
            if (tier > maxTier) continue;
            List<EnchantDef> pool = reg.rollable(tier);
            if (pool.isEmpty()) continue;
            int totalWeight = 0;
            for (EnchantDef d : pool) totalWeight += Math.max(1, d.weight());
            int pick = random.nextInt(totalWeight);
            EnchantDef chosen = pool.get(0);
            int acc = 0;
            for (EnchantDef d : pool) {
                acc += Math.max(1, d.weight());
                if (pick < acc) { chosen = d; break; }
            }
            int level = Math.min(chosen.maxLevel(), Math.max(1, tier));
            offers.add(new Offer(chosen.id(), level, tier));
        }
        // Persist
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < offers.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(offers.get(i).serialize());
        }
        p.getPersistentDataContainer().set(key(tableLoc, "cur"), NbtKeys.STR, sb.toString());
        return offers;
    }
}
