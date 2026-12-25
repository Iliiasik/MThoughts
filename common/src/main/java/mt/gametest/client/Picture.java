package mt.gametest.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

record Picture(int width, int height, int[] pixels) {
    static final int NOISE_PIXELS = 20;
    private static final int NOISE_LEVEL = 1;

    record Area(double left, double top, double right, double bottom) {}

    static Picture take(Minecraft minecraft, Path file) {
        try (NativeImage image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
            Files.createDirectories(file.getParent());
            image.writeToFile(file);
            return new Picture(image.getWidth(), image.getHeight(), image.getPixelsRGBA());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static Picture look(Minecraft minecraft, Area area) {
        try (NativeImage image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
            int left = (int) (image.getWidth() * area.left);
            int top = (int) (image.getHeight() * area.top);
            int width = (int) (image.getWidth() * area.right) - left;
            int height = (int) (image.getHeight() * area.bottom) - top;
            int[] pixels = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) pixels[y * width + x] = image.getPixelRGBA(left + x, top + y);
            }
            return new Picture(width, height, pixels);
        }
    }

    int strongestChange(Picture other) {
        int strongest = 0;
        for (int i = 0; i < pixels.length; i++) strongest = Math.max(strongest, difference(pixels[i], other.pixels[i]));
        return strongest;
    }

    int changed(Picture other, Area area) {
        if (width != other.width || height != other.height) {
            throw new AssertionError("the window was resized during the test");
        }
        int changed = 0;
        for (int y = (int) (height * area.top); y < (int) (height * area.bottom); y++) {
            for (int x = (int) (width * area.left); x < (int) (width * area.right); x++) {
                if (difference(pixels[y * width + x], other.pixels[y * width + x]) > NOISE_LEVEL) changed++;
            }
        }
        return changed;
    }

    private static int difference(int first, int second) {
        int strongest = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            strongest = Math.max(strongest, Math.abs((first >> shift & 0xFF) - (second >> shift & 0xFF)));
        }
        return strongest;
    }
}
