package mt.client.ui.summary;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeaderDotsTest {

    @Test
    void dotsKeepClearOfLabelAndValueAtEveryScale() {
        for (int scale = 1; scale <= 6; scale++) {
            for (int left = 0; left < 7; left++) {
                for (int label = 0; label <= 60; label++) {
                    for (int value = 0; value <= 40; value++) {
                        int from = left + label * scale;
                        int to = left + 82 * scale - value * scale;
                        int[] dots = StatsPanelRenderer.leaderDots(from, to, scale);
                        String at = "scale " + scale + " left " + left + " label " + label + " value " + value;
                        for (int x : dots) {
                            assertTrue(x >= from + scale, "dot touches the label, " + at);
                            assertTrue(x + scale <= to - SummaryLayout.LEADER_GAP * scale, "dot touches the value, " + at);
                            assertEquals(0, (x - left) % scale, "dot off the texel grid, " + at);
                        }
                    }
                }
            }
        }
    }

    @Test
    void everyRowStartsTheSameDistanceAfterItsLabel() {
        for (int scale = 1; scale <= 6; scale++) {
            for (int label = 0; label <= 60; label++) {
                int from = 10 + label * scale;
                int[] dots = StatsPanelRenderer.leaderDots(from, from + 60 * scale, scale);
                assertEquals(from + (SummaryLayout.LEADER_GAP - 1) * scale, dots[0],
                        "first dot moved at scale " + scale + " label " + label);
                for (int i = 1; i < dots.length; i++) {
                    assertEquals(SummaryLayout.LEADER_STEP * scale, dots[i] - dots[i - 1], "uneven step at scale " + scale);
                }
            }
        }
    }

    @Test
    void noDotsWhenThereIsNoRoom() {
        assertEquals(0, StatsPanelRenderer.leaderDots(40, 43, 1).length);
        assertEquals(1, StatsPanelRenderer.leaderDots(40, 44, 1).length, "room for exactly one dot");
        assertEquals(0, StatsPanelRenderer.leaderDots(50, 40, 3).length);
    }
}
