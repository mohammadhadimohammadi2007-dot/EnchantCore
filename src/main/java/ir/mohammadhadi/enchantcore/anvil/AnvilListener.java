package ir.mohammadhadi.enchantcore.anvil;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.book.BookFactory;
import ir.mohammadhadi.enchantcore.config.ConfigManager;
import ir.mohammadhadi.enchantcore.config.EnchantDef;
import ir.mohammadhadi.enchantcore.config.EnchantRegistry;
import ir.mohammadhadi.enchantcore.rune.RuneFactory;
import ir.mohammadhadi.enchantcore.shatter.ShatterService;
import ir.mohammadhadi.enchantcore.slot.SlotService;
import ir.mohammadhadi.enchantcore.tome.TomeFactory;
import ir.mohammadhadi.enchantcore.util.ItemUtil;
import ir.mohammadhadi.enchantcore.util.NbtKeys;
import net.kyori.adventure.text.Component;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Handles all custom-book / rune / ash combinations at the vanilla Anvil.
 * All output items are freshly cloned before being assigned to slot 2 to prevent dupe.
 */
public class AnvilListener implements Listener {

    private final EnchantCore plugin;
    private final SlotService slots;
    private final EnchantRegistry reg;
    private final ConfigManager cfg;
    private final Random random = new Random();

