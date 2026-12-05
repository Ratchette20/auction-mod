package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.client.ClientShopData;
import net.ahmod.auctionhouse.shop.ShopEntry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class SyncShopPacket {
    public final List<ShopEntry> entries;
    public SyncShopPacket(List<ShopEntry> entries) { this.entries = entries; }

    public static void encode(SyncShopPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entries.size());
        for (ShopEntry e : msg.entries) e.writeToBuf(buf);
    }

    public static SyncShopPacket decode(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<ShopEntry> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) list.add(ShopEntry.readFromBuf(buf));
        return new SyncShopPacket(list);
    }

    public static void handle(SyncShopPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientShopData.setEntries(msg.entries)));
        ctx.get().setPacketHandled(true);
    }
}
