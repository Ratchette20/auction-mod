package net.ahmod.auctionhouse.profession;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

public class ProfessionCapability {
    public static final Capability<PlayerProfession> PROFESSION =
            CapabilityManager.get(new CapabilityToken<>() {});
    private ProfessionCapability() {}
}
