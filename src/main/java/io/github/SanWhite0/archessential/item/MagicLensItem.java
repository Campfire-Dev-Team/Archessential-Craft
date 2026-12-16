package io.github.SanWhite0.archessential.item;

import io.github.SanWhite0.archessential.magic.ManaSystem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class MagicLensItem extends Item {
    public MagicLensItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                io.github.SanWhite0.archessential.alchemy.AlchemyResearch.award(server, "observation");
                ItemStack subject = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                io.github.SanWhite0.archessential.magic.ItemAspectData.forItem(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(subject.getItem()))
                        .ifPresent(vector -> {
                            int[] amounts = io.github.SanWhite0.archessential.alchemy.Essences.values(vector);
                            boolean precise = io.github.SanWhite0.archessential.alchemy.AlchemyResearch.known(server, "distillation");
                            for (int i = 0; i < 7; i++) if (amounts[i] > 0) server.sendSystemMessage(Component.literal("")
                                    .append(io.github.SanWhite0.archessential.alchemy.Essences.name(i)).append(precise ? ": " + amounts[i] : " ✓"));
                        });
            }
            int value = ManaSystem.chunkMana(level, player.chunkPosition().x, player.chunkPosition().z);
            int baseline = ManaSystem.chunkBaseline();
            String key = value > baseline ? "high" : value < baseline ? "low" : "equal";
            player.displayClientMessage(Component.translatable("message.archessential.magic_lens." + key), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
