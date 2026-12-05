package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.client.ClientAuctionData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class SyncHistoryPacket {

    public final List<String> entries;

    public SyncHistoryPacket(List<String> entries) {
        this.entries = entries;
    }

    public static void encode(SyncHistoryPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entries.size());
        for (String s : msg.entries) buf.writeUtf(s);
    }

    public static SyncHistoryPacket decode(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<String> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) list.add(buf.readUtf());
        return new SyncHistoryPacket(list);
    }

    public static void handle(SyncHistoryPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientAuctionData.setHistory(msg.entries)));
        ctx.get().setPacketHandled(true);
    }
}
