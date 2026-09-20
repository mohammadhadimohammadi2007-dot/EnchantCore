package ir.mohammadhadi.enchantcore.enchant;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.config.EnchantRegistry;
import ir.mohammadhadi.enchantcore.util.NbtKeys;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/**
 * Handles all "custom" enchants defined with custom: true in enchants.yml.
 * Reads each item's ENCHANT_LIST NBT and dispatches per event.
 */
public class CustomEnchantEngine implements Listener {

    private static final BlockFace[] FACES = {
            BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST
    };
    private static final EnumSet<Material> ORES;
    static {
        ORES = EnumSet.noneOf(Material.class);
        for (Material m : Material.values()) {
            String n = m.name();
            if (n.endsWith("_ORE") || m == Material.ANCIENT_DEBRIS) ORES.add(m);
        }
    }

    private final EnchantCore plugin;
    private final EnchantRegistry reg;
    private final Random random = new Random();
    private final NamespacedKey KEY_EXPLOSIVE_LVL;
    private final NamespacedKey KEY_HOMING_LVL;

    /** Cached FURNACE recipe results — one-time scan at init, avoids per-break iteration. */
    private final Map<Material, ItemStack> smeltCache = new EnumMap<>(Material.class);

    /** Recursion guard: block whose BlockBreakEvent we don't want re-chained. */
    private final ThreadLocal<Boolean> chaining = ThreadLocal.withInitial(() -> false);

