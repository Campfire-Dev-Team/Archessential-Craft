package io.github.SanWhite0.archessential.mixin;

import io.github.SanWhite0.archessential.alchemy.VirulentWasteEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class VirulentWasteTotemMixin {
    @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), cancellable = true)
    private void archessential$bypassTotemForVirulentWaste(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (VirulentWasteEvents.isVirulentDamage((LivingEntity)(Object)this, source)) cir.setReturnValue(false);
    }
}
