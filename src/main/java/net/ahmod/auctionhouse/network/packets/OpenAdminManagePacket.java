package net.ahmod.auctionhouse.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: tells an op's client to open the admin "manage all listings" screen. */
public class OpenAdminManagePacket {
    public OpenAdminManagePacket() {}
    public static void encode(OpenAdminManagePacket msg, FriendlyByteBuf buf) {}
    public static OpenAdminManagePacket decode(FriendlyByteBuf buf) { return new OpenAdminManagePacket(); }

    public static void handle(OpenAdminManagePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                net.minecraft.client.Minecraft.getInstance().setScreen(
                        new net.ahmod.auctionhouse.client.gui.AdminManageScreen())));
        ctx.get().setPacketHandled(true);
    }
}
