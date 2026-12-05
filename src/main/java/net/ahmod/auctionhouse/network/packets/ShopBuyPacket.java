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

public class ShopBuyPacket {
    public final String itemKey;
    public final int quantity;

    public ShopBuyPacket(String itemKey, int quantity) {
        this.itemKey = itemKey;
        this.quantity = quantity;
    }

    public static void encode(ShopBuyPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.itemKey);
        buf.writeVarInt(msg.quantity);
    }

    public static ShopBuyPacket decode(FriendlyByteBuf buf) {
        return new ShopBuyPacket(buf.readUtf(), buf.readVarInt());
    }

    public static void handle(ShopBuyPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || msg.quantity <= 0) return;

            ShopSavedData data = ShopSavedData.get(player.serverLevel());
            ShopEntry entry = data.get(msg.itemKey);
            if (entry == null || !entry.isBuyable()) {
                NetworkHandler.sendToPlayer(new ResultMessagePacket(false,
                        "auctionhouse.shop.unavailable", "Cet item n'est plus en vente dans la boutique."), player);
                return;
            }

            double total = Math.round(entry.buyPrice * msg.quantity * 100.0) / 100.0;
            boolean paid = player.getCapability(EconomyCapability.ECONOMY)
                    .map(eco -> eco.subtract(total)).orElse(false);
            if (!paid) {
                NetworkHandler.sendToPlayer(new ResultMessagePacket(false,
                        "auctionhouse.error.funds", "Fonds insuffisants."), player);
                return;
            }

            ItemStack stack = entry.item.copy();
            stack.setCount(msg.quantity);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }

            player.getCapability(EconomyCapability.ECONOMY).ifPresent(eco ->
                    NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), player));
            NetworkHandler.sendToPlayer(new ResultMessagePacket(true, "auctionhouse.shop.bought",
                    "Achat réussi : " + msg.quantity + "x " + entry.item.getHoverName().getString()), player);
        });
        ctx.get().setPacketHandled(true);
    }
}
