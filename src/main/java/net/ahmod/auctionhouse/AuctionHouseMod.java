package net.ahmod.auctionhouse;

import net.ahmod.auctionhouse.config.AuctionHouseConfig;
import net.ahmod.auctionhouse.economy.CapabilityEvents;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.profession.ProfessionEvents;
import net.ahmod.auctionhouse.trade.TradeEvents;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(AuctionHouseMod.MOD_ID)
public class AuctionHouseMod {

    public static final String MOD_ID = "auctionhouse";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public AuctionHouseMod() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::commonSetup);
        MinecraftForge.EVENT_BUS.register(new CapabilityEvents());
        MinecraftForge.EVENT_BUS.register(new net.ahmod.auctionhouse.auction.AuctionEvents());
        MinecraftForge.EVENT_BUS.register(new TradeEvents());
        MinecraftForge.EVENT_BUS.register(new ProfessionEvents());

        // Generates/loads config/auctionhouse-theme.toml — see AuctionHouseConfig and client.Theme.
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, AuctionHouseConfig.CLIENT_SPEC, "auctionhouse-theme.toml");
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(NetworkHandler::register);
    }
}
