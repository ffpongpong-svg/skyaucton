package com.frozen.skyauction;

import com.frozen.skyauction.command.AuctionCommand;
import com.frozen.skyauction.gui.AuctionGUI;
import com.frozen.skyauction.listener.GUIListener;
import com.frozen.skyauction.manager.AuctionManager;
import com.frozen.skyauction.manager.EconomyManager;
import com.frozen.skyauction.model.AuctionListing;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class SkyAuction extends JavaPlugin {

    private EconomyManager economyManager;
    private AuctionManager auctionManager;
    private AuctionGUI auctionGUI;
    private GUIListener guiListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        economyManager = new EconomyManager(this);
        if (!economyManager.setup()) {
            getLogger().severe("Disabling SkyAuction - no Vault-compatible economy plugin found.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        auctionManager = new AuctionManager(this, economyManager);
        auctionGUI = new AuctionGUI(this);
        guiListener = new GUIListener(this);

        getServer().getPluginManager().registerEvents(guiListener, this);
        getCommand("ah").setExecutor(new AuctionCommand(this));

        // Sweep expired listings every 30 minutes
        getServer().getScheduler().runTaskTimer(this, () -> auctionManager.sweepExpired(), 20L * 60 * 30, 20L * 60 * 30);

        getLogger().info("SkyAuction enabled - Java " + Runtime.version() + " detected.");
    }

    @Override
    public void onDisable() {
        if (auctionManager != null) {
            auctionManager.save();
        }
    }

    public void openAuctionPage(Player player, int page) {
        Inventory inv = auctionGUI.build(player, page);
        List<AuctionListing> pageListings = auctionManager.getActiveListings();
        int pageSize = 45;
        int start = Math.max(0, Math.min(page, Math.max(0, (pageListings.size() - 1) / pageSize))) * pageSize;
        int end = Math.min(start + pageSize, pageListings.size());
        guiListener.registerSlots(player, pageListings.subList(start, end));
        player.openInventory(inv);
    }

    public void playSound(Player player, String configKey) {
        try {
            Sound sound = Sound.valueOf(getConfig().getString("sounds." + configKey, "ENTITY_EXPERIENCE_ORB_PICKUP"));
            player.playSound(player.getLocation(), sound, 1f, 1f);
        } catch (IllegalArgumentException ignored) {
            // invalid sound name in config - skip silently rather than error out
        }
    }

    public String prefix() {
        return ChatColor.translateAlternateColorCodes('&', getConfig().getString("prefix", "&bAUCTION &7» "));
    }

    public AuctionManager getAuctionManager() {
        return auctionManager;
    }

    public EconomyManager getEconomyManager() {
        return economyManager;
    }

    public AuctionGUI getAuctionGUI() {
        return auctionGUI;
    }
}
