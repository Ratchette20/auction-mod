package net.ahmod.auctionhouse.economy;

import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.SyncBalancePacket;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/** Server-side helpers to read/modify a player's balance and keep the client in sync. */
public final class EconomyHelper {

    private EconomyHelper() {}

    public static double balance(ServerPlayer p) {
        return p.getCapability(EconomyCapability.ECONOMY).map(PlayerEconomy::getBalance).orElse(0.0);
    }

    public static boolean add(ServerPlayer p, double amount) {
        return p.getCapability(EconomyCapability.ECONOMY).map(e -> {
            e.add(amount);
            NetworkHandler.sendToPlayer(new SyncBalancePacket(e.getBalance()), p);
            return true;
        }).orElse(false);
    }

    /** @return false when the player does not have enough money (nothing is taken). */
    public static boolean take(ServerPlayer p, double amount) {
        return p.getCapability(EconomyCapability.ECONOMY).map(e -> {
            if (!e.subtract(amount)) return false;
            NetworkHandler.sendToPlayer(new SyncBalancePacket(e.getBalance()), p);
            return true;
        }).orElse(false);
    }

    public static String format(double amount) {
        return String.format(Locale.US, "%,.2f $", amount);
    }
}
