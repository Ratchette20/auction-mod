package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.economy.EconomyCapability;
import net.ahmod.auctionhouse.shop.ShopEntry;
import net.ahmod.auctionhouse.shop.ShopSavedData;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ShopSellPacket {
    public final ItemStack template;
    public final int quantity;

    public ShopSellPacket(ItemStack template, int quantity) {
        this.template = template;
        this.quantity = quantity;
    }

    public static void encode(ShopSellPacket msg, FriendlyByteBuf buf) {
        buf.writeItem(msg.template);
        buf.writeVarInt(msg.quantity);
    }

    public static ShopSellPacket decode(FriendlyByteBuf buf) {
        return new ShopSellPacket(buf.readItem(), buf.readVarInt());
    }

    public static void handle(ShopSellPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || msg.template.isEmpty() || msg.quantity <= 0) return;

            ItemStack template = msg.template.copy();
            template.setCount(1);

            ShopSavedData data = ShopSavedData.get(player.serverLevel());
            ShopEntry entry = data.get(ShopSavedData.keyOf(template));
            if (entry == null || !entry.isSellable()) {
                NetworkHandler.sendToPlayer(new ResultMessagePacket(false,
                        "auctionhouse.shop.unavailable", "La boutique n'achète pas cet item."), player);
                return;
            }

            int available = 0;
            for (ItemStack stack : player.getInventory().items) {
                if (!stack.isEmpty() && ItemStack.isSameItemSameTags(stack, template)) available += stack.getCount();
            }
            int toSell = Math.min(msg.quantity, available);
            if (toSell <= 0) {
                NetworkHandler.sendToPlayer(new ResultMessagePacket(false,
                        "commands.auctionhouse.noitem", "Vous ne possédez pas cet item."), player);
                return;
            }

            int remaining = toSell;
            for (ItemStack stack : player.getInventory().items) {
                if (remaining <= 0) break;
                if (!stack.isEmpty() && ItemStack.isSameItemSameTags(stack, template)) {
                    int take = Math.min(remaining, stack.getCount());
                    stack.shrink(take);
                    remaining -= take;
                }
            }

            double total = Math.round(entry.sellPrice * toSell * 100.0) / 100.0;
            player.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> {
                eco.add(total);
                NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), player);
            });

            NetworkHandler.sendToPlayer(new ResultMessagePacket(true, "auctionhouse.shop.sold",
                    "Vendu : " + toSell + "x " + template.getHoverName().getString() + " pour " + total + " $"), player);
        });
        ctx.get().setPacketHandled(true);
    }
}
