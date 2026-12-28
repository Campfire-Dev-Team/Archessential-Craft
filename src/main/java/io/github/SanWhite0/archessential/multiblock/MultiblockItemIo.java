package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

import java.util.List;
import java.util.Objects;
import java.util.function.IntPredicate;

/**
 * External item-handler view over an internal handler. It never stores items itself.
 * INPUT slots accept inserts but cannot be extracted; OUTPUT slots can be extracted but reject inserts;
 * BOTH slots allow both (for container exchange slots; the internal handler still decides which items
 * are valid). A reserved (locked) slot rejects both insertion and extraction while a machine job is
 * using it. The wrapper cannot be constructed with a mismatched slot count.
 */
public final class MultiblockItemIo implements IItemHandler {
    public enum SlotRole { INPUT, OUTPUT, BOTH }

    private final IItemHandler internal;
    private final SlotRole[] roles;
    private final IntPredicate locked;

    public MultiblockItemIo(IItemHandler internal, List<SlotRole> roles) {
        this(internal, roles, slot -> false);
    }

    public MultiblockItemIo(IItemHandler internal, List<SlotRole> roles, IntPredicate locked) {
        this.internal = Objects.requireNonNull(internal, "internal");
        Objects.requireNonNull(roles, "roles");
        Objects.requireNonNull(locked, "locked");
        if (roles.size() != internal.getSlots())
            throw new IllegalArgumentException("Need exactly one role per slot: got " + roles.size()
                    + " roles for " + internal.getSlots() + " slots");
        this.roles = new SlotRole[roles.size()];
        for (int i = 0; i < roles.size(); i++) {
            this.roles[i] = Objects.requireNonNull(roles.get(i), "role at " + i);
        }
        this.locked = locked;
    }

    public SlotRole role(int slot) {
        return roles[checkSlot(slot)];
    }

    private int checkSlot(int slot) {
        if (slot < 0 || slot >= roles.length)
            throw new IndexOutOfBoundsException("Slot " + slot + " out of bounds for " + roles.length + " slots");
        return slot;
    }

    @Override
    public int getSlots() {
        return roles.length;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return internal.getStackInSlot(checkSlot(slot));
    }

    @Override
    public int getSlotLimit(int slot) {
        return internal.getSlotLimit(checkSlot(slot));
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        checkSlot(slot);
        return roles[slot] != SlotRole.OUTPUT && !locked.test(slot) && internal.isItemValid(slot, stack);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        checkSlot(slot);
        if (roles[slot] == SlotRole.OUTPUT || locked.test(slot)) return stack;
        return internal.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        checkSlot(slot);
        if (roles[slot] == SlotRole.INPUT || locked.test(slot)) return ItemStack.EMPTY;
        return internal.extractItem(slot, amount, simulate);
    }
}
