package mt.client.ui.config;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

final class Reveal implements DoubleSupplier {
    private static final float NANOS_PER_MS = 1_000_000.0f;

    private final BooleanSupplier target;
    private final float duration;
    private float value;
    private long last = System.nanoTime();

    Reveal(BooleanSupplier target, float duration) {
        this.target = target;
        this.duration = duration;
        this.value = target.getAsBoolean() ? 1.0f : 0.0f;
    }

    static float ease(float t) {
        float clamped = Math.max(0.0f, Math.min(1.0f, t));
        return clamped * clamped * (3.0f - 2.0f * clamped);
    }

    static float easeInOut(float t) {
        float clamped = Math.max(0.0f, Math.min(1.0f, t));
        return clamped < 0.5f ? 2 * clamped * clamped : 1 - (float) Math.pow(-2 * clamped + 2, 2) / 2;
    }

    @Override
    public double getAsDouble() {
        long now = System.nanoTime();
        float step = (now - last) / NANOS_PER_MS / duration;
        last = now;
        value = target.getAsBoolean() ? Math.min(1.0f, value + step) : Math.max(0.0f, value - step);
        return ease(value);
    }
}
