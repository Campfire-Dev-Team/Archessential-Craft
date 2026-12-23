package io.github.SanWhite0.archessential.alchemy;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class VirulentWasteItem extends Item {
    public static final int NAUSEA_TICKS = 600;
    public static final int NAUSEA_AMPLIFIER = 4;
    public static final int POISON_TICKS = 120;
    public static final int POISON_AMPLIFIER = 0;
    public static final int WITHER_TICKS = 19;
    public static final int WITHER_AMPLIFIER = 5;
    public static final int SUPPRESS_WITHER_TICKS = 60;
    public static final int SUPPRESS_WITHER_AMPLIFIER = 4;
    public static final float EXECUTE_HEALTH_FRACTION = 2.0F / 3.0F;
    public static final float SUPPRESS_HEALTH_FLOOR = 1.0F;
    public static final int BLINDNESS_TICKS = 200;
    public static final int SLOWNESS_TICKS = 200;
    public static final int SLOWNESS_AMPLIFIER = 3;
    public static final int MINING_FATIGUE_TICKS = 3600;
    public static final int MINING_FATIGUE_AMPLIFIER = 1;
    public static final float NAUSEA_VISUAL_INTENSITY = 1.5F;

    public VirulentWasteItem() {
        super(new Item.Properties().food(new FoodProperties.Builder()
                // Vanilla saturation = nutrition * modifier * 2, so 0.5 restores 20 saturation.
                .nutrition(20).saturationMod(0.5F).alwaysEat().build()));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide) applyEffects(entity);
        return result;
    }

    static void applyEffects(LivingEntity entity) {
        // Snapshot the tier when the food is eaten; suppression and execution do not switch mid-toxin.
        boolean execute = entity.getHealth() <= entity.getMaxHealth() * EXECUTE_HEALTH_FRACTION;
        VirulentWasteEvents.begin(entity, execute);
        entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, NAUSEA_TICKS, NAUSEA_AMPLIFIER));
        entity.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, POISON_AMPLIFIER));
        entity.addEffect(new MobEffectInstance(MobEffects.WITHER,
                execute ? WITHER_TICKS : SUPPRESS_WITHER_TICKS,
                execute ? WITHER_AMPLIFIER : SUPPRESS_WITHER_AMPLIFIER));
        entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLINDNESS_TICKS, 0));
        entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOWNESS_TICKS, SLOWNESS_AMPLIFIER));
        entity.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, MINING_FATIGUE_TICKS, MINING_FATIGUE_AMPLIFIER));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.archessential.virulent_waste").withStyle(ChatFormatting.GRAY));
    }
}
