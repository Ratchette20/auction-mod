package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.trade.TradeManager;
import net.ahmod.auctionhouse.trade.TradeOffer;
import net.ahmod.auctionhouse.trade.TradeSession;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client to server: pull one item type back out of your own trade offer into your inventory. */
public class TradeRemoveItemPacket {

    public final int index;

    public TradeRemoveItemPacket(int index) {
        this.index = index;
    }

    public static void encode(TradeRemoveItemPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.index);
    }

    public static TradeRemoveItemPacket decode(FriendlyByteBuf buf) {
        return new TradeRemoveItemPacket(buf.readVarInt());
    }

    public static void handle(TradeRemoveItemPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            TradeSession session = TradeManager.getSession(player.getUUID());
            if (session == null) return;
            TradeOffer offer = session.offerOf(player.getUUID());
            if (msg.index < 0 || msg.index >= offer.items.size()) return;

            ItemStack stack = offer.items.remove(msg.index);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            session.unreadyBoth();

            TradeManager.syncBoth(player.getServer(), session);
        });
        ctx.get().setPacketHandled(true);
    }
}
