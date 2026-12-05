package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.trade.TradeManager;
import net.ahmod.auctionhouse.trade.TradeSession;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client to server: toggle "ready" for your side. If both sides end up ready, the trade executes. */
public class TradeReadyPacket {

    public final boolean ready;

    public TradeReadyPacket(boolean ready) {
        this.ready = ready;
    }

    public static void encode(TradeReadyPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.ready);
    }

    public static TradeReadyPacket decode(FriendlyByteBuf buf) {
        return new TradeReadyPacket(buf.readBoolean());
    }

    public static void handle(TradeReadyPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            TradeSession session = TradeManager.getSession(player.getUUID());
            if (session == null) return;

            session.offerOf(player.getUUID()).ready = msg.ready;

            if (session.bothReady()) {
                TradeManager.completeTrade(player.getServer(), session);
            } else {
                TradeManager.syncBoth(player.getServer(), session);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
