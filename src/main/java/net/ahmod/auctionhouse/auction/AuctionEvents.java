package net.ahmod.auctionhouse.auction;

import net.ahmod.auctionhouse.trade.TradeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;

public class AuctionEvents {
    private int tickCounter = 0;

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tickCounter++;
        if (tickCounter < 20) return;
        tickCounter = 0;

        TradeManager.cleanupExpiredInvites(event.getServer());

        ServerLevel overworld = event.getServer().overworld();
        if (overworld == null) return;
        AuctionHouseSavedData data = AuctionHouseSavedData.get(overworld);
        long now = overworld.getGameTime();

        List<AuctionListing> expired = data.expireListings(now);
        for (AuctionListing listing : expired) {
            ServerPlayer seller = event.getServer().getPlayerList().getPlayer(listing.sellerId);
            if (seller != null) {
                ItemStack refund = listing.item.copy();
                refund.setCount(listing.quantity);
                if (!seller.getInventory().add(refund)) seller.drop(refund, false);
                data.addHistory(listing.sellerId, "Enchère expirée : " + listing.quantity + "x "
                        + listing.item.getHoverName().getString() + " rendue.");
            }
        }
    }
}
