package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.client.ClientTradeData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server to client: full snapshot of a trade session, sent after every change on either side. */
public class TradeSyncPacket {

    public final List<ItemStack> yourItems;
    public final double yourMoney;
    public final boolean yourReady;
    public final List<ItemStack> theirItems;
    public final double theirMoney;
    public final boolean theirReady;
    public final String otherName;

    public TradeSyncPacket(List<ItemStack> yourItems, double yourMoney, boolean yourReady,
                            List<ItemStack> theirItems, double theirMoney, boolean theirReady, String otherName) {
        this.yourItems = yourItems;
        this.yourMoney = yourMoney;
        this.yourReady = yourReady;
        this.theirItems = theirItems;
        this.theirMoney = theirMoney;
        this.theirReady = theirReady;
        this.otherName = otherName;
    }

    public static void encode(TradeSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.yourItems.size());
        for (ItemStack s : msg.yourItems) buf.writeItem(s);
        buf.writeDouble(msg.yourMoney);
        buf.writeBoolean(msg.yourReady);
        buf.writeVarInt(msg.theirItems.size());
        for (ItemStack s : msg.theirItems) buf.writeItem(s);
        buf.writeDouble(msg.theirMoney);
        buf.writeBoolean(msg.theirReady);
        buf.writeUtf(msg.otherName);
    }

    public static TradeSyncPacket decode(FriendlyByteBuf buf) {
        int n1 = buf.readVarInt();
        List<ItemStack> yourItems = new ArrayList<>(n1);
        for (int i = 0; i < n1; i++) yourItems.add(buf.readItem());
        double yourMoney = buf.readDouble();
        boolean yourReady = buf.readBoolean();
        int n2 = buf.readVarInt();
        List<ItemStack> theirItems = new ArrayList<>(n2);
        for (int i = 0; i < n2; i++) theirItems.add(buf.readItem());
        double theirMoney = buf.readDouble();
        boolean theirReady = buf.readBoolean();
        String otherName = buf.readUtf();
        return new TradeSyncPacket(yourItems, yourMoney, yourReady, theirItems, theirMoney, theirReady, otherName);
    }

    public static void handle(TradeSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientTradeData.update(msg.yourItems, msg.yourMoney, msg.yourReady,
                        msg.theirItems, msg.theirMoney, msg.theirReady, msg.otherName)));
        ctx.get().setPacketHandled(true);
    }
}
