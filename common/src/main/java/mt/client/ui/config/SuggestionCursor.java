package mt.client.ui.config;

final class SuggestionCursor {
    private int selected;
    private int scroll;
    private boolean follow;

    void reset() {
        selected = 0;
        scroll = 0;
        follow = false;
    }

    int selected(int total) {
        return total == 0 ? -1 : Math.max(0, Math.min(selected, total - 1));
    }

    void move(int delta, int total) {
        if (total == 0) return;
        selected = selected(total) + delta;
        follow = true;
    }

    void scrollBy(int delta) {
        scroll += delta;
    }

    int scroll(int total, int visible) {
        if (follow) {
            int shown = selected(total);
            if (shown < scroll) scroll = shown;
            else if (shown >= scroll + visible) scroll = shown - visible + 1;
            follow = false;
        }
        scroll = Math.max(0, Math.min(scroll, total - visible));
        return scroll;
    }
}
