package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.auction.AuctionHouseSavedData;
import net.ahmod.auctionhouse.auction.AuctionListing;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public class CancelListingPacket {

    public final UUID listingId;

    public CancelListingPacket(UUID listingId) {
        this.listingId = listingId;
    }

    public static void encode(CancelListingPacket msg, FriendlyByteBuf buf) {
        buf.writeUUID(msg.listingId);
    }

    public static CancelListingPacket decode(FriendlyByteBuf buf) {
        return new CancelListingPacket(buf.readUUID());
    }

    public static void handle(CancelListingPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            AuctionHouseSavedData data = AuctionHouseSavedData.get(player.serverLevel());
            Optional<AuctionListing> maybe = data.findListing(msg.listingId);
            if (maybe.isEmpty()) return;

            AuctionListing listing = maybe.get();
            if (!listing.sellerId.equals(player.getUUID())) return;

            ItemStack refund = listing.item.copy();
            refund.setCount(listing.quantity);
            if (!player.getInventory().add(refund)) {
                player.drop(refund, false);
            }

            data.removeListing(listing.id);
            data.addHistory(player.getUUID(), "Enchère annulée : " + listing.quantity + "x "
                    + listing.item.getHoverName().getString());

            NetworkHandler.sendToPlayer(new SyncListingsPacket(data.getListings()), player);
            NetworkHandler.sendToPlayer(new SyncHistoryPacket(data.getHistory(player.getUUID())), player);
            NetworkHandler.sendToPlayer(new ResultMessagePacket(true, "commands.auctionhouse.cancelled",
                    "Enchère annulée."), player);
        });
        ctx.get().setPacketHandled(true);
    }
}
