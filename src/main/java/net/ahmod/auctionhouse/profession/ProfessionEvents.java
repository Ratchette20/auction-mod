package net.ahmod.auctionhouse.profession;

import net.ahmod.auctionhouse.AuctionHouseMod;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.SyncProfessionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class ProfessionEvents {
    public static final ResourceLocation PROFESSION_ID = new ResourceLocation(AuctionHouseMod.MOD_ID, "profession");

    @SubscribeEvent
    public void onAttachCapabilities(AttachCapabilitiesEvent<net.minecraft.world.entity.Entity> event) {
        if (event.getObject() instanceof Player) {
            event.addCapability(PROFESSION_ID, new ProfessionProvider());
        }
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        // reviveCaps() is required to read the old player's capabilities
        event.getOriginal().reviveCaps();
        try {
            event.getOriginal().getCapability(ProfessionCapability.PROFESSION).ifPresent(oldProf ->
                    event.getEntity().getCapability(ProfessionCapability.PROFESSION).ifPresent(newProf ->
                            newProf.setProfession(oldProf.getProfession())));
        } finally {
            event.getOriginal().invalidateCaps();
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            serverPlayer.getCapability(ProfessionCapability.PROFESSION).ifPresent(prof ->
                    NetworkHandler.sendToPlayer(new SyncProfessionPacket(prof.getProfession()), serverPlayer));
        }
    }
}
