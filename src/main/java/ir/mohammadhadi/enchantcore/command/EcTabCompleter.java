package ir.mohammadhadi.enchantcore.command;

import ir.mohammadhadi.enchantcore.EnchantCore;
import ir.mohammadhadi.enchantcore.config.EnchantDef;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class EcTabCompleter implements TabCompleter {

    private final EnchantCore plugin;
    public EcTabCompleter(EnchantCore plugin) { this.plugin = plugin; }

    private static final List<String> ROOT = List.of("reload", "give", "pebble", "phineas", "slots");
    private static final List<String> GIVE_TYPES = List.of("book", "rune", "tome", "ash", "catbook");
    private static final List<String> RUNE_TYPES = List.of("POWER", "SLOT", "PROTECTION");
    private static final List<String> TOME_TYPES = List.of("RENEWAL", "REVERSAL");

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : ROOT) if (s.startsWith(args[0].toLowerCase())) out.add(s);
            return out;
        }
        if (args[0].equalsIgnoreCase("give")) {
            if (args.length == 2) {
                for (String s : GIVE_TYPES) if (s.startsWith(args[1].toLowerCase())) out.add(s);
                return out;
            }
            String type = args[1].toLowerCase();
            if (args.length == 3) {
                switch (type) {
                    case "book" -> {
                        for (EnchantDef d : plugin.enchantRegistry().all())
                            if (d.id().startsWith(args[2].toLowerCase())) out.add(d.id());
                    }
                    case "rune" -> { for (String s : RUNE_TYPES) if (s.startsWith(args[2].toUpperCase())) out.add(s); }
                    case "tome" -> { for (String s : TOME_TYPES) if (s.startsWith(args[2].toUpperCase())) out.add(s); }
                    case "catbook" -> {
                        for (EnchantDef.Category c : EnchantDef.Category.values())
                            if (c.name().startsWith(args[2].toUpperCase())) out.add(c.name());
                    }
                    case "ash" -> {
                        for (Player p : plugin.getServer().getOnlinePlayers())
                            if (p.getName().toLowerCase().startsWith(args[2].toLowerCase())) out.add(p.getName());
                    }
                }
                return out;
            }
            // Later args: level, tier, player
            if (type.equals("book")) {
                if (args.length == 4) out.add("1"); // level
                else if (args.length == 5) out.add("1"); // tier
                else if (args.length == 6) {
                    for (Player p : plugin.getServer().getOnlinePlayers())
                        if (p.getName().toLowerCase().startsWith(args[5].toLowerCase())) out.add(p.getName());
                }
            } else if (args.length == 4) {
                for (Player p : plugin.getServer().getOnlinePlayers())
                    if (p.getName().toLowerCase().startsWith(args[3].toLowerCase())) out.add(p.getName());
            }
        }
        return out;
    }
}
