package net.ahmod.auctionhouse.client;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ClientTradeData {

    private static List<ItemStack> yourItems = new ArrayList<>();
    private static double yourMoney = 0;
    private static boolean yourReady = false;
    private static List<ItemStack> theirItems = new ArrayList<>();
    private static double theirMoney = 0;
    private static boolean theirReady = false;
    private static String otherName = "";

    public static void update(List<ItemStack> yi, double ym, boolean yr, List<ItemStack> ti, double tm, boolean tr, String name) {
        yourItems = new ArrayList<>(yi);
        yourMoney = ym;
        yourReady = yr;
        theirItems = new ArrayList<>(ti);
        theirMoney = tm;
        theirReady = tr;
        otherName = name;
    }

    public static List<ItemStack> getYourItems() { return Collections.unmodifiableList(yourItems); }
    public static double getYourMoney() { return yourMoney; }
    public static boolean isYourReady() { return yourReady; }
    public static List<ItemStack> getTheirItems() { return Collections.unmodifiableList(theirItems); }
    public static double getTheirMoney() { return theirMoney; }
    public static boolean isTheirReady() { return theirReady; }
    public static String getOtherName() { return otherName; }
}
