package mt.client.render;

import mt.client.model.Slide;
import mt.client.ui.engine.RenderUtils;
import net.minecraft.util.Mth;

final class SlideSequencer {

    interface Source {
        Slide next();

        int durationMs(Slide slide);

        int fadeOutMs();

        int fadeInMs();
    }

    private enum State { HIDDEN, VISIBLE, TRANSITION }

    private final Source source;
    private State state = State.HIDDEN;
    private Slide current;
    private Slide upcoming;
    private Slide outgoing;
    private long visibleStart;
    private long transitionStart;
    private int duration;
    private float incomingAlpha;
    private float outgoingAlpha;
    private boolean held;

    SlideSequencer(Source source) {
        this.source = source;
    }

    void hold(boolean held) {
        this.held = held;
    }

    void start(long now) {
        current = source.next();
        upcoming = source.next();
        outgoing = null;
        outgoingAlpha = 0f;
        show(now);
    }

    void stop() {
        current = null;
        upcoming = null;
        outgoing = null;
        state = State.HIDDEN;
        incomingAlpha = 0f;
        outgoingAlpha = 0f;
    }

    void update(long now) {
        if (state == State.VISIBLE && !held && now - visibleStart >= duration) {
            outgoing = current;
            current = upcoming != null ? upcoming : source.next();
            upcoming = source.next();
            transitionStart = now;
            outgoingAlpha = 1f;
            incomingAlpha = 0f;
            state = State.TRANSITION;
        } else if (state == State.TRANSITION) {
            long elapsed = now - transitionStart;
            int fadeOut = Math.max(1, source.fadeOutMs());
            int fadeIn = Math.max(1, source.fadeInMs());
            float out = Mth.clamp(elapsed / (float) fadeOut, 0.0f, 1.0f);
            float in = Mth.clamp((elapsed - fadeOut) / (float) fadeIn, 0.0f, 1.0f);
            outgoingAlpha = 1f - RenderUtils.easeInOut(out);
            incomingAlpha = RenderUtils.easeInOut(in);
            if (in >= 1f) {
                outgoing = null;
                outgoingAlpha = 0f;
                show(now);
            }
        }
    }

    private void show(long now) {
        visibleStart = now;
        duration = source.durationMs(current);
        incomingAlpha = 1f;
        state = State.VISIBLE;
    }

    boolean active() {
        return current != null && state != State.HIDDEN;
    }

    float progress(long now) {
        if (state != State.VISIBLE || duration <= 0) return 0f;
        return Mth.clamp((now - visibleStart) / (float) duration, 0.0f, 1.0f);
    }

    Slide current() {
        return current;
    }

    Slide outgoing() {
        return outgoing;
    }

    float incomingAlpha() {
        return incomingAlpha;
    }

    float outgoingAlpha() {
        return outgoingAlpha;
    }
}
