package com.kirill.screenshotmanager.client;

import com.kirill.screenshotmanager.legacy.LegacyImageOps;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.matrix.MatrixStack;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.StringTextComponent;

public final class LegacyPreviewScreen extends Screen {
    private final File file;
    private DynamicTexture texture;
    private ResourceLocation textureLocation;
    private int imageWidth;
    private int imageHeight;
    private String status = "F2 capture preview  |  O opens the latest screenshot";

    public LegacyPreviewScreen(File file) {
        super(new StringTextComponent("Screenshot Manager"));
        this.file = file;
    }

    @Override protected void init() {
        try (InputStream input = Files.newInputStream(file.toPath())) {
            NativeImage image = NativeImage.read(input);
            imageWidth = image.getWidth();
            imageHeight = image.getHeight();
            texture = new DynamicTexture(image);
            textureLocation = Minecraft.getInstance().getTextureManager()
                    .getDynamicTextureLocation("screenshotmanager_preview", texture);
        } catch (Exception exception) {
            status = "Could not load screenshot: " + exception.getMessage();
        }
        int y = this.height - 28;
        this.addButton(new Button(this.width / 2 - 150, y, 92, 20, new StringTextComponent("Copy"), b -> {
            try { LegacyImageOps.copyToClipboard(file); status = "Copied to system clipboard"; }
            catch (Exception exception) { status = "Clipboard failed: " + exception.getMessage(); }
        }));
        this.addButton(new Button(this.width / 2 - 52, y, 104, 20, new StringTextComponent("Open Folder"), b -> {
            try { LegacyImageOps.openFolder(file); status = "Opened screenshots folder"; }
            catch (Exception exception) { status = "Folder failed: " + exception.getMessage(); }
        }));
        this.addButton(new Button(this.width / 2 + 56, y, 92, 20, new StringTextComponent("Close"), b -> this.onClose()));
    }

    @Override public void render(MatrixStack matrices, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(matrices);
        drawCenteredString(matrices, this.font, this.title, this.width / 2, 10, 0xFFFFFF);
        if (textureLocation != null) {
            float scale = Math.min(1.0F, Math.min((this.width - 40) / (float) imageWidth,
                    (this.height - 75) / (float) imageHeight));
            int drawW = Math.max(1, Math.round(imageWidth * scale));
            int drawH = Math.max(1, Math.round(imageHeight * scale));
            int drawX = (this.width - drawW) / 2;
            int drawY = 34;
            Minecraft.getInstance().getTextureManager().bind(textureLocation);
            matrices.pushPose();
            matrices.translate(drawX, drawY, 0.0D);
            matrices.scale(scale, scale, 1.0F);
            blit(matrices, 0, 0, 0.0F, 0.0F, imageWidth, imageHeight, imageWidth, imageHeight);
            matrices.popPose();
        }
        drawCenteredString(matrices, this.font, status, this.width / 2, this.height - 42, 0xD0D0D0);
        super.render(matrices, mouseX, mouseY, partialTicks);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void onClose() {
        if (texture != null) texture.close();
        Minecraft.getInstance().setScreen(null);
    }
}
