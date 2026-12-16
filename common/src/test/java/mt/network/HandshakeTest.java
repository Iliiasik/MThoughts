package mt.network;

import io.netty.buffer.Unpooled;
import mt.MTConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandshakeTest {

    private static FriendlyByteBuf reply(String protocol, String version) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeUtf(protocol);
        buf.writeUtf(version);
        return buf;
    }

    private static TranslatableContents rejected(boolean understood, FriendlyByteBuf reply) {
        Optional<Component> rejection = Handshake.rejection(understood, reply, "1.7");
        assertTrue(rejection.isPresent(), "the client was let in");
        return (TranslatableContents) rejection.orElseThrow().getContents();
    }

    private static List<String> texts(TranslatableContents contents) {
        return Arrays.stream(contents.getArgs()).map(arg -> ((Component) arg).getString()).toList();
    }

    private static void assertBrand(TranslatableContents contents) {
        for (Object arg : contents.getArgs()) {
            assertEquals(TextColor.fromRgb(MTConstants.BRAND_COLOR), ((Component) arg).getStyle().getColor(), "colour of " + arg);
        }
    }

    private static int placeholders(TranslatableContents contents) {
        return Objects.requireNonNull(contents.getFallback()).split("%s", -1).length - 1;
    }

    @Test
    void sameProtocolIsLetIn() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        Handshake.writeReply(buf, "1.7");
        assertEquals(Optional.empty(), Handshake.rejection(true, buf, "1.7"));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void sameProtocolWithAnotherBuildIsLetIn() {
        assertEquals(Optional.empty(), Handshake.rejection(true, reply(Handshake.PROTOCOL, "1.7.1"), "1.7"));
    }

    @Test
    void clientWithoutTheModIsTurnedAway() {
        TranslatableContents contents = rejected(false, new FriendlyByteBuf(Unpooled.buffer()));
        assertEquals("multiplayer.midnightthoughts.missing", contents.getKey());
        assertEquals(List.of("Midnight Thoughts 1.7"), texts(contents));
        assertBrand(contents);
    }

    @Test
    void anotherProtocolIsTurnedAwayWithBothVersions() {
        TranslatableContents contents = rejected(true, reply("9", "1.6.5"));
        assertEquals("multiplayer.midnightthoughts.mismatch", contents.getKey());
        assertEquals(List.of("Midnight Thoughts 1.7", "1.6.5"), texts(contents));
        assertBrand(contents);
    }

    @Test
    void fallbackTextsNameEveryVersion() {
        assertEquals(1, placeholders(rejected(false, new FriendlyByteBuf(Unpooled.buffer()))));
        assertEquals(2, placeholders(rejected(true, reply("9", "1.6.5"))));
    }
}
