package io.github.SanWhite0.archessential.client;

import io.github.SanWhite0.archessential.menu.ResearchTableMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;

public final class ResearchTableScreen extends AbstractContainerScreen<ResearchTableMenu> {
    private static final ResourceLocation VANILLA_SLOTS =
            ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int BACKGROUND = 0xFFC6C6C6;
    private Button startButton;
    private final Button[] symbols = new Button[3];
    private boolean wasActive;
    private long revealUntil;

    public ResearchTableScreen(ResearchTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 230;
        imageHeight = 222;
        inventoryLabelY = 126;
    }

    @Override
    protected void init() {
        super.init();
        startButton = addRenderableWidget(Button.builder(Component.translatable("gui.archessential.start"),
                button -> press(0)).bounds(leftPos + 92, topPos + 87, 68, 20).build());
        for (int i = 0; i < symbols.length; i++) {
            final int symbol = i;
            symbols[i] = addRenderableWidget(Button.builder(Component.literal(Integer.toString(i + 1)),
                    button -> press(symbol + 1)).bounds(leftPos + 87 + 24 * i, topPos + 64, 20, 20).build());
        }
    }

    private void press(int button) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        boolean active = menu.isActive();
        if (active && !wasActive) revealUntil = System.currentTimeMillis() + 2600;
        wasActive = active;
        boolean revealing = active && System.currentTimeMillis() < revealUntil;
        startButton.visible = !active && !menu.hasOutput();
        startButton.active = menu.canStart();
        for (Button button : symbols) {
            button.visible = active;
            button.active = !revealing;
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (revealing) {
            int sequence = menu.getSequence();
            for (int i = 0; i < 3; i++) {
                String digit = Integer.toString(sequence % 3 + 1);
                sequence /= 3;
                graphics.drawCenteredString(font, digit, leftPos + 97 + i * 24, topPos + 47, 0x403020);
            }
        } else if (active) {
            for (int i = 0; i < 3; i++) {
                graphics.drawCenteredString(font, i < menu.getProgress() ? "*" : "?",
                        leftPos + 97 + i * 24, topPos + 47, 0x403020);
            }
        }
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF171717);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, BACKGROUND);
        graphics.fill(x + 2, y + 2, x + imageWidth - 2, y + 3, 0xFFFFFFFF);
        graphics.fill(x + 2, y + 3, x + 3, y + imageHeight - 2, 0xFFFFFFFF);
        graphics.fill(x + 3, y + imageHeight - 3, x + imageWidth - 2, y + imageHeight - 2, 0xFF555555);
        graphics.fill(x + imageWidth - 3, y + 3, x + imageWidth - 2, y + imageHeight - 2, 0xFF555555);

        graphics.fill(x + 14, y + 33, x + 57, y + 89, 0xFFAAAAAA);
        graphics.fill(x + 79, y + 32, x + 171, y + 107, 0xFFAAAAAA);
        graphics.fill(x + 175, y + 33, x + 218, y + 89, 0xFFAAAAAA);
        graphics.fill(x + 15, y + 34, x + 56, y + 88, BACKGROUND);
        graphics.fill(x + 80, y + 33, x + 170, y + 106, BACKGROUND);
        graphics.fill(x + 176, y + 34, x + 217, y + 88, BACKGROUND);

        slot(graphics, x + 27, y + 58);
        slot(graphics, x + 88, y + 111);
        slot(graphics, x + 112, y + 111);
        slot(graphics, x + 136, y + 111);
        slot(graphics, x + 183, y + 58);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) slot(graphics, x + 33 + col * 18, y + 136 + row * 18);
        }
        for (int col = 0; col < 9; col++) slot(graphics, x + 33 + col * 18, y + 194);

        if (menu.slots.get(1).getItem().isEmpty()) graphics.renderItem(Items.PAPER.getDefaultInstance(), x + 90, y + 113);
        if (menu.slots.get(2).getItem().isEmpty()) graphics.renderItem(Items.FEATHER.getDefaultInstance(), x + 114, y + 113);
        if (menu.slots.get(3).getItem().isEmpty()) graphics.renderItem(Items.INK_SAC.getDefaultInstance(), x + 138, y + 113);
    }

    private void slot(GuiGraphics graphics, int x, int y) {
        graphics.blit(VANILLA_SLOTS, x, y, 7, 17, 18, 18);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, 34, inventoryLabelY, 0x404040, false);
        graphics.drawCenteredString(font, Component.translatable("gui.archessential.input"), 36, 39, 0x404040);
        graphics.drawCenteredString(font, Component.translatable("gui.archessential.puzzle"), 125, 36, 0x404040);
        graphics.drawCenteredString(font, Component.translatable("gui.archessential.result"), 196, 39, 0x404040);
    }
}
