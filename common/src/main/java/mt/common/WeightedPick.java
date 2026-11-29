package mt.common;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.ToDoubleFunction;

public final class WeightedPick {
    private WeightedPick() {}

    public static <T> T pick(List<T> items, ToDoubleFunction<T> weight) {
        if (items.isEmpty()) return null;
        double total = 0;
        for (T item : items) total += Math.max(0.0, weight.applyAsDouble(item));
        if (total <= 0) return items.get(ThreadLocalRandom.current().nextInt(items.size()));
        double target = ThreadLocalRandom.current().nextDouble() * total;
        for (T item : items) {
            target -= Math.max(0.0, weight.applyAsDouble(item));
            if (target < 0) return item;
        }
        return items.get(items.size() - 1);
    }
}
