package net.ahmod.auctionhouse.network.packets;

import net.ahmod.auctionhouse.auction.AuctionListing;
import net.ahmod.auctionhouse.client.ClientAuctionData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class SyncListingsPacket {

    public final List<AuctionListing> listings;

    public SyncListingsPacket(List<AuctionListing> listings) {
        this.listings = listings;
    }

    public static void encode(SyncListingsPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.listings.size());
        for (AuctionListing l : msg.listings) l.writeToBuf(buf);
    }

    public static SyncListingsPacket decode(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<AuctionListing> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) list.add(AuctionListing.readFromBuf(buf));
        return new SyncListingsPacket(list);
    }

    public static void handle(SyncListingsPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientAuctionData.setListings(msg.listings)));
        ctx.get().setPacketHandled(true);
    }
}
