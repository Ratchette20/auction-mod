package net.ahmod.auctionhouse.client;

import net.ahmod.auctionhouse.auction.AuctionListing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Client-only cache. Mutated when sync packets arrive from the server. */
public class ClientAuctionData {

    private static double balance = 0;
    private static List<AuctionListing> listings = new ArrayList<>();
    private static List<String> history = new ArrayList<>();
    private static int sellLimit = -1; // -1 = no limit
    private static String statusMessage = null;
    private static boolean statusSuccess = true;
    private static long statusExpiresAtMillis = 0;

    public static double getBalance() { return balance; }
    public static void setBalance(double b) { balance = b; }

    public static List<AuctionListing> getListings() { return Collections.unmodifiableList(listings); }
    public static void setListings(List<AuctionListing> l) { listings = new ArrayList<>(l); }

    public static List<String> getHistory() { return Collections.unmodifiableList(history); }
    public static void setHistory(List<String> h) { history = new ArrayList<>(h); }

    public static int getSellLimit() { return sellLimit; }
    public static void setSellLimit(int limit) { sellLimit = limit; }

    public static void setStatusMessage(String message, boolean success) {
        statusMessage = message;
        statusSuccess = success;
        statusExpiresAtMillis = System.currentTimeMillis() + 4000;
    }

    public static String getActiveStatusMessage() {
        if (statusMessage != null && System.currentTimeMillis() < statusExpiresAtMillis) {
            return statusMessage;
        }
        return null;
    }

    public static boolean isStatusSuccess() { return statusSuccess; }
}
