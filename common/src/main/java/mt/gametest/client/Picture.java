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

    int changed(Picture other, Area area) {
        if (width != other.width || height != other.height) {
            throw new AssertionError("the window was resized during the test");
        }
        int changed = 0;
        for (int y = (int) (height * area.top); y < (int) (height * area.bottom); y++) {
            for (int x = (int) (width * area.left); x < (int) (width * area.right); x++) {
                if (differs(pixels[y * width + x], other.pixels[y * width + x])) changed++;
            }
        }
        return changed;
    }

    private static boolean differs(int first, int second) {
        for (int shift = 0; shift < 24; shift += 8) {
            if (Math.abs((first >> shift & 0xFF) - (second >> shift & 0xFF)) > NOISE_LEVEL) return true;
        }
        return false;
    }
}
