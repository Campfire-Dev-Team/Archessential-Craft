package io.github.SanWhite0.archessential.alchemy.machine;

import io.github.SanWhite0.archessential.alchemy.AlchemyConfig;
import io.github.SanWhite0.archessential.alchemy.AlchemyMachineEntity;
import io.github.SanWhite0.archessential.alchemy.Essences;
import io.github.SanWhite0.archessential.magic.AspectVector;
import io.github.SanWhite0.archessential.magic.FluidAspectData;
import io.github.SanWhite0.archessential.magic.ItemAspectData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Optional;

final class CrucibleBehavior implements MachineBehavior {
    private static final int FLUID_BATCH = 1000;

    @Override
    public void preTick(AlchemyMachineEntity machine) {
    }

    @Override
    public boolean pausable() {
        return false;
    }

    @Override
    public InteractionResult use(AlchemyMachineEntity machine, ServerPlayer player, InteractionHand hand) {
        if (FluidUtil.interactWithFluidHandler(player, hand, machine.fluidStorage())) {
            if (isContaminated(machine)) warnContaminated(player);
            machine.syncActiveState();
            machine.setChanged();
            return InteractionResult.CONSUME;
        }
        if (!isHeatSource(machine.getLevel().getBlockState(machine.getBlockPos().below()))) {
            warnNoHeat(player);
            return InteractionResult.CONSUME;
        }
        boolean contaminated = isContaminated(machine);
        if (contaminated) warnContaminated(player);
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.GLASS_BOTTLE)) {
            if (contaminated) return InteractionResult.CONSUME;
            int type = machine.largestAspect();
            if (type < 0) {
                player.displayClientMessage(Component.translatable("message.archessential.crucible_empty"), true);
                return InteractionResult.CONSUME;
            }
            int amount = Math.min(16, machine.aspects[type]);
            ItemStack bottle = Essences.bottle(type, amount);
            if (!player.getAbilities().instabuild) held.shrink(1);
            if (held.isEmpty()) player.setItemInHand(hand, bottle);
            else if (!player.getInventory().add(bottle)) player.drop(bottle, false);
            machine.aspects[type] -= amount;
            player.displayClientMessage(Component.translatable("message.archessential.crucible_bottled", Essences.name(type), amount), true);
        } else if (held.isEmpty() && player.isShiftKeyDown()) {
            int slot = 0;
            // Old saves may contain bottles or materials in slots the crucible no longer exposes.
            while (slot < AlchemyMachineEntity.SLOTS && machine.inventory.getStackInSlot(slot).isEmpty()) slot++;
            ItemStack returned = slot < AlchemyMachineEntity.SLOTS ? machine.inventory.extractItem(slot, 64, false) : ItemStack.EMPTY;
            if (!returned.isEmpty() && !player.getInventory().add(returned)) player.drop(returned, false);
        } else if (!held.isEmpty() && ItemAspectData.forItem(ForgeRegistries.ITEMS.getKey(held.getItem())).isPresent()) {
            if (!machine.inventory.getStackInSlot(0).isEmpty()) {
                if (!contaminated) player.displayClientMessage(Component.translatable("message.archessential.crucible_busy"), true);
                return InteractionResult.CONSUME;
            }
            machine.inventory.setStackInSlot(0, held.copyWithCount(1));
            if (!player.getAbilities().instabuild) held.shrink(1);
            if (!contaminated) player.displayClientMessage(Component.translatable("message.archessential.crucible_added"), true);
        } else if (!contaminated) {
            Component report = Component.translatable("message.archessential.crucible_hint");
            for (int i = 0; i < 7; i++) if (machine.aspects[i] > 0)
                report = report.copy().append(" · ").append(Essences.name(i)).append(" " + machine.aspects[i]);
            player.displayClientMessage(report, true);
        }
        machine.syncActiveState();
        machine.setChanged();
        return InteractionResult.CONSUME;
    }

    @Override
    public void process(AlchemyMachineEntity machine) {
        Level level = machine.getLevel();
        BlockState source = level.getBlockState(machine.getBlockPos().below());
        boolean heated = isHeatSource(source);

        Optional<AspectVector> fluidVector = fluidVector(machine);
        if (!machine.fluidStorage().isEmpty() && fluidVector.isEmpty()) {
            machine.turbulence = Math.max(0, machine.turbulence - 2);
            machine.status = 11;
            return;
        }

        boolean strong = heated && AlchemyConfig.HOT_SOURCES.get().contains(
                ForgeRegistries.BLOCKS.getKey(source.getBlock()).toString());
        ItemStack input = machine.inventory.getStackInSlot(0);
        boolean fluidBatch = input.isEmpty() && fluidVector.isPresent()
                && machine.fluidStorage().amount() >= FLUID_BATCH
                && machine.fluidStorage().getTankCapacity(0) >= FLUID_BATCH;
        boolean activeMaterial = !input.isEmpty() || fluidBatch;
        machine.turbulence = Math.max(0, machine.turbulence + (strong && activeMaterial ? 1 : -2));
        if (machine.turbulence >= AlchemyConfig.TURBULENCE.get()) {
            accident(machine);
            return;
        }

        if (!input.isEmpty()) {
            processItem(machine, input, heated);
            return;
        }
        if (!fluidBatch) {
            clearSource(machine);
            machine.status = 3;
            return;
        }
        ResourceLocation fluidId = ForgeRegistries.FLUIDS.getKey(machine.fluidStorage().fluidType());
        if (fluidId == null) {
            clearSource(machine);
            machine.status = 3;
            return;
        }
        processFluid(machine, fluidId, fluidVector.get(), heated);
    }

    private static void processItem(AlchemyMachineEntity machine, ItemStack input, boolean heated) {
        ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(input.getItem());
        Optional<AspectVector> vector = ItemAspectData.forItem(itemId);
        if (itemId == null || vector.isEmpty() || vector.get().isEmpty()) {
            clearSource(machine);
            machine.status = 3;
            return;
        }
        selectSource(machine, "item:" + itemId);
        int[] result = Essences.values(vector.get());
        if (!hasRoom(machine, result)) {
            machine.status = 4;
            return;
        }
        if (!heated) {
            machine.status = 5;
            return;
        }
        machine.duration = AlchemyConfig.CRUCIBLE_TIME.get();
        machine.status = 2;
        if (++machine.progress >= machine.duration) {
            input.shrink(1);
            addAspects(machine, result);
            machine.progress = 0;
        }
    }

    private static void processFluid(AlchemyMachineEntity machine, ResourceLocation fluidId, AspectVector vector, boolean heated) {
        selectSource(machine, "fluid:" + fluidId);
        int[] result = Essences.values(vector);
        if (!hasRoom(machine, result)) {
            machine.status = 4;
            return;
        }
        if (!heated) {
            machine.status = 5;
            return;
        }
        machine.duration = AlchemyConfig.CRUCIBLE_TIME.get();
        machine.status = 2;
        if (++machine.progress >= machine.duration) {
            FluidStack drained = machine.fluidStorage().drain(FLUID_BATCH, IFluidHandler.FluidAction.EXECUTE);
            if (drained.getAmount() == FLUID_BATCH) addAspects(machine, result);
            machine.progress = 0;
        }
    }

    private static boolean hasRoom(AlchemyMachineEntity machine, int[] result) {
        for (int i = 0; i < 7; i++) if (machine.aspects[i] + result[i] > AlchemyConfig.CAPACITY.get()) return false;
        return true;
    }

    private static void addAspects(AlchemyMachineEntity machine, int[] result) {
        for (int i = 0; i < 7; i++) machine.aspects[i] += result[i];
    }

    private static Optional<AspectVector> fluidVector(AlchemyMachineEntity machine) {
        if (machine.fluidStorage().isEmpty()) return Optional.empty();
        return FluidAspectData.forFluid(machine.fluidStorage().fluidType()).filter(vector -> !vector.isEmpty());
    }

    private static boolean isContaminated(AlchemyMachineEntity machine) {
        return !machine.fluidStorage().isEmpty() && fluidVector(machine).isEmpty();
    }

    /** A non-null key adopts the current progress (including old saves); a real source switch resets it. */
    private static void selectSource(AlchemyMachineEntity machine, String key) {
        String previous = machine.crucibleSourceKey;
        if (key.equals(previous)) return;
        if (previous != null) machine.progress = 0;
        machine.crucibleSourceKey = key;
    }

    private static void clearSource(AlchemyMachineEntity machine) {
        machine.crucibleSourceKey = null;
        machine.progress = 0;
    }

    private static boolean isHeatSource(BlockState source) {
        return source.is(AlchemyMachineEntity.HEAT)
                && (!source.hasProperty(BlockStateProperties.LIT) || source.getValue(BlockStateProperties.LIT));
    }

    private static void warnNoHeat(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.archessential.crucible_no_heat")
                .withStyle(ChatFormatting.RED), true);
    }

    private static void warnContaminated(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.archessential.crucible_contaminated")
                .withStyle(ChatFormatting.RED), true);
    }

    private void accident(AlchemyMachineEntity machine) {
        machine.turbulence = 0;
        machine.progress = 0;
        machine.status = 9;
        int i = machine.largestAspect();
        if (i >= 0) machine.aspects[i] = Math.max(0, machine.aspects[i] - Math.min(4, machine.aspects[i]));
        if (machine.getLevel() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION, machine.getBlockPos().getX() + .5,
                    machine.getBlockPos().getY() + 1, machine.getBlockPos().getZ() + .5, 1, 0, 0, 0, 0);
            server.playSound(null, machine.getBlockPos(), SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, .35F, 1.5F);
            MobEffect[] effects = {MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS, MobEffects.CONFUSION};
            // Exactly a 3 x 3 x 3 box centered on the crucible, with no block explosion.
            for (ServerPlayer player : server.getEntitiesOfClass(ServerPlayer.class, new AABB(machine.getBlockPos()).inflate(1)))
                player.addEffect(new MobEffectInstance(effects[server.random.nextInt(effects.length)], 100));
        }
    }
}
