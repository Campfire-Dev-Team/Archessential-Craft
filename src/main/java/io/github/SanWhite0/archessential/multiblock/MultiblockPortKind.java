package io.github.SanWhite0.archessential.multiblock;

import io.github.SanWhite0.archessential.alchemy.ManaPort;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;

import java.util.Objects;

/** Typed capabilities that a {@link MultiblockPortBlock} may proxy. */
public final class MultiblockPortKind<T> {
    public static final MultiblockPortKind<IItemHandler> ITEM = new MultiblockPortKind<>(ForgeCapabilities.ITEM_HANDLER);
    public static final MultiblockPortKind<IFluidHandler> FLUID = new MultiblockPortKind<>(ForgeCapabilities.FLUID_HANDLER);
    public static final MultiblockPortKind<IEnergyStorage> ENERGY = new MultiblockPortKind<>(ForgeCapabilities.ENERGY);
    public static final MultiblockPortKind<ManaPort> MANA = new MultiblockPortKind<>(ManaPort.CAPABILITY);

    private final Capability<T> capability;

    private MultiblockPortKind(Capability<T> capability) {
        this.capability = Objects.requireNonNull(capability, "capability");
    }

    public Capability<T> capability() {
        return capability;
    }

    public boolean matches(Capability<?> candidate) {
        return capability == candidate;
    }
}