    public AnvilListener(EnchantCore plugin, SlotService slots, EnchantRegistry reg, ConfigManager cfg) {
        this.plugin = plugin;
        this.slots = slots;
        this.reg = reg;
        this.cfg = cfg;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPrepare(PrepareAnvilEvent e) {
        AnvilInventory inv = e.getInventory();
        ItemStack left = inv.getItem(0);
        ItemStack right = inv.getItem(1);
        if (left == null || right == null) return;

        // Reject any operation involving a shattered item — repair only via Pebble/Ashes.
        if (ShatterService.isShattered(left) || ShatterService.isShattered(right)) {
            e.setResult(null);
            return;
        }

        // Ash + our enchanted book (either order) → new book with lower shatter%
        ItemStack bookSide = null, ashSide = null;
        if (BookFactory.isEnchantBook(left) && TomeFactory.isAsh(right))  { bookSide = left;  ashSide = right; }
        else if (BookFactory.isEnchantBook(right) && TomeFactory.isAsh(left)) { bookSide = right; ashSide = left; }
        if (bookSide != null) {
            int cur = BookFactory.shatterPercent(bookSide);
            int red = cfg.main().getInt("shatter.ash-reduction-per-use", 5);
            int min = cfg.main().getInt("shatter.min-percent", 0);
            int next = Math.max(min, cur - red);
            if (next == cur) { e.setResult(null); return; }
            ItemStack out = bookSide.clone();
            BookFactory.setShatterPercent(out, next);
            e.setResult(out);
            e.getInventory().setRepairCost(ashXpCost());
            return;
        }

        // Rune (either order) + non-rune item
        var runeType = RuneFactory.typeOf(right);
        ItemStack target = left;
        if (runeType == null) {
            runeType = RuneFactory.typeOf(left);
            target = right;
        }
        if (runeType != null && target != null && RuneFactory.typeOf(target) == null) {
            handleRunePreview(e, target, runeType);
            return;
        }

        // Our enchanted book (either order) + a compatible tool on the other side
        ItemStack bookApply = null, toolApply = null;
        if (BookFactory.isEnchantBook(right) && !BookFactory.isEnchantBook(left)) { bookApply = right; toolApply = left; }
        else if (BookFactory.isEnchantBook(left) && !BookFactory.isEnchantBook(right)) { bookApply = left; toolApply = right; }
        if (bookApply != null) {
            handleBookPreview(e, toolApply, bookApply);
            return;
        }
    }

    private void handleBookPreview(PrepareAnvilEvent e, ItemStack tool, ItemStack book) {
        String enchId = BookFactory.enchantId(book);
        EnchantDef def = reg.get(enchId);
        if (def == null) { e.setResult(null); return; }
        if (!reg.canApply(def, tool.getType())) { e.setResult(null); return; }
        int max = slots.getMaxSlots(tool);
        int used = slots.getUsedSlots(tool);
        if (max <= 0 || used >= max) { e.setResult(null); return; }
        String csv = tool.getItemMeta().getPersistentDataContainer().getOrDefault(NbtKeys.ENCHANT_LIST, NbtKeys.STR, "");
        for (String s : csv.split(",")) {
            if (s.isBlank()) continue;
            String id = s.split(":")[0];
            if (id.equals(enchId)) { e.setResult(null); return; }
            EnchantDef existing = reg.get(id);
            if (existing != null && existing.incompatible() != null && existing.incompatible().contains(enchId)) { e.setResult(null); return; }
            if (def.incompatible() != null && def.incompatible().contains(id)) { e.setResult(null); return; }
        }
        // Real preview: actually apply the enchant to the clone so the player sees the new lore.
        ItemStack out = tool.clone();
        applyEnchantToItem(out, def, BookFactory.level(book));
        slots.useOneSlot(out);
        slots.refreshLore(out);
        e.setResult(out);
        e.getInventory().setRepairCost(bookXpCost(book));
    }

    private void handleRunePreview(PrepareAnvilEvent e, ItemStack target, RuneFactory.Type type) {
        ItemStack out = target.clone();
        switch (type) {
            case POWER -> {
                if (!raiseAllLevels(out)) { e.setResult(null); return; }
            }
            case SLOT -> {
                if (!slots.addOneSlot(out)) { e.setResult(null); return; }
            }
            case PROTECTION -> {
                if (ShatterService.hasProtection(out)) { e.setResult(null); return; }
                ShatterService.setProtection(out, true);
            }
        }
        slots.refreshLore(out);
        e.setResult(out);
        e.getInventory().setRepairCost(runeXpCost(type));
    }

    private int bookXpCost(ItemStack book) {
        int tier = BookFactory.tier(book);
        return cfg.main().getInt("anvil.book-xp-cost." + tier, 5 * Math.max(1, tier));
    }

    private int runeXpCost(RuneFactory.Type t) {
        return cfg.main().getInt("anvil.rune-xp-cost." + t.name().toLowerCase(), 10);
    }

    private int ashXpCost() {
        return cfg.main().getInt("anvil.ash-xp-cost", 2);
    }

    /**
     * Real work happens here — never trust the previewed result on its own; recompute and atomically place.
     * Dupe-safe:
     *  1. cancel the event
     *  2. give the player a fresh cloned final item
     *  3. clear both input slots
     *  4. do not rely on event.getCurrentItem() or getCursor() references
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (e.getInventory().getType() != InventoryType.ANVIL) return;
        if (e.getRawSlot() != 2) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;

        AnvilInventory inv = (AnvilInventory) e.getInventory();
        ItemStack left = inv.getItem(0);
        ItemStack right = inv.getItem(1);
        ItemStack result = inv.getItem(2);
        if (left == null || right == null || result == null) return;

        // Reject any operation involving a shattered item
        if (ShatterService.isShattered(left) || ShatterService.isShattered(right)) {
            e.setCancelled(true);
            p.sendMessage(ItemUtil.mm("<red>Shattered items must be repaired at the Fracture Forge."));
            return;
        }

        // Detect operation (commutative)
        ItemStack ashBook = null, ashSide = null;
        int ashBookSlot = -1, ashSideSlot = -1;
        if (BookFactory.isEnchantBook(left) && TomeFactory.isAsh(right))  { ashBook = left;  ashSide = right; ashBookSlot = 0; ashSideSlot = 1; }
        else if (BookFactory.isEnchantBook(right) && TomeFactory.isAsh(left)) { ashBook = right; ashSide = left; ashBookSlot = 1; ashSideSlot = 0; }
        boolean ashOp = ashBook != null;

        ItemStack bookApply = null, toolApply = null;
        int bookApplySlot = -1, toolApplySlot = -1;
        if (!ashOp && BookFactory.isEnchantBook(right) && !BookFactory.isEnchantBook(left)) { bookApply = right; toolApply = left; bookApplySlot = 1; toolApplySlot = 0; }
        else if (!ashOp && BookFactory.isEnchantBook(left) && !BookFactory.isEnchantBook(right)) { bookApply = left; toolApply = right; bookApplySlot = 0; toolApplySlot = 1; }
        boolean bookOp = bookApply != null;

        RuneFactory.Type runeType = null;
        ItemStack runeTarget = null;
        if (!ashOp && !bookOp) {
            if (RuneFactory.typeOf(right) != null && RuneFactory.typeOf(left) == null) { runeType = RuneFactory.typeOf(right); runeTarget = left; }
            else if (RuneFactory.typeOf(left) != null && RuneFactory.typeOf(right) == null) { runeType = RuneFactory.typeOf(left); runeTarget = right; }
        }
        boolean runeOp = runeType != null && runeTarget != null;

        if (!ashOp && !bookOp && !runeOp) return;

        e.setCancelled(true);

        // Determine actual final item afresh
        if (ashOp) {
            int cur = BookFactory.shatterPercent(ashBook);
            int red = cfg.main().getInt("shatter.ash-reduction-per-use", 5);
            int min = cfg.main().getInt("shatter.min-percent", 0);
            int next = Math.max(min, cur - red);
            if (next == cur) {
                p.sendMessage(ItemUtil.mm(cfg.msg("anvil.ash-min")));
                return;
            }
            int xp = ashXpCost();
            if (p.getLevel() < xp && p.getGameMode() != org.bukkit.GameMode.CREATIVE) {
                p.sendMessage(ItemUtil.mm("<red>Not enough XP levels."));
                return;
            }
            ItemStack finalItem = ashBook.clone();
            BookFactory.setShatterPercent(finalItem, next);
            ashSide.setAmount(ashSide.getAmount() - 1);
            inv.setItem(ashSideSlot, ashSide.getAmount() > 0 ? ashSide : null);
            inv.setItem(ashBookSlot, null);
            if (p.getGameMode() != org.bukkit.GameMode.CREATIVE) p.setLevel(p.getLevel() - xp);
            deliver(p, finalItem, e.getClick());
            damageAnvil(p);
            p.sendMessage(ItemUtil.mm(cfg.msg("anvil.ash-applied")));
            return;
        }

        if (bookOp) {
            ItemStack tool = toolApply;
            ItemStack book = bookApply;
            String enchId = BookFactory.enchantId(book);
            EnchantDef def = reg.get(enchId);
            if (def == null) return;
            if (!reg.canApply(def, tool.getType())) {
                p.sendMessage(ItemUtil.mm(cfg.msg("anvil.wrong-item")));
                return;
            }
            int max = slots.getMaxSlots(tool);
            int used = slots.getUsedSlots(tool);
            if (max <= 0 || used >= max) {
                p.sendMessage(ItemUtil.mm(cfg.msg("anvil.no-slot")));
                return;
            }
            int level = BookFactory.level(book);
            int shatter = BookFactory.shatterPercent(book);
            int xp = bookXpCost(book);
            if (p.getLevel() < xp && p.getGameMode() != org.bukkit.GameMode.CREATIVE) {
                p.sendMessage(ItemUtil.mm("<red>Not enough XP levels."));
                return;
            }

            // ── Shatter roll ──
            boolean shattered = random.nextInt(100) < shatter;

            // ── Consume book & tool from anvil regardless (dupe safety) ──
            inv.setItem(toolApplySlot, null);
            book.setAmount(book.getAmount() - 1);
            inv.setItem(bookApplySlot, book.getAmount() > 0 ? book : null);
            if (p.getGameMode() != org.bukkit.GameMode.CREATIVE) p.setLevel(p.getLevel() - xp);

            if (shattered) {
                if (ShatterService.hasProtection(tool) && cfg.main().getBoolean("shatter.protection-rune-consumed-on-block", true)) {
                    ItemStack out = tool.clone();
                    ShatterService.setProtection(out, false);
                    // enchant still applied? OR wasted? OR wasted enchant is the classic OR feel
                    // choice: enchant is NOT applied (matches OR — protection saves the item but not the enchant)
                    deliver(p, out, e.getClick());
                    p.sendMessage(ItemUtil.mm(cfg.msg("anvil.protected")));
                    return;
                }
                ItemStack out = tool.clone();
                ShatterService.markShattered(out);
                deliver(p, out, e.getClick());
                p.sendMessage(ItemUtil.mm(cfg.msg("anvil.shattered")));
                return;
            }

            // ── Apply ──
            ItemStack out = tool.clone();
            applyEnchantToItem(out, def, level);
            slots.useOneSlot(out);
            slots.refreshLore(out);
            deliver(p, out, e.getClick());
            damageAnvil(p);
            p.sendMessage(ItemUtil.mm(cfg.msg("anvil.applied")));
            return;
        }

        if (runeOp) {
            RuneFactory.Type type = runeType;
            ItemStack target = runeTarget;
            int xp = runeXpCost(type);
            if (p.getLevel() < xp && p.getGameMode() != org.bukkit.GameMode.CREATIVE) {
                p.sendMessage(ItemUtil.mm("<red>Not enough XP levels."));
                return;
            }
            ItemStack out = target.clone();
            switch (type) {
                case POWER -> {
                    if (!raiseAllLevels(out)) { p.sendMessage(ItemUtil.mm(cfg.msg("anvil.power-nothing"))); return; }
                }
                case SLOT -> {
                    if (!slots.addOneSlot(out)) { p.sendMessage(ItemUtil.mm(cfg.msg("anvil.slot-cap"))); return; }
                }
                case PROTECTION -> {
                    if (ShatterService.hasProtection(out)) return;
                    ShatterService.setProtection(out, true);
                }
            }
            slots.refreshLore(out);
            inv.setItem(0, null);
            inv.setItem(1, null);
            if (p.getGameMode() != org.bukkit.GameMode.CREATIVE) p.setLevel(p.getLevel() - xp);
            deliver(p, out, e.getClick());
            damageAnvil(p);
            p.sendMessage(ItemUtil.mm(cfg.msg("anvil.applied")));
            return;
        }
    }

    /** Damages the anvil block the player is using, chance-based like vanilla (~12%). */
    private void damageAnvil(Player p) {
        org.bukkit.block.Block anvil = null;
        // Find the closest anvil block near the player
        org.bukkit.Location loc = p.getLocation();
        double best = Double.MAX_VALUE;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    org.bukkit.block.Block b = loc.clone().add(dx, dy, dz).getBlock();
                    org.bukkit.Material m = b.getType();
                    if (m != org.bukkit.Material.ANVIL && m != org.bukkit.Material.CHIPPED_ANVIL && m != org.bukkit.Material.DAMAGED_ANVIL) continue;
                    double d = b.getLocation().distanceSquared(loc);
                    if (d < best) { best = d; anvil = b; }
                }
            }
        }
        if (anvil == null) return;
        if (random.nextInt(100) >= 12) return;
        org.bukkit.Material m = anvil.getType();
        if (m == org.bukkit.Material.ANVIL) anvil.setType(org.bukkit.Material.CHIPPED_ANVIL);
        else if (m == org.bukkit.Material.CHIPPED_ANVIL) anvil.setType(org.bukkit.Material.DAMAGED_ANVIL);
        else if (m == org.bukkit.Material.DAMAGED_ANVIL) {
            anvil.setType(org.bukkit.Material.AIR);
            anvil.getWorld().playSound(anvil.getLocation(), org.bukkit.Sound.BLOCK_ANVIL_DESTROY, 1.0f, 1.0f);
        }
    }

    private void deliver(Player p, ItemStack out, ClickType click) {
        // Number key swap: place in that hotbar slot
        // Shift click: send to inventory
        // Default: put on cursor if empty, else add to inv
        if (click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT) {
            var leftover = p.getInventory().addItem(out);
            for (ItemStack it : leftover.values()) p.getWorld().dropItemNaturally(p.getLocation(), it);
            return;
        }
        if (p.getItemOnCursor() == null || p.getItemOnCursor().getType().isAir()) {
            p.setItemOnCursor(out);
            return;
        }
        var leftover = p.getInventory().addItem(out);
        for (ItemStack it : leftover.values()) p.getWorld().dropItemNaturally(p.getLocation(), it);
    }

    private void applyEnchantToItem(ItemStack out, EnchantDef def, int level) {
        ItemMeta meta = out.getItemMeta();
        if (meta == null) return;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String csv = pdc.getOrDefault(NbtKeys.ENCHANT_LIST, NbtKeys.STR, "");
        if (!csv.isBlank()) csv = csv + ",";
        csv = csv + def.id() + ":" + level;
        pdc.set(NbtKeys.ENCHANT_LIST, NbtKeys.STR, csv);

        // If vanilla, also add the real Bukkit enchantment (SlotService will hide the vanilla line)
        if (!def.custom() && def.vanillaEnchant() != null) {
            Enchantment ench = def.vanillaEnchant();
            if (out.getType() == org.bukkit.Material.ENCHANTED_BOOK && meta instanceof EnchantmentStorageMeta es) {
                es.addStoredEnchant(ench, level, true);
            } else {
                meta.addEnchant(ench, level, true);
            }
        }
        out.setItemMeta(meta);
    }

    /** Adds 1 to every enchant level in ENCHANT_LIST if under max. Returns true if any changed. */
    private boolean raiseAllLevels(ItemStack out) {
        ItemMeta meta = out.getItemMeta();
        if (meta == null) return false;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String csv = pdc.getOrDefault(NbtKeys.ENCHANT_LIST, NbtKeys.STR, "");
        if (csv.isBlank()) return false;
        boolean anyRaised = false;
        StringBuilder sb = new StringBuilder();
        String[] parts = csv.split(",");
        for (int i = 0; i < parts.length; i++) {
            String[] p = parts[i].split(":");
            if (p.length != 2) continue;
            String id = p[0];
            int lvl = Integer.parseInt(p[1]);
            EnchantDef def = reg.get(id);
            if (def == null) { if (i > 0) sb.append(","); sb.append(parts[i]); continue; }
            int newLvl = Math.min(lvl + 1, def.maxLevel());
            if (newLvl != lvl) {
                anyRaised = true;
                // update vanilla enchant map
                if (!def.custom() && def.vanillaEnchant() != null) {
                    meta.removeEnchant(def.vanillaEnchant());
                    meta.addEnchant(def.vanillaEnchant(), newLvl, true);
                }
            }
            if (i > 0) sb.append(",");
            sb.append(id).append(":").append(newLvl);
        }
        if (!anyRaised) return false;
        pdc.set(NbtKeys.ENCHANT_LIST, NbtKeys.STR, sb.toString());
        out.setItemMeta(meta);
        return true;
    }

    private static String roman(int n) {
        return switch (n) {
            case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V";
            default -> Integer.toString(n);
        };
    }
}
