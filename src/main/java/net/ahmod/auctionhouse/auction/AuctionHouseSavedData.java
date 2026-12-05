package net.ahmod.auctionhouse.auction;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

public class AuctionHouseSavedData extends SavedData {

    public static final String DATA_NAME = "auctionhouse_listings";

    /** No entry in this map = unlimited (no cap on how many active listings a player can have). */
    public static final int NO_LIMIT = -1;

    private final List<AuctionListing> listings = new ArrayList<>();
    private final Map<UUID, List<String>> history = new HashMap<>();
    private final Map<UUID, Integer> sellLimits = new HashMap<>();

    public static AuctionHouseSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                AuctionHouseSavedData::load, AuctionHouseSavedData::new, DATA_NAME);
    }

    /**
     * Listing tax, paid by the SELLER up-front when they create a listing (not by the buyer,
     * and not deducted from sale proceeds anymore).
     *  - total sale value < 100 $  -> flat 50 $ fee
     *  - total sale value <= 1,000,000 $ -> 10%
     *  - total sale value > 1,000,000 $ -> 5%
     * "total sale value" = quantity x unit price for that listing.
     */
    public static double computeListingTax(double totalValue) {
        if (totalValue < 100.0) return 50.0;
        if (totalValue <= 1_000_000.0) return totalValue * 0.10;
        return totalValue * 0.05;
    }

    public List<AuctionListing> getListings() {
        return listings;
    }

    public List<String> getHistory(UUID playerId) {
        return history.getOrDefault(playerId, Collections.emptyList());
    }

    public void addHistory(UUID playerId, String entry) {
        history.computeIfAbsent(playerId, k -> new ArrayList<>()).add(0, entry);
        List<String> list = history.get(playerId);
        while (list.size() > 50) list.remove(list.size() - 1);
        setDirty();
    }

    public void addListing(AuctionListing listing) {
        listings.add(listing);
        setDirty();
    }

    public Optional<AuctionListing> findListing(UUID id) {
        return listings.stream().filter(l -> l.id.equals(id)).findFirst();
    }

    public void removeListing(UUID id) {
        listings.removeIf(l -> l.id.equals(id));
        setDirty();
    }

    public List<AuctionListing> expireListings(long now) {
        List<AuctionListing> expired = new ArrayList<>();
        Iterator<AuctionListing> it = listings.iterator();
        while (it.hasNext()) {
            AuctionListing l = it.next();
            if (l.isExpired(now)) {
                expired.add(l);
                it.remove();
            }
        }
        if (!expired.isEmpty()) setDirty();
        return expired;
    }

    public int countActiveListings(UUID sellerId) {
        int count = 0;
        for (AuctionListing l : listings) {
            if (l.sellerId.equals(sellerId)) count++;
        }
        return count;
    }

    /** @return the player's cap, or NO_LIMIT (-1) if they have none configured. */
    public int getSellLimit(UUID playerId) {
        return sellLimits.getOrDefault(playerId, NO_LIMIT);
    }

    public void setSellLimit(UUID playerId, int limit) {
        if (limit < 0) {
            sellLimits.remove(playerId);
        } else {
            sellLimits.put(playerId, limit);
        }
        setDirty();
    }

    public int adjustSellLimit(UUID playerId, int delta) {
        int current = sellLimits.getOrDefault(playerId, 0);
        int updated = Math.max(0, current + delta);
        sellLimits.put(playerId, updated);
        setDirty();
        return updated;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag listingsTag = new ListTag();
        for (AuctionListing listing : listings) {
            listingsTag.add(listing.toNbt());
        }
        tag.put("listings", listingsTag);

        CompoundTag historyTag = new CompoundTag();
        for (Map.Entry<UUID, List<String>> entry : history.entrySet()) {
            ListTag entries = new ListTag();
            for (String s : entry.getValue()) {
                entries.add(StringTag.valueOf(s));
            }
            historyTag.put(entry.getKey().toString(), entries);
        }
        tag.put("history", historyTag);

        CompoundTag limitsTag = new CompoundTag();
        for (Map.Entry<UUID, Integer> entry : sellLimits.entrySet()) {
            limitsTag.putInt(entry.getKey().toString(), entry.getValue());
        }
        tag.put("sellLimits", limitsTag);

        return tag;
    }

    public static AuctionHouseSavedData load(CompoundTag tag) {
        AuctionHouseSavedData data = new AuctionHouseSavedData();
        ListTag listingsTag = tag.getList("listings", Tag.TAG_COMPOUND);
        for (int i = 0; i < listingsTag.size(); i++) {
            data.listings.add(AuctionListing.fromNbt(listingsTag.getCompound(i)));
        }
        if (tag.contains("history")) {
            CompoundTag historyTag = tag.getCompound("history");
            for (String key : historyTag.getAllKeys()) {
                ListTag entries = historyTag.getList(key, Tag.TAG_STRING);
                List<String> list = new ArrayList<>();
                for (int i = 0; i < entries.size(); i++) list.add(entries.getString(i));
                data.history.put(UUID.fromString(key), list);
            }
        }
        if (tag.contains("sellLimits")) {
            CompoundTag limitsTag = tag.getCompound("sellLimits");
            for (String key : limitsTag.getAllKeys()) {
                data.sellLimits.put(UUID.fromString(key), limitsTag.getInt(key));
            }
        }
        return data;
    }
}
