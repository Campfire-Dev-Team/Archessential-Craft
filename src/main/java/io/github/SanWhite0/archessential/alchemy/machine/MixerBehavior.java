package io.github.SanWhite0.archessential.alchemy.machine;

import io.github.SanWhite0.archessential.alchemy.AlchemyMachineEntity;
import io.github.SanWhite0.archessential.alchemy.PotionMixing;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;

import java.util.ArrayList;
import java.util.List;

final class MixerBehavior extends RecipeMachineBehavior {
    @Override
    protected String station() {
        return "mixer";
    }

    @Override
    protected boolean startFallback(AlchemyMachineEntity machine) {
        PotionMixing.Mix mix = PotionMixing.mix(inputs(machine));
        int emptySlot = -1;
        if (mix != null) for (int i : AlchemyMachineEntity.INPUTS)
            if (machine.inventory.getStackInSlot(i).is(Items.GLASS_BOTTLE)) {
                emptySlot = i;
                break;
            }
        if (mix == null || emptySlot < 0) return false;
        List<ItemStack> results = new ArrayList<>();
        results.add(mix.output());
        int bottles = 0;
        for (int i = 0; i < AlchemyMachineEntity.INPUTS.length; i++)
            if (mix.used()[i] > 0 && machine.inventory.getStackInSlot(AlchemyMachineEntity.INPUTS[i]).getItem() instanceof PotionItem)
                bottles++;
        results.add(new ItemStack(Items.GLASS_BOTTLE, bottles));
        // The fresh output container occupies one bottle. Dragon's breath returns its own bottle.
        for (int i = 0; i < AlchemyMachineEntity.INPUTS.length; i++)
            if (mix.used()[i] > 0 && machine.inventory.getStackInSlot(AlchemyMachineEntity.INPUTS[i]).is(Items.DRAGON_BREATH))
                results.add(new ItemStack(Items.GLASS_BOTTLE));
        if (machine.mana < 10 || !MachineOutput.canOutput(machine, results)) return false;
        int[] use = new int[AlchemyMachineEntity.SLOTS];
        for (int i = 0; i < AlchemyMachineEntity.INPUTS.length; i++)
            use[AlchemyMachineEntity.INPUTS[i]] = mix.used()[i];
        use[emptySlot]++;
        machine.setJob(new MachineJob("", "", new int[7], 10, 0, 100, use, results));
        reserve(machine);
        return true;
    }
}
