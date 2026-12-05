package net.ahmod.auctionhouse.shop;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

public class ShopEntry {
    public final ItemStack item;
    public final double buyPrice;
    public final double sellPrice;

    public ShopEntry(ItemStack item, double buyPrice, double sellPrice) {
        this.item = item; this.buyPrice = buyPrice; this.sellPrice = sellPrice;
    }

    public boolean isBuyable() { return buyPrice >= 0; }
    public boolean isSellable() { return sellPrice >= 0; }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.put("item", item.save(new CompoundTag()));
        tag.putDouble("buy", buyPrice);
        tag.putDouble("sell", sellPrice);
        return tag;
    }

    public static ShopEntry fromNbt(CompoundTag tag) {
        return new ShopEntry(ItemStack.of(tag.getCompound("item")), tag.getDouble("buy"), tag.getDouble("sell"));
    }

    public void writeToBuf(FriendlyByteBuf buf) {
        buf.writeItem(item); buf.writeDouble(buyPrice); buf.writeDouble(sellPrice);
    }

    public static ShopEntry readFromBuf(FriendlyByteBuf buf) {
        return new ShopEntry(buf.readItem(), buf.readDouble(), buf.readDouble());
    }
}
