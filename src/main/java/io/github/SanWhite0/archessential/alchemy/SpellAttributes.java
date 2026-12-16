package io.github.SanWhite0.archessential.alchemy;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraftforge.registries.*;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=ArchessentialCraft.MOD_ID, bus=Mod.EventBusSubscriber.Bus.MOD)
public final class SpellAttributes {
    public static final DeferredRegister<Attribute> REGISTER = DeferredRegister.create(ForgeRegistries.ATTRIBUTES, ArchessentialCraft.MOD_ID);
    public static final RegistryObject<Attribute> POWER = REGISTER.register("spell_power_multiplier", () ->
            new RangedAttribute("attribute.archessential.spell_power",1,0,64).setSyncable(true));
    public static final RegistryObject<Attribute> COOLDOWN = REGISTER.register("spell_cooldown_multiplier", () ->
            new RangedAttribute("attribute.archessential.spell_cooldown",1,.05,10).setSyncable(true));
    @SubscribeEvent public static void attributes(EntityAttributeModificationEvent event) {
        for (var type : event.getTypes()) { event.add(type,POWER.get()); event.add(type,COOLDOWN.get()); }
    }
    private SpellAttributes() {}
}
