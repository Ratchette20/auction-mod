package net.ahmod.auctionhouse.trade;

import java.util.UUID;

public class TradeSession {
    public final UUID id = UUID.randomUUID();
    public final UUID playerA;
    public final UUID playerB;
    public final TradeOffer offerA = new TradeOffer();
    public final TradeOffer offerB = new TradeOffer();

    public TradeSession(UUID playerA, UUID playerB) {
        this.playerA = playerA;
        this.playerB = playerB;
    }

    public TradeOffer offerOf(UUID player) { return player.equals(playerA) ? offerA : offerB; }
    public TradeOffer otherOfferOf(UUID player) { return player.equals(playerA) ? offerB : offerA; }
    public UUID otherPlayer(UUID player) { return player.equals(playerA) ? playerB : playerA; }
    public void unreadyBoth() { offerA.ready = false; offerB.ready = false; }
    public boolean bothReady() { return offerA.ready && offerB.ready; }
}
