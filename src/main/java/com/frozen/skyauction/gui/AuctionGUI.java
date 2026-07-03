package com.frozen.skyauction.gui;

import com.frozen.skyauction.SkyAuction;
import com.frozen.skyauction.model.AuctionListing;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Builds the paginated auction browsing GUI. Every listing's lore
 * explicitly includes the price line - this is the one thing that
 * must never be skipped, since a missing price tag makes the GUI
 * useless for buyers.
 */
public class AuctionGUI {

    public static final String TITLE_PREFIX = "Auction House - Page ";
    private static final int PAGE_SIZE = 45; // rows 1-5, bottom row reserved for nav

    private final SkyAuction plugin;

    public AuctionGUI(SkyAuction plugin) {
        this.plugin = plugin;
    }

    public Inventory build(Player viewer, int page) {
        List<AuctionListing> active = plugin.getAuctionManager().getActiveListings();
        int totalPages = Math.max(1, (int) Math.ceil(active.size() / (double) PAGE_SIZE));
        page = Math.max(0, Math.min(page, totalPages - 1));

        Inventory inv = Bukkit.createInventory(null, 54, TITLE_PREFIX + (page + 1));

        int start = page * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, active.size());

        for (int i = start; i < end; i++) {
            AuctionListing listing = active.get(i);
            inv.setItem(i - start, buildListingIcon(listing));
        }

        if (page > 0) {
            inv.setItem(45, navItem(Material.ARROW, ChatColor.YELLOW + "Previous Page"));
        }
        if (page < totalPages - 1) {
            inv.setItem(53, navItem(Material.ARROW, ChatColor.YELLOW + "Next Page"));
        }
        inv.setItem(49, navItem(Material.BARRIER, ChatColor.RED + "Close"));

        return inv;
    }

    /**
     * Builds the clickable icon for a single listing, always including
     * a visible price line in the lore.
     */
    public ItemStack buildListingIcon(AuctionListing listing) {
        ItemStack icon = listing.getItemStack().clone();
        ItemMeta meta = icon.getItemMeta();
        if (meta == null) return icon;

        List<String> lore = new ArrayList<>();
        List<String> existingLore = meta.hasLore() ? meta.getLore() : null;
        if (existingLore != null) {
            lore.addAll(existingLore);
            lore.add("");
        }

        lore.add(ChatColor.GRAY + "Seller: " + ChatColor.WHITE + listing.getSellerName());
        lore.add(ChatColor.GRAY + "Price: " + ChatColor.GREEN + "$" + formatPrice(listing.getPrice()));
        lore.add(ChatColor.GRAY + "Time left: " + ChatColor.WHITE + formatDuration(listing.getRemainingMillis()));
        lore.add("");
        lore.add(ChatColor.YELLOW + "Click to purchase");

        meta.setLore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private String formatPrice(double price) {
        if (price == Math.floor(price)) {
            return String.format("%,.0f", price);
        }
        return String.format("%,.2f", price);
    }

    private String formatDuration(long millis) {
        long hours = millis / (1000 * 60 * 60);
        long minutes = (millis / (1000 * 60)) % 60;
        if (hours > 0) return hours + "h " + minutes + "m";
        return minutes + "m";
    }

    private ItemStack navItem(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            item.setItemMeta(meta);
        }
        return item;
    }

    public int extractPageFromTitle(String title) {
        try {
            return Integer.parseInt(title.replace(TITLE_PREFIX, "").trim()) - 1;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
