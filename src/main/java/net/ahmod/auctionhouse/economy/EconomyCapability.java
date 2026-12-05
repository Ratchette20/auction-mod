package net.ahmod.auctionhouse.economy;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

public class EconomyCapability {

    public static final Capability<PlayerEconomy> ECONOMY =
            CapabilityManager.get(new CapabilityToken<>() {});

    private EconomyCapability() {}
}
