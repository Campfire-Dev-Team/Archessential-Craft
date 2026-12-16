package io.github.SanWhite0.archessential.alchemy;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Integer mana units. All mutations run on the logical server. Simulation must not mutate. */
public interface ManaPort {
    Capability<ManaPort> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {});
    int receive(int amount, boolean simulate);
    int stored();
    int capacity();

    @Mod.EventBusSubscriber(modid=ArchessentialCraft.MOD_ID, bus=Mod.EventBusSubscriber.Bus.MOD)
    final class Registration {
        @SubscribeEvent public static void register(RegisterCapabilitiesEvent event) { event.register(ManaPort.class); }
    }
}
