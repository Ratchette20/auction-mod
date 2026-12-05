package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.client.ClientAuctionData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: tells the player their current max-active-listings cap (-1 = no limit). */
public class SyncLimitPacket {

    public final int limit;

    public SyncLimitPacket(int limit) {
        this.limit = limit;
    }

    public static void encode(SyncLimitPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.limit + 1); // shift so -1 (no limit) doesn't break VarInt encoding of negatives
    }

    public static SyncLimitPacket decode(FriendlyByteBuf buf) {
        return new SyncLimitPacket(buf.readVarInt() - 1);
    }

    public static void handle(SyncLimitPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientAuctionData.setSellLimit(msg.limit)));
        ctx.get().setPacketHandled(true);
    }
}
