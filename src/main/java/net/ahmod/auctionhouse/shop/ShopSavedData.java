package net.ahmod.auctionhouse.shop;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

public class ShopSavedData extends SavedData {
    public static final String DATA_NAME = "auctionhouse_shop";
    private final Map<String, ShopEntry> entries = new LinkedHashMap<>();

    public static ShopSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                ShopSavedData::load, ShopSavedData::new, DATA_NAME);
    }

    public static String keyOf(ItemStack stack) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()
                + (stack.hasTag() ? "|" + stack.getTag() : "");
    }

    public Collection<ShopEntry> getEntries() { return entries.values(); }
    public ShopEntry get(String key) { return entries.get(key); }

    public void put(ShopEntry entry) { entries.put(keyOf(entry.item), entry); setDirty(); }

    public boolean remove(String key) {
        boolean removed = entries.remove(key) != null;
        if (removed) setDirty();
        return removed;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (ShopEntry entry : entries.values()) list.add(entry.toNbt());
        tag.put("entries", list);
        return tag;
    }

    public static ShopSavedData load(CompoundTag tag) {
        ShopSavedData data = new ShopSavedData();
        ListTag list = tag.getList("entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ShopEntry entry = ShopEntry.fromNbt(list.getCompound(i));
            data.entries.put(keyOf(entry.item), entry);
        }
        return data;
    }
}
