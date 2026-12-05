package net.ahmod.auctionhouse.network.packets;

import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: close the trade screen now (trade completed, cancelled, or the other side left). */
public class TradeClosePacket {
    public TradeClosePacket() {}
    public static void encode(TradeClosePacket msg, FriendlyByteBuf buf) {}
    public static TradeClosePacket decode(FriendlyByteBuf buf) { return new TradeClosePacket(); }

    public static void handle(TradeClosePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            if (Minecraft.getInstance().screen instanceof net.ahmod.auctionhouse.client.gui.TradeScreen) {
                Minecraft.getInstance().setScreen(null);
            }
        }));
        ctx.get().setPacketHandled(true);
    }
}
