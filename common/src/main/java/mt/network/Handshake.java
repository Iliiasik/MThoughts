package mt.network;

import mt.MTConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

public final class Handshake {
    public static final ResourceLocation ID = MTConstants.id("handshake");
    public static final String PROTOCOL = "10";

    private static final String KEY = "multiplayer.midnightthoughts.";

    private Handshake() {}

    public static void writeReply(FriendlyByteBuf buf, String modVersion) {
        buf.writeUtf(PROTOCOL);
        buf.writeUtf(modVersion);
    }

    public static Optional<Component> rejection(boolean understood, FriendlyByteBuf reply, String serverVersion) {
        if (!understood) {
            return Optional.of(Component.translatableWithFallback(KEY + "missing",
                    "This server requires Midnight Thoughts %s. Install it to join.", serverVersion));
        }
        String protocol = reply.readUtf();
        String clientVersion = reply.readUtf();
        if (PROTOCOL.equals(protocol)) return Optional.empty();
        return Optional.of(Component.translatableWithFallback(KEY + "mismatch",
                "This server runs Midnight Thoughts %s, but you have %s. Install the same version to join.", serverVersion,
                clientVersion));
    }
}
