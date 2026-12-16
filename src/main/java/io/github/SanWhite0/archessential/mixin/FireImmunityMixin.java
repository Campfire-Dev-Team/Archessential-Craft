package io.github.SanWhite0.archessential.mixin;
import io.github.SanWhite0.archessential.alchemy.AlchemyEffects;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class FireImmunityMixin {
    @Inject(method="setSecondsOnFire", at=@At("HEAD"), cancellable=true)
    private void archessential$preventIgnition(int seconds, CallbackInfo ci) {
        if ((Object)this instanceof LivingEntity living && living.hasEffect(AlchemyEffects.SALAMANDER.get())) ci.cancel();
    }
    @Inject(method="setRemainingFireTicks", at=@At("HEAD"), cancellable=true)
    private void archessential$preventFireTicks(int ticks, CallbackInfo ci) {
        if (ticks > 0 && (Object)this instanceof LivingEntity living && living.hasEffect(AlchemyEffects.SALAMANDER.get())) ci.cancel();
    }
}
