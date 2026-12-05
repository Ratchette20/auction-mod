package net.ahmod.auctionhouse.auction;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

public class AuctionListing {

    /** Fixed seller id used for listings created via /ah admin add (not tied to a real player). */
    public static final UUID ADMIN_UUID = new UUID(0L, 0L);

    public final UUID id;
    public final UUID sellerId;
    public final String sellerName;
    public final ItemStack item; // single-unit template stack (count = 1)
    public int quantity;
    public final double pricePerUnit;
    public long expiryGameTime; // absolute world.getGameTime() tick when this listing ends
    public final boolean infinite;   // true = never runs out of stock (quantity is ignored on purchase)
    public final boolean permanent;  // true = never expires (only /ah admin add listings)

    public AuctionListing(UUID id, UUID sellerId, String sellerName, ItemStack item,
                           int quantity, double pricePerUnit, long expiryGameTime,
                           boolean infinite, boolean permanent) {
        this.id = id;
        this.sellerId = sellerId;
        this.sellerName = sellerName;
        this.item = item;
        this.quantity = quantity;
        this.pricePerUnit = pricePerUnit;
        this.expiryGameTime = expiryGameTime;
        this.infinite = infinite;
        this.permanent = permanent;
    }

    public boolean isAdmin() {
        return sellerId.equals(ADMIN_UUID);
    }

    public boolean isExpired(long now) {
        return !permanent && now >= expiryGameTime;
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", id);
        tag.putUUID("seller", sellerId);
        tag.putString("sellerName", sellerName);
        tag.put("item", item.save(new CompoundTag()));
        tag.putInt("qty", quantity);
        tag.putDouble("price", pricePerUnit);
        tag.putLong("expiry", expiryGameTime);
        tag.putBoolean("infinite", infinite);
        tag.putBoolean("permanent", permanent);
        return tag;
    }

    public static AuctionListing fromNbt(CompoundTag tag) {
        return new AuctionListing(
                tag.getUUID("id"),
                tag.getUUID("seller"),
                tag.getString("sellerName"),
                ItemStack.of(tag.getCompound("item")),
                tag.getInt("qty"),
                tag.getDouble("price"),
                tag.getLong("expiry"),
                tag.getBoolean("infinite"),
                tag.getBoolean("permanent")
        );
    }

    public void writeToBuf(FriendlyByteBuf buf) {
        buf.writeUUID(id);
        buf.writeUUID(sellerId);
        buf.writeUtf(sellerName);
        buf.writeItem(item);
        buf.writeVarInt(quantity);
        buf.writeDouble(pricePerUnit);
        buf.writeLong(expiryGameTime);
        buf.writeBoolean(infinite);
        buf.writeBoolean(permanent);
    }

    public static AuctionListing readFromBuf(FriendlyByteBuf buf) {
        return new AuctionListing(
                buf.readUUID(),
                buf.readUUID(),
                buf.readUtf(),
                buf.readItem(),
                buf.readVarInt(),
                buf.readDouble(),
                buf.readLong(),
                buf.readBoolean(),
                buf.readBoolean()
        );
    }
}
