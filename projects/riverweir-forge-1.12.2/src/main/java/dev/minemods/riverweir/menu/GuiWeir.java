package dev.minemods.riverweir.menu;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;

public final class GuiWeir extends GuiContainer {
    private static final ResourceLocation CHEST = new ResourceLocation("textures/gui/container/generic_54.png");
    private final ContainerWeir container;

    public GuiWeir(ContainerWeir container) {
        super(container);
        this.container = container;
        this.xSize = 176;
        this.ySize = container.getImageHeight();
    }

    @Override protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        mc.getTextureManager().bindTexture(CHEST);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, 176, container.getUpperHeight());
        if (container.getNetSlots() == 2) {
            drawRect(guiLeft + 7, guiTop + 17, guiLeft + 169, guiTop + 35, 0xFF343434);
            drawTexturedModalRect(guiLeft + 70, guiTop + 17, 7, 17, 36, 18);
        }
        drawRect(guiLeft, guiTop + container.getUpperHeight(), guiLeft + 176,
            guiTop + container.getPlayerTop(), 0xFF242424);
        drawTexturedModalRect(guiLeft, guiTop + container.getPlayerTop(), 0, 126, 176, 96);
    }

    @Override protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        fontRenderer.drawString(I18n.format("container.riverweir.weir"), 8, 6, 4210752);
        fontRenderer.drawString(I18n.format("gui.riverweir.wear", container.getWear()), 8,
            container.getUpperHeight() + 4, 0xE0E0E0);
        fontRenderer.drawString(I18n.format("gui.riverweir.clog", container.getClog()), 72,
            container.getUpperHeight() + 4, 0xE0E0E0);
        fontRenderer.drawString(I18n.format("gui.riverweir.bait", container.getBait()), 128,
            container.getUpperHeight() + 4, 0xE0E0E0);
        fontRenderer.drawString(I18n.format("container.inventory"), 8,
            container.getPlayerTop() + 4, 4210752);
    }
}
