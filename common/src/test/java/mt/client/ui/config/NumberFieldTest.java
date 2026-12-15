package mt.client.ui.config;

import org.junit.jupiter.api.Test;

import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NumberFieldTest {

    private static void accepts(Predicate<String> typed, String... values) {
        for (String value : values) assertTrue(typed.test(value), value);
    }

    private static void refuses(Predicate<String> typed, String... values) {
        for (String value : values) assertFalse(typed.test(value), value);
    }

    @Test
    void wholeNumbersTakeOnlyDigits() {
        Predicate<String> typed = NumberField.typed(false, false);
        accepts(typed, "", "0", "7", "1440", "007");
        refuses(typed, "a", "12a", "1.5", "1,5", "-3", "-", " 5", "5 ", "+5", "1e3");
    }

    @Test
    void decimalsTakeOneSeparator() {
        Predicate<String> typed = NumberField.typed(true, false);
        accepts(typed, "", "5", "0.5", "0,5", "12.", ".5", ".", "100.25");
        refuses(typed, "1.2.3", "1,2.3", "..", "-1", "-", "x", "1.5f", "NaN", "Infinity", "1e3", "5%");
    }

    @Test
    void signedDecimalsTakeOneLeadingMinus() {
        Predicate<String> typed = NumberField.typed(true, true);
        accepts(typed, "", "-", "-0.5", "-.", "-12,5", "3.75", "-7");
        refuses(typed, "--1", "1-", "5-2", "+1", "-a", "- 1", "-1.2.3");
    }

    @Test
    void signedWholeNumbersTakeOneLeadingMinus() {
        Predicate<String> typed = NumberField.typed(false, true);
        accepts(typed, "", "-", "-12", "12");
        refuses(typed, "--1", "1-", "-1.5", "-1,5");
    }
}
