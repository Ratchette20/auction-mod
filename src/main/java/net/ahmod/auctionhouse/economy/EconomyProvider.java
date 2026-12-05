package net.ahmod.auctionhouse.economy;

import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.Tag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public class EconomyProvider implements ICapabilitySerializable<Tag> {

    private final PlayerEconomy backend = new PlayerEconomyImpl();
    private final LazyOptional<PlayerEconomy> optional = LazyOptional.of(() -> backend);

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable net.minecraft.core.Direction side) {
        return EconomyCapability.ECONOMY.orEmpty(cap, optional);
    }

    @Override
    public Tag serializeNBT() {
        return DoubleTag.valueOf(backend.getBalance());
    }

    @Override
    public void deserializeNBT(Tag nbt) {
        if (nbt instanceof DoubleTag doubleTag) {
            backend.setBalance(doubleTag.getAsDouble());
        }
    }

    public PlayerEconomy get() {
        return backend;
    }
}
