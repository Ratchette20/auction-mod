package net.ahmod.auctionhouse.trade;

import net.ahmod.auctionhouse.economy.EconomyCapability;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.SyncBalancePacket;
import net.ahmod.auctionhouse.network.packets.TradeClosePacket;
import net.ahmod.auctionhouse.network.packets.TradeSyncPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public class TradeManager {

    public record PendingInvite(UUID inviterId, long timestampMillis) {}

    private static final Map<UUID, TradeSession> sessions = new HashMap<>();
    private static final Map<UUID, PendingInvite> invites = new HashMap<>();
    public static final long INVITE_TIMEOUT_MILLIS = 60_000; // 1 minute

    private TradeManager() {}

    public static boolean isInTrade(UUID player) { return sessions.containsKey(player); }
    public static TradeSession getSession(UUID player) { return sessions.get(player); }

    public static void sendInvite(UUID target, UUID inviter) {
        invites.put(target, new PendingInvite(inviter, System.currentTimeMillis()));
    }

    public static PendingInvite takeValidInvite(UUID target) {
        PendingInvite invite = invites.remove(target);
        if (invite == null) return null;
        if (System.currentTimeMillis() - invite.timestampMillis() > INVITE_TIMEOUT_MILLIS) return null;
        return invite;
    }

    public static void clearInvite(UUID target) { invites.remove(target); }

    /** Called every second from the server tick. Removes stale invites and tells the inviter their request timed out. */
    public static void cleanupExpiredInvites(MinecraftServer server) {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, PendingInvite>> it = invites.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, PendingInvite> entry = it.next();
            if (now - entry.getValue().timestampMillis() > INVITE_TIMEOUT_MILLIS) {
                UUID targetId = entry.getKey();
                UUID inviterId = entry.getValue().inviterId();
                it.remove();

                ServerPlayer inviter = server.getPlayerList().getPlayer(inviterId);
                if (inviter != null) {
                    ServerPlayer target = server.getPlayerList().getPlayer(targetId);
                    String targetName = target != null ? target.getGameProfile().getName() : "ce joueur";
                    inviter.sendSystemMessage(Component.literal(
                            "Votre demande d'échange à " + targetName + " a expiré (non acceptée en moins d'1 minute)."));
                }
                ServerPlayer target = server.getPlayerList().getPlayer(targetId);
                if (target != null) {
                    target.sendSystemMessage(Component.literal("La demande d'échange a expiré."));
                }
            }
        }
    }

    public static TradeSession startSession(UUID a, UUID b) {
        TradeSession session = new TradeSession(a, b);
        sessions.put(a, session);
        sessions.put(b, session);
        return session;
    }

    private static void giveItem(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    private static void refundOffer(MinecraftServer server, UUID playerId, TradeOffer offer, ServerPlayer disconnecting) {
        ServerPlayer player = (disconnecting != null && disconnecting.getUUID().equals(playerId))
                ? disconnecting : server.getPlayerList().getPlayer(playerId);
        if (player == null) return;
        for (ItemStack stack : offer.items) giveItem(player, stack);
        if (offer.money > 0) {
            double refund = offer.money;
            player.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> {
                eco.add(refund);
                NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), player);
            });
        }
    }

    public static void cancelSession(MinecraftServer server, TradeSession session, String reason) {
        cancelSession(server, session, reason, null);
    }

    public static void cancelSession(MinecraftServer server, TradeSession session, String reason, ServerPlayer disconnecting) {
        endSession(session);
        refundOffer(server, session.playerA, session.offerA, disconnecting);
        refundOffer(server, session.playerB, session.offerB, disconnecting);
        notifyClose(server, session.playerA, reason, disconnecting);
        notifyClose(server, session.playerB, reason, disconnecting);
    }

    public static void completeTrade(MinecraftServer server, TradeSession session) {
        endSession(session);

        ServerPlayer playerA = server.getPlayerList().getPlayer(session.playerA);
        ServerPlayer playerB = server.getPlayerList().getPlayer(session.playerB);

        if (playerA != null) {
            for (ItemStack stack : session.offerB.items) giveItem(playerA, stack);
            if (session.offerB.money > 0) {
                double amount = session.offerB.money;
                playerA.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> {
                    eco.add(amount);
                    NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), playerA);
                });
            }
        }
        if (playerB != null) {
            for (ItemStack stack : session.offerA.items) giveItem(playerB, stack);
            if (session.offerA.money > 0) {
                double amount = session.offerA.money;
                playerB.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> {
                    eco.add(amount);
                    NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), playerB);
                });
            }
        }

        notifyClose(server, session.playerA, "Échange terminé avec succès !", null);
        notifyClose(server, session.playerB, "Échange terminé avec succès !", null);
    }

    private static void endSession(TradeSession session) {
        sessions.remove(session.playerA);
        sessions.remove(session.playerB);
    }

    private static void notifyClose(MinecraftServer server, UUID playerId, String message, ServerPlayer disconnecting) {
        ServerPlayer player = (disconnecting != null && disconnecting.getUUID().equals(playerId))
                ? disconnecting : server.getPlayerList().getPlayer(playerId);
        if (player == null) return;
        player.sendSystemMessage(Component.literal(message));
        NetworkHandler.sendToPlayer(new TradeClosePacket(), player);
    }

    public static void syncBoth(MinecraftServer server, TradeSession session) {
        syncOne(server, session, session.playerA);
        syncOne(server, session, session.playerB);
    }

    private static void syncOne(MinecraftServer server, TradeSession session, UUID playerId) {
        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        if (player == null) return;
        UUID otherId = session.otherPlayer(playerId);
        ServerPlayer other = server.getPlayerList().getPlayer(otherId);
        String otherName = other != null ? other.getGameProfile().getName() : "???";

        TradeOffer mine = session.offerOf(playerId);
        TradeOffer theirs = session.otherOfferOf(playerId);

        NetworkHandler.sendToPlayer(new TradeSyncPacket(
                new java.util.ArrayList<>(mine.items), mine.money, mine.ready,
                new java.util.ArrayList<>(theirs.items), theirs.money, theirs.ready,
                otherName
        ), player);
    }
}
