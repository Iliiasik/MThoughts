package mt.client.ui.tooltip;

import mt.network.packet.ComfortInfoPacket;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComfortTooltipTest {

    private static final List<Integer> WEIGHTS = List.of(2, 1, 0, 1, 1, -2, -1, -3);

    private static ComfortInfoPacket packet(int total, int found, boolean nightmare, boolean blocked) {
        return new ComfortInfoPacket(BlockPos.ZERO, total, found, WEIGHTS, nightmare, blocked);
    }

    private static ComfortTooltip.Layout layout(ComfortInfoPacket packet) {
        return ComfortTooltip.layout(packet, key -> key);
    }

    private static List<String> weights(ComfortTooltip.Layout layout) {
        return layout.rows().stream().map(row -> row.text().split(" ")[0]).toList();
    }

    @Test
    void cosyRowsAlwaysShowAndUnsettlingOnlyWhenFound() {
        ComfortTooltip.Layout layout = layout(packet(3, 0b0100_0001, false, false));
        assertEquals(List.of("+2", "+1", "+1", "+1", "-1"), weights(layout), "zero weights hide, unfound negatives hide");
        assertEquals(List.of(true, false, false, false, true), layout.rows().stream().map(ComfortTooltip.Row::found).toList());
    }

    private static List<String> rows(List<Integer> weights, int found) {
        return layout(new ComfortInfoPacket(BlockPos.ZERO, 0, found, weights, false, false)).rows().stream()
                .map(ComfortTooltip.Row::text).toList();
    }

    @Test
    void anEmptyListSaysThatNothingAffectsComfort() {
        List<Integer> negative = List.of(-1, -1, -1, -1, -1, -1, -1, -1);
        List<String> nothing = List.of("midnightthoughts.comfort.nothing");
        assertEquals(nothing, rows(negative, 0));
        ComfortInfoPacket empty = new ComfortInfoPacket(BlockPos.ZERO, 0, 0, negative, false, false);
        assertFalse(layout(empty).rows().getFirst().found(), "the note is drawn as quietly as missing rows");
        assertEquals(nothing, rows(List.of(0, 0, 0, 0, 0, 0, 0, 0), 0xFF), "zero weights change nothing even when found");
        assertEquals(List.of("-1  midnightthoughts.comfort.carpet"), rows(negative, 0b10));
        assertEquals(List.of("+3  midnightthoughts.comfort.lighting"), rows(List.of(3, -1, -1, -1, -1, -1, -1, -1), 0));
    }

    @Test
    void levelPipsStayWithinTheWellRestedRange() {
        assertEquals(0, layout(packet(-4, 0, false, false)).level());
        assertEquals(3, layout(packet(3, 0, false, false)).level());
        assertEquals(5, layout(packet(12, 0, false, false)).level());
    }

    @Test
    void blockedSleepOutranksANightmare() {
        assertTrue(layout(packet(-6, 0, true, true)).status().endsWith("blocked"));
        assertTrue(layout(packet(-3, 0, true, false)).status().endsWith("nightmare"));
        assertTrue(layout(packet(2, 0, false, false)).status().endsWith("calm"));
    }

    @Test
    void extraWeightsFromAnOlderServerAreIgnored() {
        List<Integer> longer = List.of(1, 1, 1, 1, 1, -1, -1, -1, 9, 9);
        ComfortTooltip.Layout layout = layout(new ComfortInfoPacket(BlockPos.ZERO, 1, 0xFF, longer, false, false));
        assertEquals(8, layout.rows().size());
    }

    @Test
    void pipsAreCenteredOnTheLettersOfTheTitle() {
        assertEquals(0.0f, ComfortTooltip.pipShift("Comfort", false));
        assertEquals(0.5f, ComfortTooltip.pipShift("Comfort", true), "the shadow makes the line one pixel taller");
        assertEquals(0.5f, ComfortTooltip.pipShift("Комфорт", false), "two letters reach below the line");
        assertEquals(1.0f, ComfortTooltip.pipShift("Комфорт", true));
        assertEquals(0.5f, ComfortTooltip.pipShift("Cosiness rating", false));
        for (String tall : List.of("快適さ", "편안함", "舒适度")) assertEquals(0.5f, ComfortTooltip.pipShift(tall, false), tall);
    }

    @Test
    void tooltipPrefersTheSpotAboveTheCrosshair() {
        assertEquals(new ComfortTooltip.Placement(180, 65), ComfortTooltip.place(480, 270, 120, 60));
    }

    @Test
    void aTallTooltipMovesBesideTheCrosshair() {
        assertEquals(new ComfortTooltip.Placement(250, 70), ComfortTooltip.place(480, 270, 100, 130));
    }

    @Test
    void edgesThatFitExactlyStillCount() {
        assertEquals(new ComfortTooltip.Placement(180, 6), ComfortTooltip.place(480, 270, 120, 119), "touching the top inset");
        assertEquals(new ComfortTooltip.Placement(6, 65), ComfortTooltip.place(480, 270, 468, 60), "touching both side insets");
        assertEquals(new ComfortTooltip.Placement(250, 70), ComfortTooltip.place(480, 270, 224, 130), "touching the right inset");
        assertEquals(new ComfortTooltip.Placement(250, 6), ComfortTooltip.place(480, 270, 100, 258), "touching top and bottom insets");
    }

    @Test
    void oneMorePixelNoLongerFits() {
        assertEquals(new ComfortTooltip.Placement(244, 6), ComfortTooltip.place(480, 270, 230, 130));
        assertEquals(new ComfortTooltip.Placement(374, 6), ComfortTooltip.place(480, 270, 100, 262));
    }

    @Test
    void aTooltipThatFitsNowhereGoesToTheTopCorner() {
        assertEquals(new ComfortTooltip.Placement(174, 6), ComfortTooltip.place(480, 270, 300, 130));
        assertEquals(new ComfortTooltip.Placement(6, 6), ComfortTooltip.place(200, 270, 190, 60));
    }

    @Test
    void tooltipNeverLeavesTheScreenAndAvoidsTheCrosshair() {
        for (int width = 200; width <= 900; width += 70) {
            for (int height = 120; height <= 500; height += 40) {
                for (int[] size : new int[][]{{80, 40}, {120, 90}, {160, 130}}) {
                    ComfortTooltip.Placement placement = ComfortTooltip.place(width, height, size[0], size[1]);
                    String at = " at " + width + "x" + height + " for " + size[0] + "x" + size[1];
                    if (size[1] > height - 12 || size[0] > width - 12) continue;
                    assertTrue(placement.x() >= 0 && placement.x() + size[0] <= width, "off screen sideways" + at);
                    assertTrue(placement.y() >= 0 && placement.y() + size[1] <= height, "off screen vertically" + at);
                    boolean coversX = placement.x() <= width / 2 && placement.x() + size[0] >= width / 2;
                    boolean coversY = placement.y() <= height / 2 && placement.y() + size[1] >= height / 2;
                    boolean roomSomewhere = size[1] + 20 <= height / 2 || size[0] + 20 <= width / 2;
                    if (roomSomewhere) assertFalse(coversX && coversY, "covers the crosshair" + at);
                }
            }
        }
    }
}
