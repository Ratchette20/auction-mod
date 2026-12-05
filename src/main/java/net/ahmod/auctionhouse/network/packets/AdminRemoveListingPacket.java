package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.auction.AuctionHouseSavedData;
import net.ahmod.auctionhouse.auction.AuctionListing;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Client to server: an operator force-removes any listing from the admin "manage" screen.
 *  - Admin-owned listing (from /ah admin add) -> just deleted, nothing to give back.
 *  - Infinite-quantity listing -> just deleted, nothing to give back.
 *  - Normal player listing with a finite quantity -> deleted AND the remaining quantity is
 *    returned to that seller's inventory (if online), exactly like a normal cancel.
 */
public class AdminRemoveListingPacket {

    public final UUID listingId;

    public AdminRemoveListingPacket(UUID listingId) {
        this.listingId = listingId;
    }

    public static void encode(AdminRemoveListingPacket msg, FriendlyByteBuf buf) {
        buf.writeUUID(msg.listingId);
    }

    public static AdminRemoveListingPacket decode(FriendlyByteBuf buf) {
        return new AdminRemoveListingPacket(buf.readUUID());
    }

    public static void handle(AdminRemoveListingPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer admin = ctx.get().getSender();
            if (admin == null || !admin.hasPermissions(2)) return;

            AuctionHouseSavedData data = AuctionHouseSavedData.get(admin.serverLevel());
            Optional<AuctionListing> maybe = data.findListing(msg.listingId);
            if (maybe.isEmpty()) return;
            AuctionListing listing = maybe.get();

            data.removeListing(listing.id);

            String feedback;
            if (listing.isAdmin() || listing.infinite) {
                feedback = "Enchère supprimée : " + listing.item.getHoverName().getString() + ".";
            } else {
                ServerPlayer seller = admin.getServer().getPlayerList().getPlayer(listing.sellerId);
                if (seller != null) {
                    ItemStack refund = listing.item.copy();
                    refund.setCount(listing.quantity);
                    if (!seller.getInventory().add(refund)) {
                        seller.drop(refund, false);
                    }
                    seller.sendSystemMessage(Component.literal(
                            "Un administrateur a annulé votre enchère : " + listing.quantity + "x "
                                    + listing.item.getHoverName().getString() + " vous a été rendu."));
                    data.addHistory(listing.sellerId, "Enchère supprimée par un administrateur : "
                            + listing.quantity + "x " + listing.item.getHoverName().getString());
                    feedback = "Enchère de " + listing.sellerName + " supprimée, l'item lui a été rendu.";
                } else {
                    feedback = "Enchère de " + listing.sellerName + " supprimée (joueur hors ligne, l'item est perdu).";
                }
            }

            for (ServerPlayer p : admin.getServer().getPlayerList().getPlayers()) {
                NetworkHandler.sendToPlayer(new SyncListingsPacket(data.getListings()), p);
            }
            NetworkHandler.sendToPlayer(new ResultMessagePacket(true, "auctionhouse.admin.removed", feedback), admin);
        });
        ctx.get().setPacketHandled(true);
    }
}
