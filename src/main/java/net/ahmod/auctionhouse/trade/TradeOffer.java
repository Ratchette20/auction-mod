package net.ahmod.auctionhouse.trade;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** One side of a trade. Items/money in here have ALREADY been removed from the player — they
 *  only return to them if the offer is changed, cancelled, or the trade fails; otherwise they go
 *  to the other player when the trade completes. */
public class TradeOffer {
    public static final int MAX_ITEM_TYPES = 6;
    public final List<ItemStack> items = new ArrayList<>();
    public double money = 0;
    public boolean ready = false;
}
