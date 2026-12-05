package net.ahmod.auctionhouse.profession;

import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public class ProfessionProvider implements ICapabilitySerializable<Tag> {
    private final PlayerProfession backend = new PlayerProfessionImpl();
    private final LazyOptional<PlayerProfession> optional = LazyOptional.of(() -> backend);

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable net.minecraft.core.Direction side) {
        return ProfessionCapability.PROFESSION.orEmpty(cap, optional);
    }

    @Override public Tag serializeNBT() { return StringTag.valueOf(backend.getProfession()); }
    @Override public void deserializeNBT(Tag nbt) {
        if (nbt instanceof StringTag stringTag) backend.setProfession(stringTag.getAsString());
    }

    public PlayerProfession get() { return backend; }
}
