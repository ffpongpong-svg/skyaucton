package com.frozen.skyauction.command;

import com.frozen.skyauction.SkyAuction;
import com.frozen.skyauction.manager.AuctionManager;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class AuctionCommand implements CommandExecutor {

    private final SkyAuction plugin;

    public AuctionCommand(SkyAuction plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }

        if (!player.hasPermission("skyauction.use")) {
            player.sendMessage(plugin.prefix() + ChatColor.RED + "You don't have permission to use the auction house.");
            return true;
        }

        if (args.length == 0) {
            plugin.openAuctionPage(player, 0);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "sell" -> handleSell(player, args);
            case "reload" -> handleReload(player);
            case "help" -> sendHelp(player);
            default -> sendHelp(player);
        }
        return true;
    }

    private void handleSell(Player player, String[] args) {
        if (!player.hasPermission("skyauction.sell")) {
            player.sendMessage(plugin.prefix() + ChatColor.RED + "You don't have permission to sell items.");
            return;
        }

        if (args.length < 2) {
            player.sendMessage(plugin.prefix() + ChatColor.RED + "Usage: /ah sell <price>");
            return;
        }

        double price;
        try {
            price = Double.parseDouble(args[1]);
        } catch (NumberFormatException e) {
            player.sendMessage(plugin.prefix() + ChatColor.RED + "That's not a valid price.");
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();
        if (item == null || item.getType().isAir()) {
            player.sendMessage(plugin.prefix() + ChatColor.RED + "Hold the item you want to sell.");
            return;
        }

        AuctionManager.ListResult result = plugin.getAuctionManager().createListing(player, item, price);

        switch (result) {
            case SUCCESS -> {
                player.getInventory().setItemInMainHand(null);
                player.sendMessage(plugin.prefix() + ChatColor.GREEN
                        + "Listed for $" + formatPrice(price) + "!");
                if (plugin.getConfig().getBoolean("sounds.enabled", true)) {
                    plugin.playSound(player, "listing-sound");
                }
            }
            case LIMIT_REACHED -> player.sendMessage(plugin.prefix() + ChatColor.RED
                    + "You've reached your max active listings (" + plugin.getAuctionManager().getMaxListings(player) + ").");
            case PRICE_TOO_LOW -> player.sendMessage(plugin.prefix() + ChatColor.RED
                    + "Price is below the minimum of $" + formatPrice(plugin.getConfig().getDouble("auction.min-price")) + ".");
            case PRICE_TOO_HIGH -> player.sendMessage(plugin.prefix() + ChatColor.RED
                    + "Price is above the maximum of $" + formatPrice(plugin.getConfig().getDouble("auction.max-price")) + ".");
        }
    }

    private void handleReload(Player player) {
        if (!player.hasPermission("skyauction.admin")) {
            player.sendMessage(plugin.prefix() + ChatColor.RED + "You don't have permission to do that.");
            return;
        }
        plugin.reloadConfig();
        player.sendMessage(plugin.prefix() + ChatColor.GREEN + "Config reloaded.");
    }

    private void sendHelp(Player player) {
        player.sendMessage(plugin.prefix() + ChatColor.YELLOW + "/ah " + ChatColor.GRAY + "- open the auction house");
        player.sendMessage(plugin.prefix() + ChatColor.YELLOW + "/ah sell <price> " + ChatColor.GRAY + "- list your held item");
        if (player.hasPermission("skyauction.admin")) {
            player.sendMessage(plugin.prefix() + ChatColor.YELLOW + "/ah reload " + ChatColor.GRAY + "- reload config");
        }
    }

    private String formatPrice(double price) {
        if (price == Math.floor(price)) {
            return String.format("%,.0f", price);
        }
        return String.format("%,.2f", price);
    }
}
