package com.kirill.screenshotmanager.legacy;

import java.awt.Desktop;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import javax.imageio.ImageIO;

public final class LegacyImageOps {
    private LegacyImageOps() {}

    public static File latest(File directory) {
        File[] files = directory.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".png"));
        if (files == null || files.length == 0) return null;
        Arrays.sort(files, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                int time = Long.compare(b.lastModified(), a.lastModified());
                return time != 0 ? time : b.getName().compareTo(a.getName());
            }
        });
        return files[0];
    }

    public static void copyToClipboard(File file) throws IOException {
        final Image image = ImageIO.read(file);
        if (image == null) throw new IOException("Unsupported screenshot image");
        Transferable transferable = new Transferable() {
            @Override public DataFlavor[] getTransferDataFlavors() { return new DataFlavor[] { DataFlavor.imageFlavor }; }
            @Override public boolean isDataFlavorSupported(DataFlavor flavor) { return DataFlavor.imageFlavor.equals(flavor); }
            @Override public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
                if (!isDataFlavorSupported(flavor)) throw new UnsupportedFlavorException(flavor);
                return image;
            }
        };
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(transferable, null);
    }

    public static void openFolder(File file) throws IOException {
        if (!Desktop.isDesktopSupported()) throw new IOException("Desktop integration is unavailable");
        Desktop.getDesktop().open(file.getParentFile());
    }
}
