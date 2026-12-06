package mt.client.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public class NumberFormatter {
    private static final DecimalFormat DECIMAL_FORMAT =
            new DecimalFormat("#.#", DecimalFormatSymbols.getInstance(Locale.ROOT));
    private static final long THOUSAND = 1_000L;
    private static final long[] UNITS = {THOUSAND, 1_000_000L, 1_000_000_000L};
    private static final String[] SUFFIXES = {"K", "M", "B"};

    public static String formatLargeNumber(int number) {
        return formatLargeNumber((long) number);
    }

    public static String formatLargeNumber(long number) {
        if (number < 0) {
            return "-" + formatLargeNumber(-number);
        }
        if (number < THOUSAND) {
            return String.valueOf(number);
        }

        int unit = 0;
        while (unit < UNITS.length - 1 && number >= UNITS[unit + 1]) unit++;
        String scaled = DECIMAL_FORMAT.format(number / (double) UNITS[unit]);
        if (unit < UNITS.length - 1 && Double.parseDouble(scaled) >= THOUSAND) {
            unit++;
            scaled = DECIMAL_FORMAT.format(number / (double) UNITS[unit]);
        }
        return scaled + SUFFIXES[unit];
    }
}
