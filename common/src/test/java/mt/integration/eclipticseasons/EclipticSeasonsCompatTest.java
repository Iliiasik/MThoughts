package mt.integration.eclipticseasons;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EclipticSeasonsCompatTest {
    private static final String TERM = "info.eclipticseasons.environment.solar_term.spring_equinox";

    @Test
    void aTermWithoutATranslationIsHidden() {
        assertFalse(EclipticSeasonsCompat.isReadable(Component.translatable(TERM), key -> false));
        assertTrue(EclipticSeasonsCompat.isReadable(Component.translatable(TERM), TERM::equals));
    }

    @Test
    void aTermWithItsOwnTextNeedsNoTranslation() {
        assertTrue(EclipticSeasonsCompat.isReadable(Component.literal("Spring Equinox"), key -> false));
        assertTrue(EclipticSeasonsCompat.isReadable(Component.translatableWithFallback(TERM, "Spring Equinox"), key -> false));
    }
}
