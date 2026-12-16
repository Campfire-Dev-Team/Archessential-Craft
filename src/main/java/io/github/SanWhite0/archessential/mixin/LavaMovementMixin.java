package io.github.SanWhite0.archessential.mixin;
import io.github.SanWhite0.archessential.alchemy.AlchemyEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(LivingEntity.class)
public abstract class LavaMovementMixin {
    private boolean archessential$swimming() {
        LivingEntity self = (LivingEntity)(Object)this;
        return self.isInLava() && self.hasEffect(AlchemyEffects.SALAMANDER.get());
    }
    @ModifyConstant(method="travel", constant=@Constant(doubleValue=0.5D))
    private double archessential$drag(double original) { return archessential$swimming() ? .8D : original; }
    @ModifyConstant(method="travel", constant=@Constant(floatValue=0.02F))
    private float archessential$acceleration(float original) { return archessential$swimming() ? .05F : original; }
}
