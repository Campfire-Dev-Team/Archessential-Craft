package io.github.SanWhite0.archessential.alchemy.machine;

import io.github.SanWhite0.archessential.alchemy.AlchemyConfig;
import io.github.SanWhite0.archessential.alchemy.AlchemyMachineEntity;
import io.github.SanWhite0.archessential.alchemy.Essences;
import io.github.SanWhite0.archessential.magic.AspectVector;
import io.github.SanWhite0.archessential.magic.ItemAspectData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Optional;

final class CrucibleBehavior implements MachineBehavior {
    @Override
    public void preTick(AlchemyMachineEntity machine) {
    }

    @Override
    public boolean pausable() {
        return false;
    }

    @Override
    public InteractionResult use(AlchemyMachineEntity machine, ServerPlayer player, InteractionHand hand) {
        if (!isHeatSource(machine.getLevel().getBlockState(machine.getBlockPos().below()))) {
            player.displayClientMessage(Component.translatable("message.archessential.crucible_no_heat")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.GLASS_BOTTLE)) {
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
                player.displayClientMessage(Component.translatable("message.archessential.crucible_busy"), true);
                return InteractionResult.CONSUME;
            }
            machine.inventory.setStackInSlot(0, held.copyWithCount(1));
            if (!player.getAbilities().instabuild) held.shrink(1);
            player.displayClientMessage(Component.translatable("message.archessential.crucible_added"), true);
        } else {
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
        boolean strong = heated && AlchemyConfig.HOT_SOURCES.get().contains(
                ForgeRegistries.BLOCKS.getKey(source.getBlock()).toString());
        machine.turbulence = Math.max(0, machine.turbulence
                + (strong && !machine.inventory.getStackInSlot(0).isEmpty() ? 1 : -2));
        if (machine.turbulence >= AlchemyConfig.TURBULENCE.get()) {
            accident(machine);
            return;
        }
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
            machine.status = 5;
            return;
        }
        machine.duration = AlchemyConfig.CRUCIBLE_TIME.get();
        machine.status = 2;
        if (++machine.progress >= machine.duration) {
            input.shrink(1);
            for (int i = 0; i < 7; i++) machine.aspects[i] += result[i];
            machine.progress = 0;
        }
    }

    private static boolean isHeatSource(BlockState source) {
        return source.is(AlchemyMachineEntity.HEAT)
                && (!source.hasProperty(BlockStateProperties.LIT) || source.getValue(BlockStateProperties.LIT));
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
