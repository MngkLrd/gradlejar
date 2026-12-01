package com.kirill.screenshotmanager.client;

import com.kirill.screenshotmanager.legacy.LegacyImageOps;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

public final class LegacyPreviewScreen extends GuiScreen {
    private final File file;
    private BufferedImage image;
    private DynamicTexture texture;
    private ResourceLocation textureLocation;
    private String status = "F2 capture preview  |  O opens the latest screenshot";

    public LegacyPreviewScreen(File file) { this.file = file; }

    @Override public void initGui() {
        this.buttonList.clear();
        try {
            image = ImageIO.read(file);
            if (image != null) {
                texture = new DynamicTexture(image);
                textureLocation = mc.getTextureManager().getDynamicTextureLocation("screenshotmanager_preview", texture);
            }
        } catch (Exception exception) {
            status = "Could not load screenshot: " + exception.getMessage();
        }
        int y = this.height - 28;
        this.buttonList.add(new GuiButton(1, this.width / 2 - 150, y, 92, 20, "Copy"));
        this.buttonList.add(new GuiButton(2, this.width / 2 - 52, y, 104, 20, "Open Folder"));
        this.buttonList.add(new GuiButton(3, this.width / 2 + 56, y, 92, 20, "Close"));
    }

    @Override protected void actionPerformed(GuiButton button) {
        try {
            if (button.id == 1) {
                LegacyImageOps.copyToClipboard(file);
                status = "Copied to system clipboard";
            } else if (button.id == 2) {
                LegacyImageOps.openFolder(file);
                status = "Opened screenshots folder";
            } else if (button.id == 3) {
                mc.displayGuiScreen(null);
            }
        } catch (Exception exception) {
            status = "Action failed: " + exception.getMessage();
        }
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "Screenshot Manager", this.width / 2, 10, 0xFFFFFF);
        if (image != null && textureLocation != null) {
            float scale = Math.min(1.0F, Math.min((this.width - 40) / (float) image.getWidth(),
                    (this.height - 75) / (float) image.getHeight()));
            int drawW = Math.max(1, Math.round(image.getWidth() * scale));
            int drawH = Math.max(1, Math.round(image.getHeight() * scale));
            int drawX = (this.width - drawW) / 2;
            int drawY = 34;
            mc.getTextureManager().bindTexture(textureLocation);
            drawModalRectWithCustomSizedTexture(drawX, drawY, 0, 0, drawW, drawH, image.getWidth(), image.getHeight());
        }
        drawCenteredString(fontRendererObj, status, this.width / 2, this.height - 42, 0xD0D0D0);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void onGuiClosed() {
        if (texture != null) texture.deleteGlTexture();
        super.onGuiClosed();
    }
}
