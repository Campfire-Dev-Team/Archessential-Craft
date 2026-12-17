package io.github.SanWhite0.archessential.alchemy.machine;

import io.github.SanWhite0.archessential.alchemy.AlchemyConfig;
import io.github.SanWhite0.archessential.alchemy.AlchemyMachineEntity;
import io.github.SanWhite0.archessential.alchemy.Essences;
import io.github.SanWhite0.archessential.magic.ManaSystem;
import net.minecraft.world.level.Level;

import java.util.List;

/** Shared pre-pass for the furnace and mixer. */
abstract class RecipeMachineBehavior implements MachineBehavior {
    @Override
    public void preTick(AlchemyMachineEntity machine) {
        Level level = machine.getLevel();
        if (level.getGameTime() % 20 == 0) {
            int ambient = ManaSystem.chunkMana(level, machine.getBlockPos().getX() >> 4, machine.getBlockPos().getZ() >> 4);
            int max = Math.max(0, AlchemyConfig.MANA_CAPACITY.get() - machine.reservedMana());
            machine.mana = Math.min(max, machine.mana + Math.max(1, ambient / 100));
        }
        // Bottled essences are ingredients, never an invisible input cache.
        for (int i = 0; i < 7; i++) if (machine.aspects[i] > 0 && machine.output(
                List.of(Essences.residue(i, Math.min(16, machine.aspects[i])))))
            machine.aspects[i] -= Math.min(16, machine.aspects[i]);
    }

    @Override
    public void process(AlchemyMachineEntity machine) {
        machine.manufactureStep();
    }
}
