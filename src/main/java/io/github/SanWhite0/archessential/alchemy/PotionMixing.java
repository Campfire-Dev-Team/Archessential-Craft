package io.github.SanWhite0.archessential.alchemy;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import java.util.*;

/** Combines one dose of each input without multiplying duration, potency or bottle count. */
public final class PotionMixing {
    public record Mix(int[] used, ItemStack output) {}
    public static Mix mix(List<ItemStack> slots) {
        int[] used = new int[slots.size()];
        Map<MobEffect, MobEffectInstance> effects = new LinkedHashMap<>();
        int doses = 0, splash = 0, lingering = 0;
        boolean hasSplashDose = false;
        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = slots.get(i);
            if (stack.isEmpty() || stack.is(Items.GLASS_BOTTLE)) continue;
            if (stack.is(Items.GUNPOWDER)) { splash++; used[i] = 1; continue; }
            if (stack.is(Items.DRAGON_BREATH)) { lingering++; used[i] = 1; continue; }
            if (!(stack.getItem() instanceof PotionItem)) return null;
            List<MobEffectInstance> dose = net.minecraft.world.item.alchemy.PotionUtils.getMobEffects(AlchemyEffects.normalized(stack));
            if (dose.isEmpty()) return null;
            hasSplashDose |= stack.is(Items.SPLASH_POTION);
            doses++; used[i] = 1;
            for (MobEffectInstance effect : dose) effects.merge(effect.getEffect(), new MobEffectInstance(effect), (a, b) ->
                    new MobEffectInstance(a.getEffect(), Math.max(a.getDuration(), b.getDuration()), Math.max(a.getAmplifier(), b.getAmplifier())));
        }
        if (doses == 0 || doses > 3 || splash > 1 || lingering > 1 || (doses == 1 && splash == 0 && lingering == 0)) return null;
        if (lingering > 0 && splash == 0 && !hasSplashDose) return null;
        if (effects.size() > 8) return null;
        ItemStack output = lingering > 0 ? new ItemStack(Items.LINGERING_POTION)
                : splash > 0 ? new ItemStack(Items.SPLASH_POTION) : AlchemyContent.COCKTAIL.get().getDefaultInstance();
        PotionUtils.setPotion(output, Potions.WATER);
        ListTag tag = new ListTag();
        effects.values().forEach(e -> tag.add(e.save(new net.minecraft.nbt.CompoundTag())));
        output.getOrCreateTag().put("CustomPotionEffects", tag);
        output.getOrCreateTag().putInt("CustomPotionColor", PotionUtils.getColor(effects.values()));
        output.setHoverName(net.minecraft.network.chat.Component.translatable("item.archessential.alchemical_cocktail"));
        return new Mix(used, output);
    }
    private PotionMixing() {}
}
