package dev.minemods.culinary.client;
import dev.minemods.culinary.menu.CookingPotMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class CookingPotScreen extends AbstractContainerScreen<CookingPotMenu> {
    public CookingPotScreen(CookingPotMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 186;
        inventoryLabelY = 90;
    }
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF211A16);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF72543C);
        graphics.fill(x + 4, y + 4, x + imageWidth - 4, y + 88, 0xFF3B2B21);
        graphics.fill(x + 4, y + 94, x + imageWidth - 4, y + imageHeight - 4, 0xFF4A382B);
        graphics.fill(x + 106, y + 39, x + 140, y + 47, 0xFF1E1712);
        int width = Math.round(32.0F * Math.min(1.0F, menu.progress() / (float) menu.maxProgress()));
        if (width > 0) graphics.fill(x + 107, y + 40, x + 107 + width, y + 46, 0xFFE2A64B);
        for (int i = 0; i < 3; i++) {
            int color = i < menu.waterUnits() ? 0xFF4D9BC4 : 0xFF28333A;
            graphics.fill(x + 110 + i * 10, y + 62, x + 117 + i * 10, y + 72, color);
        }
    }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 7, 0xFFF4E4C8, false);
        graphics.drawString(font, Component.translatable("gui.worldlogic_culinary.ingredients"), 8, 20, 0xFFE0C8A6, false);
        graphics.drawString(font, Component.translatable("gui.worldlogic_culinary.heat"), 106, 26, 0xFFE0C8A6, false);
        graphics.drawString(font, Component.translatable("gui.worldlogic_culinary.water"), 106, 51, 0xFFE0C8A6, false);
        graphics.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFFE0C8A6, false);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
