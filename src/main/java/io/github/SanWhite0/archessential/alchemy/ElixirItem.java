package io.github.SanWhite0.archessential.alchemy;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.Level;
import java.util.List;

public final class ElixirItem extends PotionItem {
    public final String kind;
    public ElixirItem(String kind) { super(new Properties().stacksTo(16)); this.kind = kind; }
    @Override public ItemStack getDefaultInstance() {
        return PotionUtils.setPotion(super.getDefaultInstance(), AlchemyEffects.TYPES.get(kind).get());
    }
    @Override public String getDescriptionId(ItemStack stack) { return getDescriptionId(); }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        PotionUtils.addPotionTooltip(AlchemyEffects.normalized(stack), lines, 1);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer && PotionUtils.getMobEffects(AlchemyEffects.normalized(player.getItemInHand(hand)))
                .stream().anyMatch(e -> e.getEffect() == AlchemyEffects.RESTORE.get())
                && player.getPersistentData().getLong("archessential_restore_ready") > level.getGameTime()) {
            player.displayClientMessage(Component.translatable("message.archessential.remedy_cooldown"), true);
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        return super.use(level, player, hand);
    }
    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack normalized = AlchemyEffects.normalized(stack);
        // PotionItem consumes and returns a bottle; pass the original stack with its normalized tag.
        stack.setTag(normalized.getTag());
        return super.finishUsingItem(stack, level, entity);
    }
}
