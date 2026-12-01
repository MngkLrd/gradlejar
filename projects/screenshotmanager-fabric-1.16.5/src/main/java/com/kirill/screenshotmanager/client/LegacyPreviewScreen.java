package com.kirill.screenshotmanager.client;

import com.kirill.screenshotmanager.legacy.LegacyImageOps;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Identifier;

public final class LegacyPreviewScreen extends Screen {
    private final File file;
    private NativeImageBackedTexture texture;
    private Identifier textureId;
    private int imageWidth;
    private int imageHeight;
    private String status = "F2 capture preview  |  O opens the latest screenshot";

    public LegacyPreviewScreen(File file) {
        super(new LiteralText("Screenshot Manager"));
        this.file = file;
    }

    @Override protected void init() {
        try (InputStream input = Files.newInputStream(file.toPath())) {
            NativeImage image = NativeImage.read(input);
            imageWidth = image.getWidth();
            imageHeight = image.getHeight();
            texture = new NativeImageBackedTexture(image);
            textureId = MinecraftClient.getInstance().getTextureManager()
                    .registerDynamicTexture("screenshotmanager_preview", texture);
        } catch (Exception exception) {
            status = "Could not load screenshot: " + exception.getMessage();
        }
        int y = this.height - 28;
        this.addButton(new ButtonWidget(this.width / 2 - 150, y, 92, 20, new LiteralText("Copy"), b -> {
            try { LegacyImageOps.copyToClipboard(file); status = "Copied to system clipboard"; }
            catch (Exception exception) { status = "Clipboard failed: " + exception.getMessage(); }
        }));
        this.addButton(new ButtonWidget(this.width / 2 - 52, y, 104, 20, new LiteralText("Open Folder"), b -> {
            try { LegacyImageOps.openFolder(file); status = "Opened screenshots folder"; }
            catch (Exception exception) { status = "Folder failed: " + exception.getMessage(); }
        }));
        this.addButton(new ButtonWidget(this.width / 2 + 56, y, 92, 20, new LiteralText("Close"), b -> MinecraftClient.getInstance().openScreen(null)));
    }

    @Override public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
        this.renderBackground(matrices);
        DrawableHelper.drawCenteredText(matrices, this.textRenderer, this.title, this.width / 2, 10, 0xFFFFFF);
        if (textureId != null) {
            float scale = Math.min(1.0F, Math.min((this.width - 40) / (float) imageWidth,
                    (this.height - 75) / (float) imageHeight));
            int drawX = (this.width - Math.max(1, Math.round(imageWidth * scale))) / 2;
            int drawY = 34;
            MinecraftClient.getInstance().getTextureManager().bindTexture(textureId);
            matrices.push();
            matrices.translate(drawX, drawY, 0.0D);
            matrices.scale(scale, scale, 1.0F);
            DrawableHelper.drawTexture(matrices, 0, 0, 0.0F, 0.0F, imageWidth, imageHeight, imageWidth, imageHeight);
            matrices.pop();
        }
        DrawableHelper.drawCenteredText(matrices, this.textRenderer, new LiteralText(status), this.width / 2, this.height - 42, 0xD0D0D0);
        super.render(matrices, mouseX, mouseY, delta);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void removed() {
        if (texture != null) texture.close();
        super.removed();
    }
}
