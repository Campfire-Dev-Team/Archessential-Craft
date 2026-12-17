package io.github.SanWhite0.archessential.alchemy.machine;

import io.github.SanWhite0.archessential.alchemy.AlchemyConfig;
import io.github.SanWhite0.archessential.alchemy.AlchemyContent;
import io.github.SanWhite0.archessential.alchemy.AlchemyMachineEntity;
import io.github.SanWhite0.archessential.alchemy.AlchemyRecipe;
import io.github.SanWhite0.archessential.alchemy.BottledIngredients;
import io.github.SanWhite0.archessential.alchemy.Essences;
import io.github.SanWhite0.archessential.magic.ManaSystem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Shared recipe-job lifecycle and pre-pass for the furnace and mixer. */
abstract class RecipeMachineBehavior implements MachineBehavior {
    /** One recipe candidate after its ingredient allocation and catalyst adjustments. */
    static final class RecipePlan {
        final int[] use;
        final int[] cost;
        int mana;
        final List<ItemStack> results;

        RecipePlan(int[] use, int[] cost, int mana, List<ItemStack> results) {
            this.use = use;
            this.cost = cost;
            this.mana = mana;
            this.results = results;
        }
    }

    @Override
    public void preTick(AlchemyMachineEntity machine) {
        Level level = machine.getLevel();
        if (level.getGameTime() % 20 == 0) {
            int ambient = ManaSystem.chunkMana(level, machine.getBlockPos().getX() >> 4, machine.getBlockPos().getZ() >> 4);
            int max = Math.max(0, AlchemyConfig.MANA_CAPACITY.get() - machine.reservedMana());
            machine.mana = Math.min(max, machine.mana + Math.max(1, ambient / 100));
        }
        // Bottled essences are ingredients, never an invisible input cache.
        for (int i = 0; i < 7; i++) if (machine.aspects[i] > 0 && MachineOutput.output(machine,
                List.of(Essences.residue(i, Math.min(16, machine.aspects[i])))))
            machine.aspects[i] -= Math.min(16, machine.aspects[i]);
    }

    @Override
    public void process(AlchemyMachineEntity machine) {
        if (machine.getJob() == null) {
            if (!startRecipe(machine) && !startFallback(machine)) {
                if (machine.status == 0) machine.status = 3;
                return;
            }
        }
        MachineJob job = machine.getJob();
        if (!job.recipe.isEmpty()) {
            var current = machine.getLevel().getRecipeManager().byKey(ResourceLocation.parse(job.recipe)).orElse(null);
            if (!(current instanceof AlchemyRecipe r) || !r.raw.equals(job.fingerprint)) {
                cancel(machine);
                machine.status = 10;
                return;
            }
        }
        if (machine.mana < job.power) {
            machine.status = 6;
            return;
        }
        machine.duration = job.duration;
        if (machine.progress < machine.duration) {
            machine.mana -= job.power;
            machine.progress++;
        }
        if (machine.progress >= machine.duration) {
            if (!MachineOutput.canOutput(machine, job.results)) {
                machine.status = 4;
                return;
            }
            for (int i = 0; i < AlchemyMachineEntity.SLOTS; i++) {
                if (machine.inventory.getStackInSlot(i).getCount() < job.use[i]) {
                    cancel(machine);
                    machine.status = 10;
                    return;
                }
            }
            MachineJob completed = job;
            machine.setJob(null);
            for (int i = 0; i < AlchemyMachineEntity.SLOTS; i++)
                if (completed.use[i] > 0) machine.inventory.getStackInSlot(i).shrink(completed.use[i]);
            MachineOutput.output(machine, completed.results);
            machine.progress = 0;
            machine.duration = 0;
        }
        machine.status = 2;
    }

    protected abstract String station();

    /** Furnace/mixer-only adjustments to one candidate before mana and bottled-essence checks. */
    protected boolean adjustPlan(AlchemyMachineEntity machine, ItemStack catalyst, RecipePlan plan) {
        return true;
    }

    /** Mixer-only fallback when no data recipe matched. */
    protected boolean startFallback(AlchemyMachineEntity machine) {
        return false;
    }

    private boolean startRecipe(AlchemyMachineEntity machine) {
        for (AlchemyRecipe recipe : machine.getLevel().getRecipeManager()
                .getAllRecipesFor(AlchemyContent.RECIPE_TYPE.get()).stream()
                .sorted(Comparator.comparing(r -> r.id.toString())).toList()) {
            if (!recipe.station.equals(station())) continue;
            int[] consumed = recipe.consumption(inputs(machine));
            if (consumed == null) continue;
            if (!recipe.catalyst.isEmpty() && !recipe.catalyst.test(machine.inventory.getStackInSlot(AlchemyMachineEntity.CATALYST)))
                continue;
            int[] use = new int[AlchemyMachineEntity.SLOTS];
            for (int i = 0; i < AlchemyMachineEntity.INPUTS.length; i++) use[AlchemyMachineEntity.INPUTS[i]] = consumed[i];
            if (recipe.consumeCatalyst) use[AlchemyMachineEntity.CATALYST] = 1;
            int[] cost = recipe.aspects.clone();
            List<ItemStack> results = new ArrayList<>(recipe.outputs.stream().map(ItemStack::copy).toList());
            RecipePlan plan = new RecipePlan(use, cost, recipe.mana, results);
            ItemStack catalyst = machine.inventory.getStackInSlot(AlchemyMachineEntity.CATALYST);
            if (!adjustPlan(machine, catalyst, plan)) continue;
            if (machine.mana < plan.mana) {
                machine.status = 6;
                continue;
            }
            int[] materialUse = new int[AlchemyMachineEntity.INPUTS.length];
            for (int i = 0; i < AlchemyMachineEntity.INPUTS.length; i++)
                materialUse[i] = plan.use[AlchemyMachineEntity.INPUTS[i]];
            var payment = BottledIngredients.plan(inputs(machine), materialUse, plan.cost);
            if (payment == null) {
                machine.status = 6;
                continue;
            }
            for (int i = 0; i < AlchemyMachineEntity.INPUTS.length; i++)
                plan.use[AlchemyMachineEntity.INPUTS[i]] = payment.use()[i];
            plan.results.addAll(payment.returns());
            if (!MachineOutput.canOutput(machine, plan.results)) {
                machine.status = 4;
                continue;
            }
            machine.setJob(new MachineJob(recipe.id.toString(), recipe.raw, new int[7], plan.mana,
                    recipe.power, recipe.duration, plan.use, plan.results));
            reserve(machine);
            return true;
        }
        return false;
    }

    protected static List<ItemStack> inputs(AlchemyMachineEntity machine) {
        List<ItemStack> list = new ArrayList<>();
        for (int i : AlchemyMachineEntity.INPUTS) list.add(machine.inventory.getStackInSlot(i));
        return list;
    }

    protected static void reserve(AlchemyMachineEntity machine) {
        machine.mana -= machine.getJob().mana;
        machine.progress = 0;
    }
}
