package io.github.SanWhite0.archessential.alchemy.machine;

import io.github.SanWhite0.archessential.alchemy.AlchemyMachineEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Capacity-aware output planning shared by all machine behaviors. */
final class MachineOutput {
    private MachineOutput() {
    }

    static boolean canOutput(AlchemyMachineEntity machine, List<ItemStack> items) {
        return plan(machine, items) != null;
    }

    static boolean output(AlchemyMachineEntity machine, List<ItemStack> items) {
        ItemStack[] plan = plan(machine, items);
        if (plan == null) return false;
        for (int i = 0; i < plan.length; i++) machine.inventory.setStackInSlot(AlchemyMachineEntity.OUTPUTS[i], plan[i]);
        return true;
    }

    private static ItemStack[] plan(AlchemyMachineEntity machine, List<ItemStack> items) {
        ItemStack[] stacks = new ItemStack[AlchemyMachineEntity.OUTPUTS.length];
        for (int i = 0; i < stacks.length; i++)
            stacks[i] = machine.inventory.getStackInSlot(AlchemyMachineEntity.OUTPUTS[i]).copy();
        for (ItemStack item : items) {
            ItemStack rest = item.copy();
            for (int i = 0; i < stacks.length && !rest.isEmpty(); i++) {
                ItemStack existing = stacks[i];
                if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, rest)) {
                    int n = Math.min(rest.getCount(), existing.getMaxStackSize() - existing.getCount());
                    existing.grow(n);
                    rest.shrink(n);
                }
            }
            for (int i = 0; i < stacks.length && !rest.isEmpty(); i++) if (stacks[i].isEmpty()) {
                int n = Math.min(rest.getCount(), rest.getMaxStackSize());
                stacks[i] = rest.copyWithCount(n);
                rest.shrink(n);
            }
            if (!rest.isEmpty()) return null;
        }
        return stacks;
    }
}
