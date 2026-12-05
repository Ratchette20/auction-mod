package net.ahmod.auctionhouse.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: opens the trade screen locally (sent to both participants once accepted). */
public class OpenTradePacket {
    public OpenTradePacket() {}
    public static void encode(OpenTradePacket msg, FriendlyByteBuf buf) {}
    public static OpenTradePacket decode(FriendlyByteBuf buf) { return new OpenTradePacket(); }

    public static void handle(OpenTradePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () ->
                () -> net.minecraft.client.Minecraft.getInstance().setScreen(
                        new net.ahmod.auctionhouse.client.gui.TradeScreen())));
        ctx.get().setPacketHandled(true);
    }
}
