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
        if (candidates.isEmpty()) candidates = notLast(category, preferred.isEmpty() ? fallback : preferred);
        Slide slide = WeightedPick.pick(candidates, Slide::rarity);
        if (slide != null) remember(category, slide.text(), memory(category, distinct(preferred, fallback)));
        return slide;
    }

    private static int distinct(List<Slide> preferred, List<Slide> fallback) {
        Set<String> texts = new HashSet<>();
        for (Slide slide : preferred) texts.add(slide.text());
        for (Slide slide : fallback) texts.add(slide.text());
        return texts.size();
    }

    private List<Slide> notLast(SlideCategory category, List<Slide> pool) {
        Deque<String> queue = order.get(category);
        String last = queue == null ? null : queue.peekLast();
        if (last == null) return pool;
        List<Slide> others = new ArrayList<>(pool.size());
        for (Slide slide : pool) {
            if (!slide.text().equals(last)) others.add(slide);
        }
        return others.isEmpty() ? pool : others;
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
