package io.github.SanWhite0.archessential.alchemy;

import net.minecraft.nbt.ListTag;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import java.util.*;
import java.util.function.Predicate;

/** Combines one dose of each input without multiplying duration, potency or bottle count. */
public final class PotionMixing {
    public record Mix(int[] used, ItemStack output, List<ItemStack> residuals) {}

    public static Mix mix(List<ItemStack> slots) {
        return mix(slots, GoetyBrewCompat::isBrew);
    }

    /** Empty bottles returned by normal potions and standard-only Goety brews. */
    public static int emptyBottleCount(Mix mix, List<ItemStack> slots) {
        return emptyBottleCount(mix, slots, GoetyBrewCompat::isBrew);
    }

    static int emptyBottleCount(Mix mix, List<ItemStack> slots, Predicate<ItemStack> brewDetector) {
        int bottles = 0;
        for (int i = 0; i < slots.size(); i++) {
            if (mix.used()[i] <= 0) continue;
            ItemStack input = slots.get(i);
            if (input.getItem() instanceof PotionItem)
                bottles++;
            else if (brewDetector.test(input) && !GoetyBrewCompat.hasCustomBrewEffects(input))
                bottles++;
        }
        return bottles;
    }

    /** Package-visible detector overload lets GameTests exercise the split without Goety installed. */
    static Mix mix(List<ItemStack> slots, Predicate<ItemStack> brewDetector) {
        int[] used = new int[slots.size()];
        Map<MobEffect, MobEffectInstance> effects = new LinkedHashMap<>();
        List<ItemStack> residuals = new ArrayList<>();
        int doses = 0, splash = 0, lingering = 0;
        boolean hasSplashDose = false;
        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = slots.get(i);
            if (stack.isEmpty() || stack.is(Items.GLASS_BOTTLE)) continue;
            if (stack.is(Items.GUNPOWDER)) { splash++; used[i] = 1; continue; }
            if (stack.is(Items.DRAGON_BREATH)) { lingering++; used[i] = 1; continue; }
            if (brewDetector.test(stack)) {
                List<MobEffectInstance> dose = PotionUtils.getMobEffects(AlchemyEffects.normalized(stack));
                boolean hasCustom = GoetyBrewCompat.hasCustomBrewEffects(stack);
                if (dose.isEmpty() && !hasCustom) return null;
                doses++; used[i] = 1;
                if (hasCustom) residuals.add(GoetyBrewCompat.residualBrew(stack));
                for (MobEffectInstance effect : dose) effects.merge(effect.getEffect(), new MobEffectInstance(effect), PotionMixing::mergeEffect);
                continue;
            }
            if (!(stack.getItem() instanceof PotionItem)) return null;
            List<MobEffectInstance> dose = net.minecraft.world.item.alchemy.PotionUtils.getMobEffects(AlchemyEffects.normalized(stack));
            if (dose.isEmpty()) return null;
            hasSplashDose |= stack.is(Items.SPLASH_POTION);
            doses++; used[i] = 1;
            for (MobEffectInstance effect : dose) effects.merge(effect.getEffect(), new MobEffectInstance(effect), PotionMixing::mergeEffect);
        }
        if (doses == 0 || doses > 3 || splash > 1 || lingering > 1 || (doses == 1 && splash == 0 && lingering == 0)) return null;
        if (lingering > 0 && splash == 0 && !hasSplashDose) return null;
        if (effects.isEmpty() || effects.size() > 8) return null;
        ItemStack output = lingering > 0 ? new ItemStack(Items.LINGERING_POTION)
                : splash > 0 ? new ItemStack(Items.SPLASH_POTION) : AlchemyContent.COCKTAIL.get().getDefaultInstance();
        PotionUtils.setPotion(output, Potions.WATER);
        ListTag tag = new ListTag();
        effects.values().forEach(e -> tag.add(e.save(new net.minecraft.nbt.CompoundTag())));
        output.getOrCreateTag().put("CustomPotionEffects", tag);
        output.getOrCreateTag().putInt("CustomPotionColor", PotionUtils.getColor(effects.values()));
        output.setHoverName(net.minecraft.network.chat.Component.translatable("item.archessential.alchemical_cocktail"));
        return new Mix(used, output, List.copyOf(residuals));
    }

    private static MobEffectInstance mergeEffect(MobEffectInstance a, MobEffectInstance b) {
        int duration = a.isInfiniteDuration() || b.isInfiniteDuration() ? MobEffectInstance.INFINITE_DURATION
                : Math.max(a.getDuration(), b.getDuration());
        return new MobEffectInstance(a.getEffect(), duration, Math.max(a.getAmplifier(), b.getAmplifier()), a.isAmbient() || b.isAmbient(),
                a.isVisible() || b.isVisible(), a.showIcon() || b.showIcon());
    }

    private PotionMixing() {}
}
