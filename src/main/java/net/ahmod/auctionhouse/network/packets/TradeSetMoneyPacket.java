package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.economy.EconomyCapability;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.trade.TradeManager;
import net.ahmod.auctionhouse.trade.TradeOffer;
import net.ahmod.auctionhouse.trade.TradeSession;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client to server: set the money amount in your own trade offer. The old amount (if any) is
 * refunded first, then the new amount is taken from the balance — so the player can freely retype
 * the field. If they can't afford the new amount, it's reset to 0 and they're told why.
 */
public class TradeSetMoneyPacket {

    public final double amount;

    public TradeSetMoneyPacket(double amount) {
        this.amount = amount;
    }

    public static void encode(TradeSetMoneyPacket msg, FriendlyByteBuf buf) {
        buf.writeDouble(msg.amount);
    }

    public static TradeSetMoneyPacket decode(FriendlyByteBuf buf) {
        return new TradeSetMoneyPacket(buf.readDouble());
    }

    public static void handle(TradeSetMoneyPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            TradeSession session = TradeManager.getSession(player.getUUID());
            if (session == null) return;
            TradeOffer offer = session.offerOf(player.getUUID());

            double requested = Math.max(0, msg.amount);

            player.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> {
                if (offer.money > 0) {
                    eco.add(offer.money);
                    offer.money = 0;
                }
                if (requested > 0) {
                    if (eco.subtract(requested)) {
                        offer.money = requested;
                    } else {
                        NetworkHandler.sendToPlayer(new ResultMessagePacket(false,
                                "auctionhouse.error.funds", "Fonds insuffisants."), player);
                    }
                }
                NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), player);
            });

            session.unreadyBoth();
            TradeManager.syncBoth(player.getServer(), session);
        });
        ctx.get().setPacketHandled(true);
    }
}
