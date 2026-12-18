package io.github.SanWhite0.archessential.alchemy.machine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

import java.util.function.IntSupplier;

/** Shared single-fluid storage for machine block entities. Capacity and change notification are supplied by the owner. */
public final class MachineFluidStorage implements IFluidHandler {
    private final IntSupplier capacity;
    private final Runnable onChange;
    private FluidStack fluid = FluidStack.EMPTY;

    public MachineFluidStorage(IntSupplier capacity, Runnable onChange) {
        this.capacity = capacity;
        this.onChange = onChange;
    }

    @Override public int getTanks() {
        return 1;
    }

    @Override public FluidStack getFluidInTank(int tank) {
        return tank == 0 ? fluid.copy() : FluidStack.EMPTY;
    }

    @Override public int getTankCapacity(int tank) {
        return tank == 0 ? Math.max(0, capacity.getAsInt()) : 0;
    }

    @Override public boolean isFluidValid(int tank, FluidStack stack) {
        return tank == 0;
    }

    @Override public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || resource.getAmount() <= 0) return 0;
        int tankCapacity = getTankCapacity(0);
        if (tankCapacity <= 0) return 0;
        if (!fluid.isEmpty() && !fluid.isFluidEqual(resource)) return 0;
        int space = tankCapacity - fluid.getAmount();
        if (space <= 0) return 0;
        int amount = Math.min(space, resource.getAmount());
        if (action.execute() && amount > 0) {
            if (fluid.isEmpty()) fluid = new FluidStack(resource, amount);
            else fluid.grow(amount);
            onChange.run();
        }
        return amount;
    }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !resource.isFluidEqual(fluid)) return FluidStack.EMPTY;
        return drain(resource.getAmount(), action);
    }

    @Override public FluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain <= 0 || fluid.isEmpty()) return FluidStack.EMPTY;
        int drained = Math.min(maxDrain, fluid.getAmount());
        FluidStack result = new FluidStack(fluid, drained);
        if (action.execute() && drained > 0) {
            fluid.shrink(drained);
            if (fluid.isEmpty()) fluid = FluidStack.EMPTY;
            onChange.run();
        }
        return result;
    }

    public FluidStack fluid() {
        return fluid.copy();
    }

    public Fluid fluidType() {
        return fluid.getFluid();
    }

    public int amount() {
        return fluid.getAmount();
    }

    public boolean isEmpty() {
        return fluid.isEmpty();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (!fluid.isEmpty()) fluid.writeToNBT(tag);
        return tag;
    }

    public void load(CompoundTag tag) {
        FluidStack loaded = FluidStack.loadFluidStackFromNBT(tag);
        fluid = loaded.isEmpty() ? FluidStack.EMPTY : loaded;
    }

    /** Keeps the tank valid when the configured capacity is lowered. */
    public void clampToCapacity() {
        if (fluid.isEmpty()) return;
        int tankCapacity = getTankCapacity(0);
        if (fluid.getAmount() <= tankCapacity) return;
        fluid = tankCapacity <= 0 ? FluidStack.EMPTY : new FluidStack(fluid, tankCapacity);
        onChange.run();
    }
}
