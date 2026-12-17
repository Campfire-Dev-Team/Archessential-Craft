package io.github.SanWhite0.archessential.alchemy.machine;

import io.github.SanWhite0.archessential.alchemy.AlchemyConfig;
import io.github.SanWhite0.archessential.alchemy.AlchemyMachineEntity;
import io.github.SanWhite0.archessential.alchemy.Essences;
import io.github.SanWhite0.archessential.magic.AspectVector;
import io.github.SanWhite0.archessential.magic.ItemAspectData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Optional;

final class DistillerBehavior implements MachineBehavior {
    @Override
    public void preTick(AlchemyMachineEntity machine) {
        for (int slot : new int[]{1, 2, 3, 4, 5, 12, 13, 14, 15, 16, 17}) {
            ItemStack legacy = machine.inventory.getStackInSlot(slot);
            if (!legacy.isEmpty() && MachineOutput.output(machine, List.of(legacy.copy())))
                machine.inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
        if (machine.drainAll) exportBottle(machine);
    }

    @Override
    public void process(AlchemyMachineEntity machine) {
        boolean heated = machine.burn > 0;
        ItemStack input = machine.inventory.getStackInSlot(0);
        Optional<AspectVector> vector = input.isEmpty() ? Optional.empty() : ItemAspectData.forItem(
                ForgeRegistries.ITEMS.getKey(input.getItem()));
        if (vector.isEmpty() || vector.get().isEmpty()) {
            machine.progress = 0;
            machine.status = 3;
            return;
        }
        int[] result = Essences.values(vector.get());
        for (int i = 0; i < 7; i++) if (machine.aspects[i] + result[i] > AlchemyConfig.CAPACITY.get()) {
            machine.status = 4;
            return;
        }
        if (!heated) {
            ItemStack fuel = machine.inventory.getStackInSlot(AlchemyMachineEntity.FUEL);
            int value = ForgeHooks.getBurnTime(fuel, RecipeType.SMELTING);
            ItemStack remainder = fuel.hasCraftingRemainingItem() ? fuel.getCraftingRemainingItem() : ItemStack.EMPTY;
            if (value > 0) {
                machine.burn = value;
                fuel.shrink(1);
                if (fuel.isEmpty() && !remainder.isEmpty())
                    machine.inventory.setStackInSlot(AlchemyMachineEntity.FUEL, remainder);
                heated = true;
            }
        }
        if (!heated) {
            machine.status = 5;
            return;
        }
        machine.duration = AlchemyConfig.DISTILLER_TIME.get();
        machine.status = 2;
        if (++machine.progress >= machine.duration) {
            input.shrink(1);
            for (int i = 0; i < 7; i++) machine.aspects[i] += result[i];
            machine.progress = 0;
        }
    }

    @Override
    public boolean exportBottle(AlchemyMachineEntity machine) {
        MachineJob job = machine.getJob();
        if (job != null && job.use[AlchemyMachineEntity.BOTTLES] > 0) return false;
        int type = machine.selected < 0 ? machine.largestAspect() : machine.selected;
        if (type < 0 || machine.aspects[type] == 0
                || !machine.inventory.getStackInSlot(AlchemyMachineEntity.BOTTLES).is(Items.GLASS_BOTTLE)) return false;
        int amount = Math.min(16, machine.aspects[type]);
        if (!MachineOutput.output(machine, List.of(Essences.bottle(type, amount)))) return false;
        machine.aspects[type] -= amount;
        machine.inventory.getStackInSlot(AlchemyMachineEntity.BOTTLES).shrink(1);
        machine.setChanged();
        return true;
    }
}
