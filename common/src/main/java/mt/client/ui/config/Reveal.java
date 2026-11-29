package mt.client.ui.config;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

final class Reveal implements DoubleSupplier {
    static final float DURATION_MS = 250.0f;

    private static final float FADE_MS = 120.0f;
    private static final float SPACE_MS = 200.0f;
    private static final float REFERENCE_HEIGHT = 120.0f;
    private static final float MAX_STRETCH = 2.0f;
    private static final float NANOS_PER_MS = 1_000_000.0f;

    private final BooleanSupplier target;
    private float duration;
    private float value;
    private long last = System.nanoTime();

    Reveal(BooleanSupplier target) {
        this(target, DURATION_MS);
    }

    Reveal(BooleanSupplier target, float duration) {
        this.target = target;
        this.duration = duration;
        this.value = target.getAsBoolean() ? 1.0f : 0.0f;
    }

    void fitHeight(int height) {
        float stretch = Math.max(1.0f, Math.min(MAX_STRETCH, (float) Math.cbrt(height / REFERENCE_HEIGHT)));
        duration = FADE_MS + SPACE_MS * stretch;
    }

    DoubleSupplier space() {
        return () -> smoother(linear() / spaceShare());
    }

    DoubleSupplier opacity() {
        return () -> {
            float share = spaceShare();
            return smoother((linear() - share) / (1.0f - share));
        };
    }

    private float spaceShare() {
        return 1.0f - FADE_MS / duration;
    }

    static float ease(float t) {
        float clamped = Math.max(0.0f, Math.min(1.0f, t));
        return clamped * clamped * (3.0f - 2.0f * clamped);
    }

    static float smoother(float t) {
        float clamped = Math.max(0.0f, Math.min(1.0f, t));
        return clamped * clamped * clamped * (clamped * (clamped * 6.0f - 15.0f) + 10.0f);
    }

    static float easeInOut(float t) {
        float clamped = Math.max(0.0f, Math.min(1.0f, t));
        return clamped < 0.5f ? 2 * clamped * clamped : 1 - (float) Math.pow(-2 * clamped + 2, 2) / 2;
    }

    @Override
    public double getAsDouble() {
        return ease(linear());
    }

    private float linear() {
        long now = System.nanoTime();
        float step = (now - last) / NANOS_PER_MS / duration;
        last = now;
        value = target.getAsBoolean() ? Math.min(1.0f, value + step) : Math.max(0.0f, value - step);
        return value;
    }
}
