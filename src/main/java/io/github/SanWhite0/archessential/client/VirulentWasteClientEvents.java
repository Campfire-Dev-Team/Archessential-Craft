package io.github.SanWhite0.archessential.client;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import io.github.SanWhite0.archessential.alchemy.VirulentWasteItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ArchessentialCraft.MOD_ID, value = Dist.CLIENT)
public final class VirulentWasteClientEvents {
    /** Vanilla 1.20.1 ignores the nausea amplifier for screen intensity; boost the strongest tier. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) return;
        MobEffectInstance nausea = player.getEffect(MobEffects.CONFUSION);
        if (nausea == null || nausea.getAmplifier() < VirulentWasteItem.NAUSEA_AMPLIFIER) return;
        player.spinningEffectIntensity = Math.max(player.spinningEffectIntensity, VirulentWasteItem.NAUSEA_VISUAL_INTENSITY);
        player.oSpinningEffectIntensity = Math.max(player.oSpinningEffectIntensity, VirulentWasteItem.NAUSEA_VISUAL_INTENSITY);
    }

    private VirulentWasteClientEvents() {}
}
