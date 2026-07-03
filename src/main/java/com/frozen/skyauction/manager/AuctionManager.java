package com.frozen.skyauction.manager;

import com.frozen.skyauction.model.AuctionListing;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Core logic: creating, storing, expiring and persisting auction listings.
 */
public class AuctionManager {

    private final JavaPlugin plugin;
    private final EconomyManager economyManager;
    private final Map<UUID, AuctionListing> listings = new ConcurrentHashMap<>();
    private final File dataFile;

    public AuctionManager(JavaPlugin plugin, EconomyManager economyManager) {
        this.plugin = plugin;
        this.economyManager = economyManager;
        this.dataFile = new File(plugin.getDataFolder(), "listings.yml");
        load();
    }

    // ---------- Limits ----------

    /**
     * Resolves a player's max listing count from permission tiers.
     * Highest matching tier wins; falls back to config default.
     */
    public int getMaxListings(Player player) {
        if (player.hasPermission("skyauction.limit.unlimited")) {
            return Integer.MAX_VALUE;
        }
        if (player.hasPermission("skyauction.limit.15")) {
            return 15;
        }
        if (player.hasPermission("skyauction.limit.10")) {
            return 10;
        }
        if (player.hasPermission("skyauction.limit.5")) {
            return 5;
        }
        return plugin.getConfig().getInt("auction.default-max-listings", 5);
    }

    public long getActiveListingCount(UUID sellerId) {
        return listings.values().stream()
                .filter(l -> l.getSellerId().equals(sellerId) && !l.isExpired())
                .count();
    }

    // ---------- Create / remove ----------

    public enum ListResult {
        SUCCESS, LIMIT_REACHED, PRICE_TOO_LOW, PRICE_TOO_HIGH
    }

    public ListResult createListing(Player seller, ItemStack item, double price) {
        double min = plugin.getConfig().getDouble("auction.min-price", 1.0);
        double max = plugin.getConfig().getDouble("auction.max-price", 1_000_000.0);

        if (price < min) return ListResult.PRICE_TOO_LOW;
        if (price > max) return ListResult.PRICE_TOO_HIGH;

        if (getActiveListingCount(seller.getUniqueId()) >= getMaxListings(seller)) {
            return ListResult.LIMIT_REACHED;
        }

        long durationHours = plugin.getConfig().getLong("auction.listing-duration-hours", 48);
        long now = System.currentTimeMillis();
        long expiresAt = now + (durationHours * 60L * 60L * 1000L);

        AuctionListing listing = new AuctionListing(
                UUID.randomUUID(), seller.getUniqueId(), seller.getName(),
                item.clone(), price, now, expiresAt
        );

        listings.put(listing.getId(), listing);
        save();
        return ListResult.SUCCESS;
    }

    public void removeListing(UUID listingId) {
        listings.remove(listingId);
        save();
    }

    public Optional<AuctionListing> getListing(UUID listingId) {
        return Optional.ofNullable(listings.get(listingId));
    }

    // ---------- Buying ----------

    public enum BuyResult {
        SUCCESS, NOT_FOUND, EXPIRED, INSUFFICIENT_FUNDS, CANNOT_BUY_OWN
    }

    /**
     * Applies tax to the seller's payout. Buyer always pays full listed price.
     */
    public BuyResult buy(Player buyer, UUID listingId) {
        AuctionListing listing = listings.get(listingId);
        if (listing == null) return BuyResult.NOT_FOUND;
        if (listing.isExpired()) return BuyResult.EXPIRED;
        if (listing.getSellerId().equals(buyer.getUniqueId())) return BuyResult.CANNOT_BUY_OWN;

        if (!economyManager.has(buyer, listing.getPrice())) {
            return BuyResult.INSUFFICIENT_FUNDS;
        }

        economyManager.withdraw(buyer, listing.getPrice());

        double taxPct = plugin.getConfig().getDouble("auction.tax-percentage", 0);
        double payout = listing.getPrice() * (1 - (taxPct / 100.0));

        OfflinePlayer seller = Bukkit.getOfflinePlayer(listing.getSellerId());
        economyManager.deposit(seller, payout);

        buyer.getInventory().addItem(listing.getItemStack().clone());

        listings.remove(listingId);
        save();
        return BuyResult.SUCCESS;
    }

    // ---------- Queries ----------

    public List<AuctionListing> getActiveListings() {
        return listings.values().stream()
                .filter(l -> !l.isExpired())
                .sorted(Comparator.comparingLong(AuctionListing::getListedAt).reversed())
                .collect(Collectors.toList());
    }

    public List<AuctionListing> getListingsBySeller(UUID sellerId) {
        return listings.values().stream()
                .filter(l -> l.getSellerId().equals(sellerId))
                .sorted(Comparator.comparingLong(AuctionListing::getListedAt).reversed())
                .collect(Collectors.toList());
    }

    // ---------- Expiry sweep (call from a repeating task) ----------

    public void sweepExpired() {
        long removalWindowMs = plugin.getConfig().getLong("auction.expired-item-removal-hours", 72) * 60L * 60L * 1000L;
        long now = System.currentTimeMillis();

        Iterator<AuctionListing> it = listings.values().iterator();
        boolean changed = false;
        while (it.hasNext()) {
            AuctionListing listing = it.next();
            if (listing.isExpired() && (now - listing.getExpiresAt()) > removalWindowMs) {
                it.remove();
                changed = true;
            }
        }
        if (changed) save();
    }

    // ---------- Persistence ----------

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (AuctionListing listing : listings.values()) {
            String path = listing.getId().toString();
            yaml.set(path + ".seller-id", listing.getSellerId().toString());
            yaml.set(path + ".seller-name", listing.getSellerName());
            yaml.set(path + ".item", listing.getItemStack());
            yaml.set(path + ".price", listing.getPrice());
            yaml.set(path + ".listed-at", listing.getListedAt());
            yaml.set(path + ".expires-at", listing.getExpiresAt());
        }
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            yaml.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save listings.yml: " + e.getMessage());
        }
    }

    public void load() {
        if (!dataFile.exists()) return;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(dataFile);
        for (String key : yaml.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                UUID sellerId = UUID.fromString(yaml.getString(key + ".seller-id"));
                String sellerName = yaml.getString(key + ".seller-name");
                ItemStack item = yaml.getItemStack(key + ".item");
                double price = yaml.getDouble(key + ".price");
                long listedAt = yaml.getLong(key + ".listed-at");
                long expiresAt = yaml.getLong(key + ".expires-at");

                if (item != null) {
                    listings.put(id, new AuctionListing(id, sellerId, sellerName, item, price, listedAt, expiresAt));
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Skipped corrupt listing entry '" + key + "': " + e.getMessage());
            }
        }
    }
}
