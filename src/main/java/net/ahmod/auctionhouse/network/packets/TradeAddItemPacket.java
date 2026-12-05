package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.trade.TradeManager;
import net.ahmod.auctionhouse.trade.TradeOffer;
import net.ahmod.auctionhouse.trade.TradeSession;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client to server: add ALL matching stacks of an item type from the sender's inventory into
 * their own trade offer (mirrors the "click a grid cell = whole stock" pattern from the Sell
 * tab in /ah). The items are physically removed from the inventory right away — this is what
 * makes the trade window safe: nothing can be spent, dropped, or moved elsewhere mid-trade.
 */
public class TradeAddItemPacket {

    public final ItemStack template; // count = 1

    public TradeAddItemPacket(ItemStack template) {
        this.template = template;
    }

    public static void encode(TradeAddItemPacket msg, FriendlyByteBuf buf) {
        buf.writeItem(msg.template);
    }

    public static TradeAddItemPacket decode(FriendlyByteBuf buf) {
        return new TradeAddItemPacket(buf.readItem());
    }

    public static void handle(TradeAddItemPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || msg.template.isEmpty()) return;

            TradeSession session = TradeManager.getSession(player.getUUID());
            if (session == null) return;
            TradeOffer offer = session.offerOf(player.getUUID());
            if (offer.items.size() >= TradeOffer.MAX_ITEM_TYPES) {
                NetworkHandler.sendToPlayer(new ResultMessagePacket(false,
                        "auctionhouse.trade.full", "Vous ne pouvez proposer que " + TradeOffer.MAX_ITEM_TYPES + " types d'items différents."), player);
                return;
            }

            ItemStack template = msg.template.copy();
            template.setCount(1);

            int total = 0;
            for (ItemStack stack : player.getInventory().items) {
                if (!stack.isEmpty() && ItemStack.isSameItemSameTags(stack, template)) total += stack.getCount();
            }
            if (total <= 0) return;

            int remaining = total;
            for (ItemStack stack : player.getInventory().items) {
                if (remaining <= 0) break;
                if (!stack.isEmpty() && ItemStack.isSameItemSameTags(stack, template)) {
                    int take = Math.min(remaining, stack.getCount());
                    stack.shrink(take);
                    remaining -= take;
                }
            }

            ItemStack offered = template.copy();
            offered.setCount(total);
            offer.items.add(offered);
            session.unreadyBoth();

            TradeManager.syncBoth(player.getServer(), session);
        });
        ctx.get().setPacketHandled(true);
    }
}
