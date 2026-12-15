package mt.client.ui.config;

import net.minecraft.network.chat.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;

class NumberField extends StyledEditBox {
    private NumberField(int width, Component name, String value, Predicate<String> typed, Predicate<String> parser,
            ConfigView.Host host) {
        super(width, name);
        setMaxLength(12);
        setValue(value);
        setFilter(typed);
        setResponder(text -> {
            boolean ok = parser.test(text);
            setInvalid(!ok);
            host.invalid(this, !ok);
            host.changed();
        });
    }

    static NumberField ofInt(int width, Component name, int value, int min, int max, Integer blank,
            IntConsumer setter, ConfigView.Host host) {
        String shown = blank != null && value == blank ? "" : String.valueOf(value);
        return new NumberField(width, name, shown, typed(false, min < 0), text -> {
            if (text.isEmpty()) {
                if (blank == null) return false;
                setter.accept(blank);
                return true;
            }
            try {
                int parsed = Integer.parseInt(text);
                if (parsed < min || parsed > max) return false;
                setter.accept(parsed);
                return true;
            } catch (NumberFormatException exception) {
                return false;
            }
        }, host);
    }

    static NumberField ofFloat(int width, Component name, float value, float min, float max,
            ConfigView.FloatSetter setter, ConfigView.Host host) {
        return new NumberField(width, name, format(value), typed(true, min < 0), text -> {
            try {
                float parsed = Float.parseFloat(text.replace(',', '.'));
                if (!Float.isFinite(parsed) || parsed < min || parsed > max) return false;
                setter.set(parsed);
                return true;
            } catch (NumberFormatException exception) {
                return false;
            }
        }, host);
    }

    static Predicate<String> typed(boolean decimal, boolean signed) {
        Pattern pattern = Pattern.compile((signed ? "-?" : "") + "\\d*" + (decimal ? "([.,]\\d*)?" : ""));
        return text -> pattern.matcher(text).matches();
    }

    private static String format(float value) {
        return new BigDecimal(Float.toString(value)).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
