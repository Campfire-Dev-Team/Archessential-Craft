package io.github.SanWhite0.archessential.alchemy;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ArchessentialCraft.MOD_ID)
public final class AlchemyEvents {
    public static final TagKey<DamageType> SPELL = TagKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "spell"));
    @SubscribeEvent public static void hurt(LivingHurtEvent event) {
        if (event.getSource().is(SPELL) && event.getEntity().hasEffect(AlchemyEffects.WARD.get())) {
            int level = event.getEntity().getEffect(AlchemyEffects.WARD.get()).getAmplifier()+1;
            event.setAmount(event.getAmount() * Math.max(.1F, 1-.3F*level));
        }
    }
    @SubscribeEvent public static void fall(LivingFallEvent event) {
        if (event.getEntity().hasEffect(AlchemyEffects.WIND.get())) event.setCanceled(true);
    }
    @SubscribeEvent public static void applicable(MobEffectEvent.Applicable event) {
        if (event.getEntity().hasEffect(AlchemyEffects.SIGHT.get())
                && (event.getEffectInstance().getEffect() == MobEffects.BLINDNESS || event.getEffectInstance().getEffect() == MobEffects.DARKNESS))
            event.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }
    @SubscribeEvent public static void added(MobEffectEvent.Added event) {
        if (event.getEffectInstance().getEffect() == AlchemyEffects.SALAMANDER.get()) event.getEntity().clearFire();
        if (event.getEffectInstance().getEffect() == AlchemyEffects.SIGHT.get()) {
            event.getEntity().removeEffect(MobEffects.BLINDNESS);
            event.getEntity().removeEffect(MobEffects.DARKNESS);
        }
    }
    private AlchemyEvents() {}
}
