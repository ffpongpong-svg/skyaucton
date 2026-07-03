package com.frozen.skyauction.manager;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Hooks into whatever Vault-compatible economy plugin is installed
 * (EssentialsX, CMI, TNE, iConomy, etc). SkyAuction never talks to
 * a specific economy plugin directly - Vault handles that translation.
 */
public class EconomyManager {

    private final JavaPlugin plugin;
    private Economy economy;

    public EconomyManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * @return true if an economy provider was found and hooked
     */
    public boolean setup() {
        if (plugin.getServer().getPluginManager().getPlugin("Vault") == null) {
            plugin.getLogger().severe("Vault not found! Install Vault plus a compatible economy plugin.");
            return false;
        }

        RegisteredServiceProvider<Economy> rsp =
                plugin.getServer().getServicesManager().getRegistration(Economy.class);

        if (rsp == null) {
            plugin.getLogger().severe("No economy plugin found. Install an economy plugin that hooks into Vault "
                    + "(EssentialsX, CMI, etc).");
            return false;
        }

        economy = rsp.getProvider();
        plugin.getLogger().info("Hooked into economy: " + economy.getName());
        return true;
    }

    public boolean isReady() {
        return economy != null;
    }

    public double getBalance(OfflinePlayer player) {
        return economy.getBalance(player);
    }

    public boolean has(OfflinePlayer player, double amount) {
        return economy.has(player, amount);
    }

    public boolean withdraw(OfflinePlayer player, double amount) {
        return economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    public boolean deposit(OfflinePlayer player, double amount) {
        return economy.depositPlayer(player, amount).transactionSuccess();
    }

    public String format(double amount) {
        return economy.format(amount);
    }
}
