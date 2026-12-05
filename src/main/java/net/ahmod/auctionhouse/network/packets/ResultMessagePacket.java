package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.client.ClientAuctionData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ResultMessagePacket {

    public final boolean success;
    public final String translationKey;
    public final String fallbackMessage;

    public ResultMessagePacket(boolean success, String translationKey, String fallbackMessage) {
        this.success = success;
        this.translationKey = translationKey;
        this.fallbackMessage = fallbackMessage;
    }

    public static void encode(ResultMessagePacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.success);
        buf.writeUtf(msg.translationKey);
        buf.writeUtf(msg.fallbackMessage);
    }

    public static ResultMessagePacket decode(FriendlyByteBuf buf) {
        return new ResultMessagePacket(buf.readBoolean(), buf.readUtf(), buf.readUtf());
    }

    public static void handle(ResultMessagePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientAuctionData.setStatusMessage(msg.fallbackMessage, msg.success)));
        ctx.get().setPacketHandled(true);
    }
}
