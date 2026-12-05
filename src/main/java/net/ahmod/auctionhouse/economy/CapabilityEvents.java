package net.ahmod.auctionhouse.economy;

import net.ahmod.auctionhouse.AuctionHouseMod;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.SyncBalancePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class CapabilityEvents {

    public static final ResourceLocation ECONOMY_ID = new ResourceLocation(AuctionHouseMod.MOD_ID, "economy");

    @SubscribeEvent
    public void onAttachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            event.addCapability(ECONOMY_ID, new EconomyProvider());
        }
    }

    /** Keeps the balance after death / dimension change. reviveCaps() is REQUIRED to read the old player's caps. */
    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        original.reviveCaps();
        try {
            original.getCapability(EconomyCapability.ECONOMY).ifPresent(oldEco ->
                    event.getEntity().getCapability(EconomyCapability.ECONOMY).ifPresent(newEco ->
                            newEco.setBalance(oldEco.getBalance())));
        } finally {
            original.invalidateCaps();
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sp.getCapability(EconomyCapability.ECONOMY).ifPresent(eco ->
                    NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), sp));
        }
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sp.getCapability(EconomyCapability.ECONOMY).ifPresent(eco ->
                    NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), sp));
        }
    }
}
