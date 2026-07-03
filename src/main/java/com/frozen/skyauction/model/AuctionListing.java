package com.frozen.skyauction.model;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * Represents a single item listed on the auction house.
 */
public class AuctionListing {

    private final UUID id;
    private final UUID sellerId;
    private final String sellerName;
    private final ItemStack itemStack;
    private final double price;
    private final long listedAt;
    private long expiresAt;
    private boolean expired;

    public AuctionListing(UUID id, UUID sellerId, String sellerName, ItemStack itemStack,
                           double price, long listedAt, long expiresAt) {
        this.id = id;
        this.sellerId = sellerId;
        this.sellerName = sellerName;
        this.itemStack = itemStack;
        this.price = price;
        this.listedAt = listedAt;
        this.expiresAt = expiresAt;
        this.expired = false;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSellerId() {
        return sellerId;
    }

    public String getSellerName() {
        return sellerName;
    }

    public ItemStack getItemStack() {
        return itemStack;
    }

    public double getPrice() {
        return price;
    }

    public long getListedAt() {
        return listedAt;
    }

    public long getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired() {
        return expired || System.currentTimeMillis() >= expiresAt;
    }

    public void setExpired(boolean expired) {
        this.expired = expired;
    }

    public long getRemainingMillis() {
        return Math.max(0, expiresAt - System.currentTimeMillis());
    }
}
