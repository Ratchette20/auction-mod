package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.shop.ShopSavedData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.function.Supplier;

public class RequestShopDataPacket {
    public RequestShopDataPacket() {}
    public static void encode(RequestShopDataPacket msg, FriendlyByteBuf buf) {}
    public static RequestShopDataPacket decode(FriendlyByteBuf buf) { return new RequestShopDataPacket(); }

    public static void handle(RequestShopDataPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            ShopSavedData data = ShopSavedData.get(player.serverLevel());
            NetworkHandler.sendToPlayer(new SyncShopPacket(new ArrayList<>(data.getEntries())), player);
        });
        ctx.get().setPacketHandled(true);
    }
}
