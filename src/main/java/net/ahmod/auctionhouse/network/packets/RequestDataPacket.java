package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.auction.AuctionHouseSavedData;
import net.ahmod.auctionhouse.economy.EconomyCapability;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Sent by the client right after opening the Auction House screen. */
public class RequestDataPacket {

    public RequestDataPacket() {}

    public static void encode(RequestDataPacket msg, FriendlyByteBuf buf) {}

    public static RequestDataPacket decode(FriendlyByteBuf buf) {
        return new RequestDataPacket();
    }

    public static void handle(RequestDataPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            AuctionHouseSavedData data = AuctionHouseSavedData.get(player.serverLevel());

            player.getCapability(EconomyCapability.ECONOMY).ifPresent(eco ->
                    NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), player));

            NetworkHandler.sendToPlayer(new SyncListingsPacket(data.getListings()), player);
            NetworkHandler.sendToPlayer(new SyncHistoryPacket(data.getHistory(player.getUUID())), player);
            NetworkHandler.sendToPlayer(new SyncLimitPacket(data.getSellLimit(player.getUUID())), player);
        });
        ctx.get().setPacketHandled(true);
    }
}
