package ir.mohammadhadi.enchantcore.table;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.book.BookFactory;
import ir.mohammadhadi.enchantcore.book.CategoryBookFactory;
import ir.mohammadhadi.enchantcore.config.ConfigManager;
import ir.mohammadhadi.enchantcore.config.EnchantDef;
import ir.mohammadhadi.enchantcore.config.EnchantRegistry;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EnchantingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * Hooks into the vanilla enchanting table so that:
 *   1. Only CategoryBook items are accepted in its input slot.
 *   2. Offers are rolled from our custom enchant registry, filtered by that book's category.
 *   3. Choosing an offer produces a proper enchanted book (BookFactory) with ONE enchant.
 *
 * Per-player offer state is stored on the player's PDC keyed by table coords so it survives reload.
 */
public class VanillaTableListener implements Listener {

    private final EnchantCore plugin;
    private final ConfigManager cfg;
    private final EnchantRegistry reg;
    private final Random random = new Random();

    public VanillaTableListener(EnchantCore plugin, ConfigManager cfg, EnchantRegistry reg) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.reg = reg;
    }

    /** Key: encoded offers "id:level:cost:tier,..."   Per-(player, category) so books don't leak state. */
    private NamespacedKey offersKey(Player p, EnchantDef.Category cat) {
        return new NamespacedKey(plugin, "vt_offers_" + cat.name().toLowerCase() + "_" + p.getUniqueId());
    }

    private NamespacedKey prevOffersKey(Player p, EnchantDef.Category cat) {
        return new NamespacedKey(plugin, "vt_prev_" + cat.name().toLowerCase() + "_" + p.getUniqueId());
    }

    private static EnchantDef.Category categoryOf(ItemStack it) {
        var c = CategoryBookFactory.categoryOf(it);
        if (c != null) return c;
        if (it != null && it.getType() == Material.BOOK) return EnchantDef.Category.UNIVERSAL;
        return null;
    }

    /** Filter input slot + handle Tomes clicked with a book present. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInvClick(InventoryClickEvent e) {
        if (!(e.getInventory() instanceof EnchantingInventory einv)) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        // Only care about clicks IN the enchant inventory itself (not player's own inv)
        if (e.getClickedInventory() != einv) return;
        int slot = e.getRawSlot();

        if (slot != 0) return; // only the input slot

        ItemStack cursor = e.getCursor();
        ItemStack present = einv.getItem(0); // current item in slot 0

        // ─── Tome place-in-slot flow ───
        // Player picks up a Tome, drops it INTO the slot (that already has a book).
        // We consume the tome, keep the book, and reroll/revert offers.
        var tomeType = ir.mohammadhadi.enchantcore.tome.TomeFactory.typeOf(cursor);
        EnchantDef.Category cat = categoryOf(present);
        if (tomeType != null && cat != null) {
            e.setCancelled(true);
            final var pdc = p.getPersistentDataContainer();
            final NamespacedKey ck = offersKey(p, cat);
            final NamespacedKey pk = prevOffersKey(p, cat);
            final ItemStack bookSnapshot = present.clone();
            final var tomeFinal = tomeType;

            // Do the cursor decrement + reroll on the next tick to avoid the setCancelled revert race.
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                ItemStack curNow = p.getItemOnCursor();
                if (curNow == null || ir.mohammadhadi.enchantcore.tome.TomeFactory.typeOf(curNow) != tomeFinal) return;
                curNow.setAmount(curNow.getAmount() - 1);
                p.setItemOnCursor(curNow.getAmount() > 0 ? curNow : null);

                if (tomeFinal == ir.mohammadhadi.enchantcore.tome.TomeFactory.Type.RENEWAL) {
                    String curOff = pdc.get(ck, PersistentDataType.STRING);
                    if (curOff != null && !curOff.isBlank()) pdc.set(pk, PersistentDataType.STRING, curOff);
                    pdc.remove(ck);
                    forceReprepare(p, einv, bookSnapshot);
                    p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.4f);
                    p.sendMessage(ItemUtil.mm("<green>Offers rerolled."));
                } else {
                    String prev = pdc.get(pk, PersistentDataType.STRING);
                    if (prev == null || prev.isBlank()) {
                        p.sendMessage(ItemUtil.mm("<red>No previous offers to revert to."));
                        // hand the tome back — nothing happened
                        ItemStack refund = ir.mohammadhadi.enchantcore.tome.TomeFactory.build(cfg, tomeFinal);
                        var lo = p.getInventory().addItem(refund);
                        for (ItemStack it : lo.values()) p.getWorld().dropItemNaturally(p.getLocation(), it);
                        return;
                    }
                    String curOff = pdc.get(ck, PersistentDataType.STRING);
                    pdc.set(ck, PersistentDataType.STRING, prev);
                    if (curOff != null) pdc.set(pk, PersistentDataType.STRING, curOff);
                    forceReprepare(p, einv, bookSnapshot);
                    p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_BEACON_DEACTIVATE, 1f, 1.4f);
                    p.sendMessage(ItemUtil.mm("<green>Reverted."));
                }
            });
            return;
        }

        // ─── Placement filter: only accept CategoryBook or vanilla BOOK ───
        if (cursor != null && !cursor.getType().isAir()) {
            boolean okCursor = CategoryBookFactory.isCategoryBook(cursor) || cursor.getType() == Material.BOOK;
            if (!okCursor) {
                e.setCancelled(true);
                p.sendMessage(ItemUtil.mm("<red>Only a Book (or Book of X) can go here."));
            }
        }
    }

    /**
     * Force the vanilla enchanting UI to reroll offers: remove the input, then re-set it
     * next tick. This fires a fresh PrepareItemEnchantEvent for us.
     */
    private void forceReprepare(Player p, EnchantingInventory einv, ItemStack book) {
        einv.setItem(0, null);
        ItemStack snapshot = book.clone();
        plugin.getServer().getScheduler().runTask(plugin, () -> einv.setItem(0, snapshot));
    }

    /**
     * Force a re-preview that reuses the currently-stored offers (used by REVERSAL —
     * we already set the "current" pointer to the previous set, and onPrepare will re-render).
     * Effectively same as forceReprepare, since onPrepare will read PDC and use it.
     */
    private void forceReprepareUsingStored(Player p, EnchantingInventory einv, ItemStack book) {
        // Same mechanism — onPrepare respects existing PDC if set (we do this in the roll code).
        // We simply need to re-open the UI so vanilla asks for offers again.
        forceReprepare(p, einv, book);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareItemEnchantEvent e) {
        ItemStack input = e.getItem();
        EnchantDef.Category cat = CategoryBookFactory.categoryOf(input);
        // Vanilla minecraft:book acts as UNIVERSAL input
        if (cat == null && input != null && input.getType() == Material.BOOK) {
            cat = EnchantDef.Category.UNIVERSAL;
        }
        if (cat == null) {
            // Not our book — clear offers so vanilla can't pick anything weird
            for (int i = 0; i < e.getOffers().length; i++) e.getOffers()[i] = null;
            return;
        }

        int shelves = e.getEnchantmentBonus();
        int tier = tierFromShelves(shelves);

        List<EnchantDef> pool = new ArrayList<>();
        for (EnchantDef d : reg.all()) {
            // Universal book (cat == UNIVERSAL): pool is EVERY enchant
            // Regular book: enchant must be in that category (or itself UNIVERSAL)
            boolean matches = (cat == EnchantDef.Category.UNIVERSAL) || d.inCategory(cat);
            if (!matches) continue;
            if (d.minTier() > tier) continue;
            pool.add(d);
        }
        if (pool.isEmpty()) {
            for (int i = 0; i < e.getOffers().length; i++) e.getOffers()[i] = null;
            return;
        }

        int[] costL = cfg.main().getIntegerList("table.level-cost").stream().mapToInt(Integer::intValue).toArray();
        StringBuilder store = new StringBuilder();

        // If we already have offers stored for THIS category, replay them so the UI matches.
        String existing = e.getEnchanter().getPersistentDataContainer().get(offersKey(e.getEnchanter(), cat), PersistentDataType.STRING);
        if (existing != null && !existing.isBlank()) {
            String[] rows = existing.split(",");
            for (int i = 0; i < rows.length && i < e.getOffers().length; i++) {
                String[] pf = rows[i].split(":");
                if (pf.length < 4) continue;
                EnchantDef d = reg.get(pf[0]);
                if (d == null) continue;
                int lvl = Integer.parseInt(pf[1]);
                int lc = Integer.parseInt(pf[2]);
                e.getOffers()[i] = new EnchantmentOffer(displayIconFor(d), lvl, lc);
            }
            return;
        }

        for (int slot = 0; slot < 3 && slot < e.getOffers().length; slot++) {
            int slotTier = Math.min(slot + 1, tier);
            EnchantDef pick = weightedPick(pool, slotTier);
            if (pick == null) { e.getOffers()[slot] = null; continue; }
            int level = Math.min(pick.maxLevel(), Math.max(1, slotTier));
            int lc = slot < costL.length ? costL[slot] : (slot + 1);

            // Display offer: use a real vanilla enchant as icon (pick first available) since
            // the vanilla enchant table UI can only render real Enchantment objects.
            org.bukkit.enchantments.Enchantment icon = displayIconFor(pick);
            EnchantmentOffer off = new EnchantmentOffer(icon, level, lc);
            e.getOffers()[slot] = off;

            if (store.length() > 0) store.append(",");
            store.append(pick.id()).append(":").append(level).append(":").append(lc)
                    .append(":").append(slotTier).append(":").append(shelves);
        }

        // Persist for EnchantItemEvent — but move previous to "prev" first (per category)
        var pdc = e.getEnchanter().getPersistentDataContainer();
        String cur = pdc.get(offersKey(e.getEnchanter(), cat), PersistentDataType.STRING);
        if (cur != null && !cur.isBlank()) pdc.set(prevOffersKey(e.getEnchanter(), cat), PersistentDataType.STRING, cur);
        pdc.set(offersKey(e.getEnchanter(), cat), PersistentDataType.STRING, store.toString());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent e) {
        Player p = e.getEnchanter();
        ItemStack input = e.getItem();
        EnchantDef.Category cat = CategoryBookFactory.categoryOf(input);
        if (cat == null && input != null && input.getType() == Material.BOOK) cat = EnchantDef.Category.UNIVERSAL;
        if (cat == null) return;

        // We handle EVERYTHING manually to avoid vanilla applying nothing then failing to consume.
        e.setCancelled(true);

        String stored = p.getPersistentDataContainer().get(offersKey(p, cat), PersistentDataType.STRING);
        if (stored == null || stored.isBlank()) return;

        String[] parts = stored.split(",");
        int slot = e.whichButton();
        if (slot < 0 || slot >= parts.length) return;

        String[] pf = parts[slot].split(":");
        if (pf.length < 4) return;
        EnchantDef def = reg.get(pf[0]);
        if (def == null) return;
        int level = Integer.parseInt(pf[1]);
        int cost = Integer.parseInt(pf[2]);
        int tier = Integer.parseInt(pf[3]);
        int shelves = pf.length >= 5 ? safeInt(pf[4], 0) : 0;
        int shatter = shatterForSlot(slot, shelves);
        int lapisCost = 1 + slot; // 1/2/3 lapis for tier 1/2/3

        // XP levels check
        if (p.getLevel() < cost) {
            p.sendMessage(ItemUtil.mm("<red>Not enough XP levels."));
            return;
        }

        // Lapis check (from the enchanting inventory slot 1)
        EnchantingInventory einv = (EnchantingInventory) e.getInventory();
        ItemStack lapis = einv.getSecondary();
        int have = (lapis == null || lapis.getType() != Material.LAPIS_LAZULI) ? 0 : lapis.getAmount();
        if (have < lapisCost) {
            p.sendMessage(ItemUtil.mm("<red>Not enough Lapis Lazuli."));
            return;
        }

        // Consume input book (one)
        input.setAmount(input.getAmount() - 1);
        einv.setItem(0, input.getAmount() > 0 ? input : null);

        // Consume lapis
        lapis.setAmount(lapis.getAmount() - lapisCost);
        einv.setItem(1, lapis.getAmount() > 0 ? lapis : null);

        // Consume XP levels
        p.setLevel(p.getLevel() - cost);

        // Give the enchanted book NEXT TICK (so vanilla doesn't stomp on it)
        ItemStack outBook = BookFactory.build(def, level, tier, shatter);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            var leftover = p.getInventory().addItem(outBook);
            for (ItemStack it : leftover.values()) p.getWorld().dropItemNaturally(p.getLocation(), it);
            // FX
            p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1f);
        });

        // Clear stored offers for this category so a fresh set rolls next visit
        p.getPersistentDataContainer().remove(offersKey(p, cat));
    }

    /** Redirect right-click on enchanting table to our GUI (handled in TableInteractListener). */
    @EventHandler
    public void ignoreDirect(PlayerInteractEvent e) { /* handled in TableInteractListener */ }

    private int tierFromShelves(int shelves) {
        // shelves is vanilla's bookshelf bonus. Map to tiers. Never falls below 1 so
        // that the table still shows offers (at level 1) when there are no shelves.
        int t3 = cfg.main().getInt("table.bookshelves-tier3", 20);
        int t2 = cfg.main().getInt("table.bookshelves-tier2", 12);
        int t1 = cfg.main().getInt("table.bookshelves-tier1", 0);
        if (shelves >= t3) return 3;
        if (shelves >= t2) return 2;
        if (shelves >= t1) return 1;
        return 1;
    }

    private int shatterForSlot(int slot, int shelves) {
        var sec = cfg.main().getConfigurationSection("shatter.by-slot");
        int base;
        if (sec != null && sec.contains(String.valueOf(slot))) {
            base = sec.getInt(String.valueOf(slot));
        } else {
            base = switch (slot) { case 0 -> 25; case 1 -> 20; default -> 15; };
        }
        int bonusMax = cfg.main().getInt("shatter.low-shelf-bonus-max", 10);
        int bonusZero = Math.max(1, cfg.main().getInt("shatter.low-shelf-bonus-zero-at", 20));
        int bonus = (int) Math.round(bonusMax * Math.max(0, bonusZero - shelves) / (double) bonusZero);
        return Math.max(0, base + bonus);
    }

    private static int safeInt(String s, int def) {
        try { return Integer.parseInt(s); } catch (Exception ex) { return def; }
    }

    private EnchantDef weightedPick(List<EnchantDef> pool, int tier) {
        List<EnchantDef> filtered = new ArrayList<>();
        for (EnchantDef d : pool) if (d.minTier() <= tier) filtered.add(d);
        if (filtered.isEmpty()) return null;
        int total = 0;
        for (EnchantDef d : filtered) total += Math.max(1, d.weight());
        int r = random.nextInt(total);
        int acc = 0;
        for (EnchantDef d : filtered) {
            acc += Math.max(1, d.weight());
            if (r < acc) return d;
        }
        return filtered.get(0);
    }

    private org.bukkit.enchantments.Enchantment displayIconFor(EnchantDef def) {
        if (!def.custom() && def.vanillaEnchant() != null) return def.vanillaEnchant();
        for (EnchantDef.Category c : def.categories()) {
            switch (c) {
                case SWORD, AXE -> { return org.bukkit.enchantments.Enchantment.SHARPNESS; }
                case PICKAXE, SHOVEL, HOE -> { return org.bukkit.enchantments.Enchantment.EFFICIENCY; }
                case BOW, CROSSBOW -> { return org.bukkit.enchantments.Enchantment.POWER; }
                case HELMET, CHESTPLATE, LEGGINGS, BOOTS, SHIELD, ELYTRA -> { return org.bukkit.enchantments.Enchantment.PROTECTION; }
                default -> {}
            }
        }
        return org.bukkit.enchantments.Enchantment.UNBREAKING;
    }
}
