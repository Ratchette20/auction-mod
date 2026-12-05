package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.auction.AuctionHouseSavedData;
import net.ahmod.auctionhouse.auction.AuctionListing;
import net.ahmod.auctionhouse.economy.EconomyCapability;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public class BuyListingPacket {

    public final UUID listingId;
    public final int quantity;

    public BuyListingPacket(UUID listingId, int quantity) {
        this.listingId = listingId;
        this.quantity = quantity;
    }

    public static void encode(BuyListingPacket msg, FriendlyByteBuf buf) {
        buf.writeUUID(msg.listingId);
        buf.writeVarInt(msg.quantity);
    }

    public static BuyListingPacket decode(FriendlyByteBuf buf) {
        return new BuyListingPacket(buf.readUUID(), buf.readVarInt());
    }

    public static void handle(BuyListingPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer buyer = ctx.get().getSender();
            if (buyer == null) return;

            AuctionHouseSavedData data = AuctionHouseSavedData.get(buyer.serverLevel());
            Optional<AuctionListing> maybeListing = data.findListing(msg.listingId);

            if (maybeListing.isEmpty()) {
                NetworkHandler.sendToPlayer(new ResultMessagePacket(false,
                        "commands.auctionhouse.gone", "Cette enchère n'est plus disponible."), buyer);
                NetworkHandler.sendToPlayer(new SyncListingsPacket(data.getListings()), buyer);
                return;
            }

            AuctionListing listing = maybeListing.get();
            int requested = Math.max(1, msg.quantity);
            int qty = listing.infinite ? requested : Math.max(1, Math.min(requested, listing.quantity));
            double total = Math.round(qty * listing.pricePerUnit * 100.0) / 100.0;

            // Anyone can buy, including their own listings — no restriction here.

            boolean paid = buyer.getCapability(EconomyCapability.ECONOMY)
                    .map(eco -> eco.subtract(total)).orElse(false);

            if (!paid) {
                NetworkHandler.sendToPlayer(new ResultMessagePacket(false,
                        "auctionhouse.error.funds", "Fonds insuffisants."), buyer);
                return;
            }

            ItemStack stack = listing.item.copy();
            stack.setCount(qty);
            if (!buyer.getInventory().add(stack)) {
                buyer.drop(stack, false);
            }

            // The listing tax was already paid by the seller when they created the listing, so
            // they now receive the FULL sale amount — no deduction here.
            if (!listing.isAdmin()) {
                ServerPlayer seller = buyer.getServer().getPlayerList().getPlayer(listing.sellerId);
                if (seller != null) {
                    seller.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> {
                        eco.add(total);
                        NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), seller);
                    });
                    data.addHistory(listing.sellerId, "Vendu : " + qty + "x "
                            + listing.item.getHoverName().getString() + " à " + buyer.getGameProfile().getName()
                            + " pour " + total + " $");
                }
            }

            if (!listing.infinite) {
                listing.quantity -= qty;
                if (listing.quantity <= 0) {
                    data.removeListing(listing.id);
                }
            }

            data.addHistory(buyer.getUUID(), "Acheté : " + qty + "x "
                    + listing.item.getHoverName().getString() + " pour " + total + " $");

            buyer.getCapability(EconomyCapability.ECONOMY).ifPresent(eco ->
                    NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), buyer));
            NetworkHandler.sendToPlayer(new SyncListingsPacket(data.getListings()), buyer);
            NetworkHandler.sendToPlayer(new SyncHistoryPacket(data.getHistory(buyer.getUUID())), buyer);
            NetworkHandler.sendToPlayer(new ResultMessagePacket(true, "commands.auctionhouse.bought",
                    "Achat réussi : " + qty + "x " + listing.item.getHoverName().getString()), buyer);
        });
        ctx.get().setPacketHandled(true);
    }
}
