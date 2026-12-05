package net.ahmod.auctionhouse.client;

import net.ahmod.auctionhouse.shop.ShopEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ClientShopData {
    private static List<ShopEntry> entries = new ArrayList<>();
    public static List<ShopEntry> getEntries() { return Collections.unmodifiableList(entries); }
    public static void setEntries(List<ShopEntry> e) { entries = new ArrayList<>(e); }
}
