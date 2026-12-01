package mt.client.ui.config;

import mt.client.ui.engine.RenderUtils;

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

    @Override
    public double getAsDouble() {
        long now = System.nanoTime();
        float step = (now - last) / NANOS_PER_MS / duration;
        last = now;
        value = target.getAsBoolean() ? Math.min(1.0f, value + step) : Math.max(0.0f, value - step);
        return RenderUtils.smoothstep(value);
    }
}
