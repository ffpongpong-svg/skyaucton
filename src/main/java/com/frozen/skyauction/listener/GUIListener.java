package com.frozen.skyauction.listener;

import com.frozen.skyauction.SkyAuction;
import com.frozen.skyauction.gui.AuctionGUI;
import com.frozen.skyauction.manager.AuctionManager;
import com.frozen.skyauction.model.AuctionListing;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class GUIListener implements Listener {

    private final SkyAuction plugin;
    // player -> (slot -> listingId) for whatever page they currently have open
    private final Map<UUID, Map<Integer, UUID>> openSlots = new ConcurrentHashMap<>();

    public GUIListener(SkyAuction plugin) {
        this.plugin = plugin;
    }

    /**
     * Called by the command/GUI opener right after inv.setContents(), so clicks
     * can be mapped back to the correct listing regardless of page.
     */
    public void registerSlots(Player player, List<AuctionListing> pageListings) {
        Map<Integer, UUID> map = new ConcurrentHashMap<>();
        for (int i = 0; i < pageListings.size(); i++) {
            map.put(i, pageListings.get(i).getId());
        }
        openSlots.put(player.getUniqueId(), map);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        String title = event.getView().getTitle();
        if (!title.startsWith(AuctionGUI.TITLE_PREFIX)) return;

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;
        int slot = event.getRawSlot();

        if (slot == 49) { // close
            player.closeInventory();
            return;
        }

        if (slot == 45 || slot == 53) { // page nav, handled by command layer
            AuctionGUI gui = plugin.getAuctionGUI();
            int currentPage = gui.extractPageFromTitle(title);
            int newPage = slot == 45 ? currentPage - 1 : currentPage + 1;
            plugin.openAuctionPage(player, newPage);
            return;
        }

        Map<Integer, UUID> slots = openSlots.get(player.getUniqueId());
        if (slots == null) return;

        UUID listingId = slots.get(slot);
        if (listingId == null) return;

        AuctionManager manager = plugin.getAuctionManager();
        AuctionManager.BuyResult result = manager.buy(player, listingId);

        switch (result) {
            case SUCCESS -> {
                player.sendMessage(plugin.prefix() + ChatColor.GREEN + "Purchase successful!");
                if (plugin.getConfig().getBoolean("sounds.enabled", true)) {
                    plugin.playSound(player, "purchase-sound");
                }
                plugin.openAuctionPage(player, plugin.getAuctionGUI().extractPageFromTitle(title));
            }
            case INSUFFICIENT_FUNDS ->
                    player.sendMessage(plugin.prefix() + ChatColor.RED + "You can't afford that item.");
            case EXPIRED, NOT_FOUND -> {
                player.sendMessage(plugin.prefix() + ChatColor.RED + "That listing is no longer available.");
                plugin.openAuctionPage(player, plugin.getAuctionGUI().extractPageFromTitle(title));
            }
            case CANNOT_BUY_OWN ->
                    player.sendMessage(plugin.prefix() + ChatColor.RED + "You can't buy your own listing.");
        }
    }
}
