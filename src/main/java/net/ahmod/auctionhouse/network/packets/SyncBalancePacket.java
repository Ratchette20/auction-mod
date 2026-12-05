package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.client.ClientAuctionData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SyncBalancePacket {

    public final double balance;

    public SyncBalancePacket(double balance) {
        this.balance = balance;
    }

    public static void encode(SyncBalancePacket msg, FriendlyByteBuf buf) {
        buf.writeDouble(msg.balance);
    }

    public static SyncBalancePacket decode(FriendlyByteBuf buf) {
        return new SyncBalancePacket(buf.readDouble());
    }

    public static void handle(SyncBalancePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientAuctionData.setBalance(msg.balance)));
        ctx.get().setPacketHandled(true);
    }
}
