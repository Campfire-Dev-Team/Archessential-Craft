package io.github.SanWhite0.archessential.client;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = ArchessentialCraft.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(ArchessentialCraft.RESEARCH_TABLE_MENU.get(), ResearchTableScreen::new));
        event.enqueueWork(() -> MenuScreens.register(io.github.SanWhite0.archessential.alchemy.AlchemyContent.MENU.get(), AlchemyScreen::new));
    }
    @SubscribeEvent
    public static void itemColors(net.minecraftforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register((stack,layer) -> layer==1 && io.github.SanWhite0.archessential.alchemy.Essences.type(stack)>=0
                ? io.github.SanWhite0.archessential.alchemy.Essences.COLORS[io.github.SanWhite0.archessential.alchemy.Essences.type(stack)] : 0xffffff,
                io.github.SanWhite0.archessential.alchemy.AlchemyContent.ESSENCE_BOTTLE.get());
    }
}
