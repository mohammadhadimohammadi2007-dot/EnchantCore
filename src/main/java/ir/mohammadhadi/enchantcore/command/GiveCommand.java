package ir.mohammadhadi.enchantcore.command;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.book.BookFactory;
import ir.mohammadhadi.enchantcore.book.CategoryBookFactory;
import ir.mohammadhadi.enchantcore.config.EnchantDef;
import ir.mohammadhadi.enchantcore.config.EnchantRegistry;
import ir.mohammadhadi.enchantcore.rune.RuneFactory;
import ir.mohammadhadi.enchantcore.tome.TomeFactory;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class GiveCommand {
    private GiveCommand() {}

    /** /ec give <type> <id?> [level] [tier] [target] */
    public static void run(EnchantCore plugin, EnchantRegistry reg, CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§b/ec give <book|rune|tome|ash> <id> [level] [tier] [player]");
            return;
        }
        String type = args[1].toLowerCase();
        Player target = null;
        if (sender instanceof Player p) target = p;
        // Last arg maybe a player
        if (args.length >= 3) {
            Player maybe = plugin.getServer().getPlayerExact(args[args.length - 1]);
            if (maybe != null) target = maybe;
        }
        if (target == null) { sender.sendMessage("§cSpecify a target player."); return; }

        switch (type) {
            case "book" -> {
                if (args.length < 3) { sender.sendMessage("§c/ec give book <enchantId> [level] [tier]"); return; }
                var def = reg.get(args[2]);
                if (def == null) { sender.sendMessage("§cUnknown enchant."); return; }
                int level = args.length >= 4 ? safe(args[3], 1) : 1;
                int tier = args.length >= 5 ? safe(args[4], 1) : 1;
                int shatter = shatterForTier(plugin, tier);
                ItemStack book = BookFactory.build(def, level, tier, shatter);
                target.getInventory().addItem(book);
                sender.sendMessage("§aGave book: " + def.id() + " " + level);
            }
            case "rune" -> {
                if (args.length < 3) { sender.sendMessage("§c/ec give rune <POWER|SLOT|PROTECTION>"); return; }
                RuneFactory.Type t;
                try { t = RuneFactory.Type.valueOf(args[2].toUpperCase()); }
                catch (Exception ex) { sender.sendMessage("§cUnknown rune."); return; }
                target.getInventory().addItem(RuneFactory.build(plugin.configManager(), t));
                sender.sendMessage("§aGave rune: " + t.name());
            }
            case "tome" -> {
                if (args.length < 3) { sender.sendMessage("§c/ec give tome <RENEWAL|REVERSAL>"); return; }
                TomeFactory.Type t;
                try { t = TomeFactory.Type.valueOf(args[2].toUpperCase()); }
                catch (Exception ex) { sender.sendMessage("§cUnknown tome."); return; }
                target.getInventory().addItem(TomeFactory.build(plugin.configManager(), t));
                sender.sendMessage("§aGave tome: " + t.name());
            }
            case "ash" -> {
                target.getInventory().addItem(TomeFactory.ash(plugin.configManager()));
                sender.sendMessage("§aGave 1 Ash.");
            }
            case "catbook" -> {
                if (args.length < 3) { sender.sendMessage("§c/ec give catbook <CATEGORY>"); return; }
                EnchantDef.Category c;
                try { c = EnchantDef.Category.valueOf(args[2].toUpperCase()); }
                catch (Exception ex) { sender.sendMessage("§cUnknown category."); return; }
                target.getInventory().addItem(CategoryBookFactory.build(plugin, c));
                sender.sendMessage("§aGave Book of " + c.name());
            }
            default -> sender.sendMessage("§cUnknown type.");
        }
    }

    private static int safe(String s, int def) {
        try { return Integer.parseInt(s); } catch (Exception ex) { return def; }
    }

    private static int shatterForTier(EnchantCore plugin, int tier) {
        // tier 1/2/3 → offer slot 0/1/2. Assume full bookshelves for /ec give (no shelf bonus).
        int slot = Math.max(0, Math.min(2, tier - 1));
        var sec = plugin.configManager().main().getConfigurationSection("shatter.by-slot");
        if (sec != null && sec.contains(String.valueOf(slot))) return sec.getInt(String.valueOf(slot));
        return switch (slot) { case 0 -> 25; case 1 -> 20; default -> 15; };
    }
}