    public CustomEnchantEngine(EnchantCore plugin, EnchantRegistry reg) {
        this.plugin = plugin;
        this.reg = reg;
        this.KEY_EXPLOSIVE_LVL = new NamespacedKey(plugin, "explosive_lvl");
        this.KEY_HOMING_LVL = new NamespacedKey(plugin, "homing_lvl");
        buildSmeltCache();
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::armorPassiveTick, 40L, 40L);
    }

    private void buildSmeltCache() {
        smeltCache.clear();
        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe r = it.next();
            if (!(r instanceof FurnaceRecipe fr)) continue;
            Material in = fr.getInput().getType();
            if (in.isAir()) continue;
            smeltCache.putIfAbsent(in, fr.getResult().clone());
        }
    }

    private Map<String, Integer> readEnchants(ItemStack it) {
        Map<String, Integer> out = new HashMap<>();
        if (it == null) return out;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return out;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String csv = pdc.getOrDefault(NbtKeys.ENCHANT_LIST, NbtKeys.STR, "");
        for (String s : csv.split(",")) {
            if (s.isBlank()) continue;
            String[] p = s.split(":");
            if (p.length != 2) continue;
            try { out.put(p[0], Integer.parseInt(p[1])); } catch (Exception ignored) {}
        }
        return out;
    }

    // ═════════════════════════ Combat ═════════════════════════
    @EventHandler
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        if (!(e.getEntity() instanceof LivingEntity target)) return;
        ItemStack weapon = p.getInventory().getItemInMainHand();
        Map<String, Integer> map = readEnchants(weapon);

        Integer bs = map.get("backstab");
        if (bs != null) {
            double dot = p.getLocation().getDirection().normalize().dot(target.getLocation().getDirection().normalize());
            if (dot > 0.5) e.setDamage(e.getDamage() * (1.0 + 0.20 * bs));
        }
        Integer leech = map.get("leech");
        if (leech != null && random.nextInt(100) < 10 * leech) {
            p.setHealth(Math.min(p.getHealth() + 2.0, p.getMaxHealth()));
        }
        Integer sweep = map.get("sweeping");
        if (sweep != null) {
            double radius = 1.5 + 0.5 * sweep;
            double sweepDamage = 1.0 + 0.5 * sweep;
            for (org.bukkit.entity.Entity nearby : target.getNearbyEntities(radius, 1.0, radius)) {
                if (nearby == p || nearby == target) continue;
                if (!(nearby instanceof LivingEntity le)) continue;
                le.damage(sweepDamage, p);
            }
            target.getWorld().spawnParticle(org.bukkit.Particle.SWEEP_ATTACK, target.getLocation(), 1);
        }
        Integer exec = map.get("executioner");
        if (exec != null) {
            double hpFrac = target.getHealth() / target.getMaxHealth();
            if (hpFrac < 0.3) e.setDamage(e.getDamage() * (1.0 + 0.35 * exec));
        }

        if (e.getEntity() instanceof Player defender) {
            ItemStack chest = defender.getInventory().getChestplate();
            Integer g = readEnchants(chest).get("guardian");
            if (g != null && defender.isBlocking()) {
                e.setDamage(e.getDamage() * (1.0 - 0.10 * g));
            }
        }
    }

    @EventHandler
    public void onFallDamage(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (!(e.getEntity() instanceof Player p)) return;
        Integer c = readEnchants(p.getInventory().getBoots()).get("cushion");
        if (c == null) return;
        e.setDamage(e.getDamage() * Math.max(0.0, 1.0 - 0.35 * c));
    }

    @EventHandler
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Integer retreat = readEnchants(p.getInventory().getLeggings()).get("retreat");
        if (retreat == null) return;
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.getHealth() <= 6.0)
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, retreat, true, false, false));
        }, 1L);
    }

    // ═════════════════════════ Bow / Crossbow ═════════════════════════
    @EventHandler
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        ItemStack bow = e.getBow();
        Map<String, Integer> map = readEnchants(bow);

        if (e.getProjectile() instanceof Arrow arrow) {
            Integer burst = map.get("burst");
            if (burst != null) {
                for (int i = 0; i < burst; i++) {
                    Arrow extra = p.launchProjectile(Arrow.class, arrow.getVelocity().clone().add(
                            new org.bukkit.util.Vector((random.nextDouble() - 0.5) * 0.2, 0, (random.nextDouble() - 0.5) * 0.2)));
                    extra.setDamage(arrow.getDamage() * 0.5);
                    extra.setShooter(p);
                }
            }
            Integer explosive = map.get("explosive");
            if (explosive != null) arrow.getPersistentDataContainer().set(KEY_EXPLOSIVE_LVL, NbtKeys.INT, explosive);
            Integer homing = map.get("homing");
            if (homing != null) {
                arrow.getPersistentDataContainer().set(KEY_HOMING_LVL, NbtKeys.INT, homing);
                trackArrow(arrow, homing);
            }
        }
    }

    @EventHandler
    public void onArrowHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Arrow a)) return;
        Integer lvl = a.getPersistentDataContainer().get(KEY_EXPLOSIVE_LVL, NbtKeys.INT);
        if (lvl == null) return;
        float power = 1.0f + 0.5f * lvl;
        a.getWorld().createExplosion(a.getLocation(), power, false, false);
        a.remove();
    }

    private void trackArrow(Arrow arrow, int level) {
        double range = 12.0 + 4.0 * level;
        int lifetime = 60;
        int[] tick = { 0 };
        int[] taskId = { -1 };
        taskId[0] = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            tick[0]++;
            if (arrow.isDead() || arrow.isOnGround() || tick[0] > lifetime) {
                plugin.getServer().getScheduler().cancelTask(taskId[0]);
                return;
            }
            LivingEntity closest = null;
            double best = range * range;
            for (org.bukkit.entity.Entity ne : arrow.getNearbyEntities(range, range, range)) {
                if (!(ne instanceof LivingEntity le)) continue;
                if (le.getType() == EntityType.PLAYER) continue;
                double d = ne.getLocation().distanceSquared(arrow.getLocation());
                if (d < best) { best = d; closest = le; }
            }
            if (closest == null) return;
            org.bukkit.util.Vector to = closest.getEyeLocation().toVector().subtract(arrow.getLocation().toVector()).normalize();
            arrow.setVelocity(arrow.getVelocity().clone().multiply(0.7).add(to.multiply(0.9)));
        }, 2L, 2L).getTaskId();
    }

    // ═════════════════════════ Block-break ═════════════════════════
    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (chaining.get()) return; // ignore re-entrance if something ever fires it recursively
        Player p = e.getPlayer();
        ItemStack tool = p.getInventory().getItemInMainHand();
        Map<String, Integer> map = readEnchants(tool);
        Block block = e.getBlock();
        Material blockMat = block.getType();

        boolean hasVein   = map.containsKey("vein_miner") && ORES.contains(blockMat);
        boolean hasSmelt  = map.containsKey("auto_smelt") && !map.containsKey("silk_touch");
        boolean hasSiphon = map.containsKey("siphon");
        boolean hasFeller = map.containsKey("tree_feller") && isLog(blockMat);

        if (!hasVein && !hasSmelt && !hasSiphon && !hasFeller) return;

        // Accumulate ALL drops (start + chained), so we apply auto_smelt / siphon uniformly.
        List<ItemStack> allDrops = new ArrayList<>(block.getDrops(tool));

        // Chain first (before vanilla removes the start block)
        if (hasVein) veinChain(p, tool, block, allDrops);
        if (hasFeller) treeChain(p, tool, block, allDrops);

        if (hasSmelt) {
            List<ItemStack> smelted = new ArrayList<>(allDrops.size());
            for (ItemStack d : allDrops) smelted.add(smelt(d));
            allDrops = smelted;
        }

        e.setDropItems(false);
        if (hasSiphon) {
            for (ItemStack it : allDrops) {
                var lo = p.getInventory().addItem(it);
                for (ItemStack l : lo.values()) p.getWorld().dropItemNaturally(p.getLocation(), l);
            }
        } else {
            for (ItemStack it : allDrops) block.getWorld().dropItemNaturally(block.getLocation(), it);
        }
    }

    private ItemStack smelt(ItemStack in) {
        ItemStack out = smeltCache.get(in.getType());
        if (out == null) return in;
        ItemStack copy = out.clone();
        copy.setAmount(in.getAmount());
        return copy;
    }

    /**
     * Vein miner: BFS from start using face-adjacency, ores-only, same material.
     * - Uses long-encoded coord set (no Block hashing).
     * - Only face neighbors (or 26-neighbor if configured).
     * - Recursion-guarded so our own setType/breakNaturally never re-triggers this handler.
     * - Applies tool durability per chained block.
     */
    private void veinChain(Player p, ItemStack tool, Block start, List<ItemStack> outDrops) {
        Material target = start.getType();
        int cap = plugin.getConfig().getInt("vein-miner.max-blocks", 32);
        boolean diagonal = plugin.getConfig().getBoolean("vein-miner.diagonal", false);
        int startX = start.getX(), startY = start.getY(), startZ = start.getZ();

        Deque<Block> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        visited.add(encode(startX, startY, startZ));
        enqueueNeighbors(start, queue, visited, diagonal);

        chaining.set(true);
        try {
            int mined = 0; // number of ADDITIONAL blocks (start is counted separately)
            while (!queue.isEmpty() && mined < cap - 1) {
                Block b = queue.poll();
                if (b.getType() != target) continue;
                // gather drops BEFORE clearing
                outDrops.addAll(b.getDrops(tool));
                b.setType(Material.AIR, false);
                damageTool(p, tool);
                mined++;
                enqueueNeighbors(b, queue, visited, diagonal);
            }
        } finally {
            chaining.remove();
        }
    }

    private void treeChain(Player p, ItemStack tool, Block start, List<ItemStack> outDrops) {
        Material target = start.getType();
        int cap = plugin.getConfig().getInt("tree-feller.max-blocks", 48);
        int startX = start.getX(), startY = start.getY(), startZ = start.getZ();
        Deque<Block> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        visited.add(encode(startX, startY, startZ));
        // Add only UP for trees (tree-shape)
        Block up = start.getRelative(BlockFace.UP);
        if (up.getType() == target) { visited.add(encode(up.getX(), up.getY(), up.getZ())); queue.add(up); }

        chaining.set(true);
        try {
            int mined = 0;
            while (!queue.isEmpty() && mined < cap - 1) {
                Block b = queue.poll();
                if (b.getType() != target) continue;
                outDrops.addAll(b.getDrops(tool));
                b.setType(Material.AIR, false);
                damageTool(p, tool);
                mined++;
                for (BlockFace f : FACES) {
                    Block n = b.getRelative(f);
                    long k = encode(n.getX(), n.getY(), n.getZ());
                    if (visited.add(k) && n.getType() == target) queue.add(n);
                }
            }
        } finally {
            chaining.remove();
        }
    }

    private void enqueueNeighbors(Block b, Deque<Block> queue, Set<Long> visited, boolean diagonal) {
        if (!diagonal) {
            for (BlockFace f : FACES) {
                Block n = b.getRelative(f);
                long k = encode(n.getX(), n.getY(), n.getZ());
                if (visited.add(k)) queue.add(n);
            }
            return;
        }
        int bx = b.getX(), by = b.getY(), bz = b.getZ();
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++) {
                    if ((dx | dy | dz) == 0) continue;
                    long k = encode(bx + dx, by + dy, bz + dz);
                    if (visited.add(k)) queue.add(b.getRelative(dx, dy, dz));
                }
    }

    private static long encode(int x, int y, int z) {
        // 26 bits X, 12 bits Y, 26 bits Z
        return ((long)(x & 0x3FFFFFF) << 38) | ((long)(y & 0xFFF) << 26) | (long)(z & 0x3FFFFFF);
    }

    private void damageTool(Player p, ItemStack tool) {
        if (tool == null || tool.getType().isAir()) return;
        ItemMeta meta = tool.getItemMeta();
        if (!(meta instanceof Damageable dam)) return;
        // Unbreaking (vanilla) already halves damage in vanilla — respect our own key too if present
        int newDmg = dam.getDamage() + 1;
        if (newDmg >= tool.getType().getMaxDurability()) {
            p.getInventory().setItemInMainHand(null);
            p.getWorld().playSound(p.getLocation(), org.bukkit.Sound.ENTITY_ITEM_BREAK, 1f, 1f);
            return;
        }
        dam.setDamage(newDmg);
        tool.setItemMeta(meta);
    }

    private boolean isLog(Material m) {
        String n = m.name();
        return n.endsWith("_LOG") || n.endsWith("_WOOD");
    }

    // ═════════════════════════ Death XP ═════════════════════════
    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (killer == null) return;
        ItemStack weapon = killer.getInventory().getItemInMainHand();
        Integer sc = readEnchants(weapon).get("soul_collector");
        if (sc == null) return;
        e.setDroppedExp(e.getDroppedExp() + (int) Math.ceil(e.getDroppedExp() * 0.5 * sc));
    }

    // ═════════════════════════ Armor passives ═════════════════════════
    private void armorPassiveTick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Integer v = readEnchants(p.getInventory().getBoots()).get("vaulting");
            if (v != null)
                p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 100, v - 1, true, false, false));
            Integer n = readEnchants(p.getInventory().getHelmet()).get("night_owl");
            if (n != null)
                p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 260, 0, true, false, false));
        }
    }
}
