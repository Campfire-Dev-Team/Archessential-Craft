package io.github.SanWhite0.archessential.alchemy;

import net.minecraft.nbt.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import java.util.*;

/** Optional furnace catalyst: flowing improves yield, stable improves duration or supported potency. */
public final class ElixirFormulation {
    public static ItemStack refine(ItemStack original, boolean potency) {
        ItemStack result = original.copy();
        ListTag effects = new ListTag();
        for (MobEffectInstance effect : PotionUtils.getMobEffects(AlchemyEffects.normalized(original))) {
            MobEffect type = effect.getEffect();
            boolean scalable = type == AlchemyEffects.WARD.get() || type == AlchemyEffects.WIND.get()
                    || type == AlchemyEffects.EMPOWER.get() || type == MobEffects.JUMP;
            int amp = potency && scalable ? Math.min(1,effect.getAmplifier()+1) : effect.getAmplifier();
            int duration = !potency && !type.isInstantenous() ? Math.min(7200,effect.getDuration()*2) : effect.getDuration();
            effects.add(new MobEffectInstance(type,duration,amp).save(new CompoundTag()));
        }
        PotionUtils.setPotion(result,Potions.WATER);
        result.getOrCreateTag().put("CustomPotionEffects",effects);
        return result;
    }
    private ElixirFormulation() {}
}
