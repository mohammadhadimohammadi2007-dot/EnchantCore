package ir.mohammadhadi.enchantcore.util;

import ir.mohammadhadi.enchantcore.EnchantCore;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

/** Soft Vault integration. If Vault or an economy is missing, isAvailable() returns false. */
public final class EconomyHook {
    private static Economy econ;
    private static boolean tried;

    private EconomyHook() {}

    public static boolean isAvailable() {
        if (!tried) init();
        return econ != null;
    }

    private static void init() {
        tried = true;
        try {
            if (EnchantCore.get().getServer().getPluginManager().getPlugin("Vault") == null) return;
            RegisteredServiceProvider<Economy> rsp = EnchantCore.get().getServer().getServicesManager().getRegistration(Economy.class);
            if (rsp != null) econ = rsp.getProvider();
        } catch (Throwable t) {
            EnchantCore.get().getLogger().warning("Vault present but no economy registered.");
        }
    }

    public static boolean has(OfflinePlayer p, double amount) {
        if (!isAvailable()) return false;
        return econ.has(p, amount);
    }

    public static boolean withdraw(OfflinePlayer p, double amount) {
        if (!isAvailable()) return false;
        return econ.withdrawPlayer(p, amount).transactionSuccess();
    }
}
