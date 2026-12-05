package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.auction.AuctionHouseSavedData;
import net.ahmod.auctionhouse.auction.AuctionListing;
import net.ahmod.auctionhouse.economy.EconomyCapability;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Client to server: list an item type (chosen by clicking a grid cell that represents ALL
 * matching stacks in the player's inventory). Fixed 48h duration.
 *
 * The listing tax is charged to the SELLER up front, when the listing is created (not deducted
 * from the buyer at sale time anymore). If they can't afford it, nothing is removed from their
 * inventory and no listing is created.
 *
 * SECURITY: there is intentionally NO way to create an infinite or "more than you own" listing
 * through this packet, for ANY player including operators — the server always caps the quantity
 * to what the player actually owns and physically removes it from their inventory. Infinite /
 * permanent listings can only be created through the "/ah admin add" command.
 */
public class CreateListingPacket {

    public static final int FIXED_DURATION_MINUTES = 48 * 60;

    public final ItemStack template; // count = 1
    public final int quantity;
    public final double pricePerUnit;

    public CreateListingPacket(ItemStack template, int quantity, double pricePerUnit) {
        this.template = template;
        this.quantity = quantity;
        this.pricePerUnit = pricePerUnit;
    }

    public static void encode(CreateListingPacket msg, FriendlyByteBuf buf) {
        buf.writeItem(msg.template);
        buf.writeVarInt(msg.quantity);
        buf.writeDouble(msg.pricePerUnit);
    }

    public static CreateListingPacket decode(FriendlyByteBuf buf) {
        return new CreateListingPacket(buf.readItem(), buf.readVarInt(), buf.readDouble());
    }

    public static void handle(CreateListingPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer seller = ctx.get().getSender();
            if (seller == null || msg.template.isEmpty() || msg.quantity <= 0) return;

            ItemStack template = msg.template.copy();
            template.setCount(1);
            double price = Math.max(0.01, msg.pricePerUnit);

            AuctionHouseSavedData data = AuctionHouseSavedData.get(seller.serverLevel());

            int limit = data.getSellLimit(seller.getUUID());
            if (limit != AuctionHouseSavedData.NO_LIMIT) {
                int active = data.countActiveListings(seller.getUUID());
                if (active >= limit) {
                    NetworkHandler.sendToPlayer(new ResultMessagePacket(false,
                            "auctionhouse.error.limit",
                            "Limite atteinte : vous avez déjà " + active + "/" + limit + " enchères actives."), seller);
                    return;
                }
            }

            int requested = msg.quantity;
            int available = 0;
            for (ItemStack stack : seller.getInventory().items) {
                if (!stack.isEmpty() && ItemStack.isSameItemSameTags(stack, template)) {
                    available += stack.getCount();
                }
            }

            int toSell = Math.min(requested, available);
            if (toSell <= 0) {
                NetworkHandler.sendToPlayer(new ResultMessagePacket(false,
                        "commands.auctionhouse.noitem", "Vous ne possédez pas cet item."), seller);
                return;
            }

            double totalValue = toSell * price;
            double tax = AuctionHouseSavedData.computeListingTax(totalValue);

            boolean paidTax = seller.getCapability(EconomyCapability.ECONOMY)
                    .map(eco -> eco.subtract(tax)).orElse(false);

            if (!paidTax) {
                NetworkHandler.sendToPlayer(new ResultMessagePacket(false,
                        "auctionhouse.error.tax",
                        "Fonds insuffisants pour payer la taxe de mise en vente (" + String.format("%.2f", tax) + " $)."), seller);
                return;
            }

            int remaining = toSell;
            for (ItemStack stack : seller.getInventory().items) {
                if (remaining <= 0) break;
                if (!stack.isEmpty() && ItemStack.isSameItemSameTags(stack, template)) {
                    int take = Math.min(remaining, stack.getCount());
                    stack.shrink(take);
                    remaining -= take;
                }
            }

            long expiry = seller.serverLevel().getGameTime() + (FIXED_DURATION_MINUTES * 60L * 20L);
            AuctionListing listing = new AuctionListing(UUID.randomUUID(), seller.getUUID(),
                    seller.getGameProfile().getName(), template, toSell, price, expiry, false, false);

            data.addListing(listing);
            data.addHistory(seller.getUUID(), "Mise en vente : " + toSell + "x "
                    + template.getHoverName().getString() + " à " + price + " $/unité (taxe : "
                    + String.format("%.2f", tax) + " $)");

            seller.getCapability(EconomyCapability.ECONOMY).ifPresent(eco ->
                    NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), seller));
            NetworkHandler.sendToPlayer(new SyncListingsPacket(data.getListings()), seller);
            NetworkHandler.sendToPlayer(new SyncHistoryPacket(data.getHistory(seller.getUUID())), seller);
            NetworkHandler.sendToPlayer(new ResultMessagePacket(true, "commands.auctionhouse.listed",
                    "Enchère créée avec succès (taxe payée : " + String.format("%.2f", tax) + " $)."), seller);
        });
        ctx.get().setPacketHandled(true);
    }
}
