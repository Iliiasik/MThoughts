package mt;

import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MTConstants {
    public static final String MOD_ID = "midnightthoughts";
    public static final int BRAND_COLOR = 0x4D8EFF;
    public static final Logger LOGGER = LoggerFactory.getLogger("MidnightThoughts");

    private MTConstants() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
