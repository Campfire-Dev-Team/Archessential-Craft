package io.github.SanWhite0.archessential.alchemy.machine;

import io.github.SanWhite0.archessential.alchemy.AlchemyMachineEntity;
import io.github.SanWhite0.archessential.alchemy.ElixirFormulation;
import io.github.SanWhite0.archessential.alchemy.ElixirItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class TransmutationBehavior extends RecipeMachineBehavior {
    @Override
    protected String station() {
        return "furnace";
    }

    @Override
    protected boolean adjustPlan(AlchemyMachineEntity machine, ItemStack catalyst, RecipePlan plan) {
        if (!(plan.results.get(0).getItem() instanceof ElixirItem)) return true;
        if (catalyst.is(Items.SUGAR)) {
            int bottleSlot = -1;
            for (int i : AlchemyMachineEntity.INPUTS) if (machine.inventory.getStackInSlot(i).is(Items.GLASS_BOTTLE)
                    && machine.inventory.getStackInSlot(i).getCount() > plan.use[i]) {
                bottleSlot = i;
                break;
            }
            if (bottleSlot < 0) {
                machine.status = 3;
                return false;
            }
            plan.use[bottleSlot]++;
            plan.use[AlchemyMachineEntity.CATALYST] = 1;
            plan.cost[5] += 4;
            plan.mana += 10;
            plan.results.set(0, plan.results.get(0).copyWithCount(plan.results.get(0).getCount() * 2));
        } else if (catalyst.is(Items.REDSTONE) || catalyst.is(Items.GLOWSTONE_DUST)) {
            boolean potency = catalyst.is(Items.GLOWSTONE_DUST);
            plan.use[AlchemyMachineEntity.CATALYST] = 1;
            plan.cost[6] += potency ? 8 : 4;
            plan.mana += 10;
            plan.results.set(0, ElixirFormulation.refine(plan.results.get(0), potency));
        }
        return true;
    }
}
