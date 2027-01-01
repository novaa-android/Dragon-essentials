package dev.dragontrough;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class TroughScreen extends AbstractContainerScreen<TroughMenu> {
    private static final ResourceLocation CHEST =
            ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");

    public TroughScreen(TroughMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 132;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        addButton("-", TroughMenu.LESS, leftPos, 24);
        addButton("+", TroughMenu.MORE, leftPos + imageWidth - 20, 24);
        addButton("-", TroughMenu.FEWER_BARS, leftPos, 46);
        addButton("+", TroughMenu.MORE_BARS, leftPos + imageWidth - 20, 46);
    }

    private void addButton(String label, int id, int x, int above) {
        addRenderableWidget(Button.builder(Component.literal(label),
                        b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                .bounds(x, topPos - above, 20, 20)
                .build());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(CHEST, leftPos, topPos, 0, 0, imageWidth, 35);
        graphics.blit(CHEST, leftPos, topPos + 35, 0, 126, imageWidth, 96);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font,
                Component.translatable("dragontrough.feed_up_to", menu.target()),
                leftPos + imageWidth / 2, topPos - 18, 0xFFFFFF);
        graphics.drawCenteredString(font,
                Component.translatable("dragontrough.start_bars", menu.startBars()),
                leftPos + imageWidth / 2, topPos - 40, 0xFFFFFF);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
