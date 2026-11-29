package mt.client.service;

import mt.client.model.Slide;
import mt.client.model.SlideCategory;
import mt.common.WeightedPick;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SlideHistory {
    private final Map<SlideCategory, Deque<String>> order = new EnumMap<>(SlideCategory.class);
    private final Map<SlideCategory, Set<String>> shown = new EnumMap<>(SlideCategory.class);

    static int memory(SlideCategory category, int poolSize) {
        return poolSize / (category == SlideCategory.NIGHTMARE ? 3 : 2);
    }

    public Slide pick(SlideCategory category, List<Slide> preferred, List<Slide> fallback) {
        List<Slide> candidates = fresh(category, preferred);
        if (candidates.isEmpty()) candidates = fresh(category, fallback);
        if (candidates.isEmpty()) candidates = preferred.isEmpty() ? fallback : preferred;
        Slide slide = WeightedPick.pick(candidates, Slide::rarity);
        if (slide != null) remember(category, slide.text(), memory(category, preferred.size() + fallback.size()));
        return slide;
    }

    private List<Slide> fresh(SlideCategory category, List<Slide> pool) {
        Set<String> recent = shown.get(category);
        if (recent == null || recent.isEmpty()) return pool;
        List<Slide> fresh = new ArrayList<>(pool.size());
        for (Slide slide : pool) {
            if (!recent.contains(slide.text())) fresh.add(slide);
        }
        return fresh;
    }

    private void remember(SlideCategory category, String text, int limit) {
        Deque<String> queue = order.computeIfAbsent(category, key -> new ArrayDeque<>());
        Set<String> recent = shown.computeIfAbsent(category, key -> new HashSet<>());
        if (recent.add(text)) queue.addLast(text);
        while (queue.size() > limit) recent.remove(queue.removeFirst());
    }
}
