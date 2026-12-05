package net.ahmod.auctionhouse.network;

import net.ahmod.auctionhouse.AuctionHouseMod;
import net.ahmod.auctionhouse.network.packets.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class NetworkHandler {

    private static final String PROTOCOL_VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(AuctionHouseMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int id = 0;
    private static int nextId() { return id++; }

    public static void register() {
        // ---- Auction house ----
        CHANNEL.registerMessage(nextId(), RequestDataPacket.class,
                RequestDataPacket::encode, RequestDataPacket::decode, RequestDataPacket::handle);
        CHANNEL.registerMessage(nextId(), SyncBalancePacket.class,
                SyncBalancePacket::encode, SyncBalancePacket::decode, SyncBalancePacket::handle);
        CHANNEL.registerMessage(nextId(), SyncListingsPacket.class,
                SyncListingsPacket::encode, SyncListingsPacket::decode, SyncListingsPacket::handle);
        CHANNEL.registerMessage(nextId(), SyncHistoryPacket.class,
                SyncHistoryPacket::encode, SyncHistoryPacket::decode, SyncHistoryPacket::handle);
        CHANNEL.registerMessage(nextId(), SyncLimitPacket.class,
                SyncLimitPacket::encode, SyncLimitPacket::decode, SyncLimitPacket::handle);
        CHANNEL.registerMessage(nextId(), BuyListingPacket.class,
                BuyListingPacket::encode, BuyListingPacket::decode, BuyListingPacket::handle);
        CHANNEL.registerMessage(nextId(), CreateListingPacket.class,
                CreateListingPacket::encode, CreateListingPacket::decode, CreateListingPacket::handle);
        CHANNEL.registerMessage(nextId(), CancelListingPacket.class,
                CancelListingPacket::encode, CancelListingPacket::decode, CancelListingPacket::handle);
        CHANNEL.registerMessage(nextId(), ResultMessagePacket.class,
                ResultMessagePacket::encode, ResultMessagePacket::decode, ResultMessagePacket::handle);

        // ---- Admin: manage all listings ----
        CHANNEL.registerMessage(nextId(), OpenAdminManagePacket.class,
                OpenAdminManagePacket::encode, OpenAdminManagePacket::decode, OpenAdminManagePacket::handle);
        CHANNEL.registerMessage(nextId(), AdminRemoveListingPacket.class,
                AdminRemoveListingPacket::encode, AdminRemoveListingPacket::decode, AdminRemoveListingPacket::handle);

        // ---- Shop ----
        CHANNEL.registerMessage(nextId(), RequestShopDataPacket.class,
                RequestShopDataPacket::encode, RequestShopDataPacket::decode, RequestShopDataPacket::handle);
        CHANNEL.registerMessage(nextId(), SyncShopPacket.class,
                SyncShopPacket::encode, SyncShopPacket::decode, SyncShopPacket::handle);
        CHANNEL.registerMessage(nextId(), ShopBuyPacket.class,
                ShopBuyPacket::encode, ShopBuyPacket::decode, ShopBuyPacket::handle);
        CHANNEL.registerMessage(nextId(), ShopSellPacket.class,
                ShopSellPacket::encode, ShopSellPacket::decode, ShopSellPacket::handle);

        // ---- Trade ----
        CHANNEL.registerMessage(nextId(), OpenTradePacket.class,
                OpenTradePacket::encode, OpenTradePacket::decode, OpenTradePacket::handle);
        CHANNEL.registerMessage(nextId(), TradeSyncPacket.class,
                TradeSyncPacket::encode, TradeSyncPacket::decode, TradeSyncPacket::handle);
        CHANNEL.registerMessage(nextId(), TradeAddItemPacket.class,
                TradeAddItemPacket::encode, TradeAddItemPacket::decode, TradeAddItemPacket::handle);
        CHANNEL.registerMessage(nextId(), TradeRemoveItemPacket.class,
                TradeRemoveItemPacket::encode, TradeRemoveItemPacket::decode, TradeRemoveItemPacket::handle);
        CHANNEL.registerMessage(nextId(), TradeSetMoneyPacket.class,
                TradeSetMoneyPacket::encode, TradeSetMoneyPacket::decode, TradeSetMoneyPacket::handle);
        CHANNEL.registerMessage(nextId(), TradeReadyPacket.class,
                TradeReadyPacket::encode, TradeReadyPacket::decode, TradeReadyPacket::handle);
        CHANNEL.registerMessage(nextId(), TradeClosePacket.class,
                TradeClosePacket::encode, TradeClosePacket::decode, TradeClosePacket::handle);

        // ---- Profession (foundation) ----
        CHANNEL.registerMessage(nextId(), SyncProfessionPacket.class,
                SyncProfessionPacket::encode, SyncProfessionPacket::decode, SyncProfessionPacket::handle);
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToPlayer(Object packet, ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
