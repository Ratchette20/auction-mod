package net.ahmod.auctionhouse.trade;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class TradeEvents {
    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        TradeSession session = TradeManager.getSession(player.getUUID());
        if (session != null) {
            TradeManager.cancelSession(player.getServer(), session,
                    "L'échange a été annulé car un des joueurs s'est déconnecté.", player);
        }
    }
}
