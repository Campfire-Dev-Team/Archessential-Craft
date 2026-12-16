package io.github.SanWhite0.archessential.client;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ArchessentialCraft.MOD_ID, value = Dist.CLIENT)
public final class ManaHud {
    private static final int X = 8;
    private static final int Y = 8;
    private static final int HEIGHT = 70;

    private ManaHud() {
    }

    @SubscribeEvent
    public static void onRender(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) return;
        GuiGraphics graphics = event.getGuiGraphics();
        int filled = (int) Math.round(HEIGHT * (double) ClientManaState.current() / ClientManaState.maximum());
        graphics.fill(X, Y, X + 12, Y + HEIGHT + 4, 0xFF24202F);
        graphics.fill(X + 2, Y + 2, X + 10, Y + HEIGHT + 2, 0xFF4B435C);
        graphics.fill(X + 2, Y + HEIGHT + 2 - filled, X + 10, Y + HEIGHT + 2, 0xFF8B5ED0);
        graphics.drawString(minecraft.font, Component.translatable("gui.archessential.mana"),
                X + 16, Y + 1, 0xFFDDD5EE, true);
        graphics.drawString(minecraft.font, ClientManaState.current() + "/" + ClientManaState.maximum(),
                X + 16, Y + 12, 0xFFDDD5EE, true);
    }
}
