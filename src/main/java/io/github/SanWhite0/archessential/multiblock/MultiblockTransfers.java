package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * All-or-nothing transfer helpers for machine outputs. They plan against the target's slot limits and
 * {@code isItemValid}/{@code fill} contracts, then commit only when the whole batch fits. Use the
 * {@code can...} method before starting a job and the commit method when finishing it, so a full target
 * pauses the job instead of voiding products. Target handlers must be stable on the calling thread
 * between the plan and the commit (the usual server-thread contract).
 */
public final class MultiblockTransfers {
    private MultiblockTransfers() {}

    /** True when every non-empty stack can be inserted, assuming standard Forge handler semantics. */
    public static boolean canInsertItems(IItemHandler target, List<ItemStack> stacks) {
        return planInsertion(target, stacks) != null;
    }

    /**
     * Inserts the complete batch or nothing. Returns false (without mutating the target) when it does
     * not fit. Empty stacks are ignored; input stacks are never modified.
     */
    public static boolean insertItems(IItemHandler target, List<ItemStack> stacks) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(stacks, "stacks");
        if (planInsertion(target, stacks) == null) return false;
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) continue;
            ItemStack remaining = stack.copy();
            for (int slot = 0; slot < target.getSlots() && !remaining.isEmpty(); slot++) {
                if (!target.isItemValid(slot, remaining)) continue;
                remaining = target.insertItem(slot, remaining, false);
            }
            // The plan already proved the batch fits; a non-empty remainder means the target changed
            // concurrently or violated the IItemHandler contract between planning and commit.
            if (!remaining.isEmpty()) return false;
        }
        return true;
    }

    @Nullable
    private static ItemStack[] planInsertion(IItemHandler target, List<ItemStack> stacks) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(stacks, "stacks");
        int slots = target.getSlots();
        ItemStack[] planned = new ItemStack[slots];
        for (int i = 0; i < slots; i++) planned[i] = target.getStackInSlot(i).copy();
        for (ItemStack stack : stacks) {
            Objects.requireNonNull(stack, "stack");
            if (stack.isEmpty()) continue;
            ItemStack remaining = stack.copy();
            for (int pass = 0; pass < 2 && !remaining.isEmpty(); pass++) {
                for (int slot = 0; slot < slots && !remaining.isEmpty(); slot++) {
                    ItemStack existing = planned[slot];
                    if (pass == 0 ? existing.isEmpty() || !ItemStack.isSameItemSameTags(existing, remaining)
                                  : !existing.isEmpty()) continue;
                    if (!target.isItemValid(slot, remaining)) continue;
                    int limit = Math.min(target.getSlotLimit(slot), remaining.getMaxStackSize());
                    int room = limit - existing.getCount();
                    if (room <= 0) continue;
                    int moved = Math.min(room, remaining.getCount());
                    if (existing.isEmpty()) {
                        planned[slot] = remaining.copyWithCount(moved);
                    } else {
                        existing.grow(moved);
                    }
                    remaining.shrink(moved);
                }
            }
            if (!remaining.isEmpty()) return null;
        }
        return planned;
    }

    /** True when the whole fluid amount can be accepted by the target. */
    public static boolean canFillFluid(IFluidHandler target, FluidStack stack) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) return true;
        return target.fill(stack.copy(), IFluidHandler.FluidAction.SIMULATE) == stack.getAmount();
    }

    /**
     * Fills the whole fluid stack or nothing. If the target cannot accept all of it, no fluid is
     * committed and false is returned; callers should pause the job and keep the fluid reserved.
     */
    public static boolean fillFluid(IFluidHandler target, FluidStack stack) {
        if (!canFillFluid(target, stack)) return false;
        if (stack.isEmpty()) return true;
        return target.fill(stack.copy(), IFluidHandler.FluidAction.EXECUTE) == stack.getAmount();
    }
}
