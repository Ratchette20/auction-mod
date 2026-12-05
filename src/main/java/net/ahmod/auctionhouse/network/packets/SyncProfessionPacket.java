package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.client.ClientProfessionData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SyncProfessionPacket {
    public final String profession;
    public SyncProfessionPacket(String profession) { this.profession = profession; }

    public static void encode(SyncProfessionPacket msg, FriendlyByteBuf buf) { buf.writeUtf(msg.profession); }
    public static SyncProfessionPacket decode(FriendlyByteBuf buf) { return new SyncProfessionPacket(buf.readUtf()); }

    public static void handle(SyncProfessionPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientProfessionData.setProfession(msg.profession)));
        ctx.get().setPacketHandled(true);
    }
}
