package com.kirill.screenshotmanager.legacy;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import javax.imageio.ImageIO;

public final class LegacySmoke {
    public static void main(String[] args) throws Exception {
        File root = Files.createTempDirectory("screenshotmanager-legacy").toFile();
        File shots = new File(root, "screenshots");
        if (!shots.mkdirs()) throw new IllegalStateException("Could not create screenshot test folder");
        BufferedImage image = new BufferedImage(12, 8, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(3, 4, 0xff336699);
        File first = new File(shots, "first.png");
        ImageIO.write(image, "png", first);
        if (!first.equals(LegacyImageOps.latest(shots))) throw new AssertionError("Latest screenshot lookup");
        if (ImageIO.read(first).getRGB(3, 4) != 0xff336699) throw new AssertionError("PNG pixel round-trip");
        if (!first.delete()) throw new IllegalStateException("Could not clean test screenshot");
        if (LegacyImageOps.latest(shots) != null) throw new AssertionError("Empty library lookup");
        if (!shots.delete() || !root.delete()) throw new IllegalStateException("Could not clean temporary files");
        System.out.println("Screenshot Manager legacy smoke tests passed");
    }
}
