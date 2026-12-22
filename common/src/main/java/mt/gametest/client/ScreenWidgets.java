package mt.gametest.client;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationThunk;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class ScreenWidgets {
    private static final int SCROLL_LIMIT = 200;
    private static final int SCROLL_TO_TOP = 1000;

    private ScreenWidgets() {}

    private static List<AbstractWidget> whole(Screen screen) {
        List<AbstractWidget> found = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget) found.add(widget);
            else if (child instanceof ContainerEventHandler pane) collect(pane, found);
        }
        return found;
    }

    private static void collect(ContainerEventHandler pane, List<AbstractWidget> found) {
        for (GuiEventListener child : pane.children()) {
            if (child instanceof AbstractWidget widget && isInside(pane, widget)) found.add(widget);
        }
    }

    private static boolean isInside(ContainerEventHandler pane, AbstractWidget widget) {
        return pane.isMouseOver(widget.getX(), widget.getY())
                && pane.isMouseOver(widget.getX() + widget.getWidth() - 1, widget.getY() + widget.getHeight() - 1);
    }

    static Optional<AbstractWidget> find(Screen screen, String name, int index) {
        Optional<AbstractWidget> found = visible(screen, name, index);
        if (found.isPresent()) return found;
        scrollToTop(screen);
        for (int i = 0; i < SCROLL_LIMIT && found.isEmpty(); i++) {
            found = visible(screen, name, index);
            if (found.isEmpty()) scroll(screen, -1);
        }
        return found;
    }

    private static Optional<AbstractWidget> visible(Screen screen, String name, int index) {
        return whole(screen).stream().filter(widget -> isNamed(widget, name)).skip(index).findFirst();
    }

    private static boolean isNamed(AbstractWidget widget, String name) {
        if (widget.getMessage().getString().equals(name)) return true;
        String option = CommonComponents.optionNameValue(Component.literal(name), widget.getMessage()).getString();
        return narrated(widget).equals(option);
    }

    private static String narrated(AbstractWidget widget) {
        StringBuilder title = new StringBuilder();
        widget.updateNarration(new NarrationElementOutput() {
            @Override
            public void add(@NotNull NarratedElementType type, @NotNull NarrationThunk<?> contents) {
                if (type == NarratedElementType.TITLE) contents.getText(title::append);
            }

            @Override
            public @NotNull NarrationElementOutput nest() {
                return this;
            }
        });
        return title.toString();
    }

    static void scroll(Screen screen, int steps) {
        screen.mouseScrolled(screen.width / 4.0, screen.height / 2.0, 0, steps);
    }

    static void scrollToTop(Screen screen) {
        scroll(screen, SCROLL_TO_TOP);
    }

    static void click(Screen screen, AbstractWidget widget, double along) {
        double x = widget.getX() + widget.getWidth() * along;
        double y = widget.getY() + widget.getHeight() / 2.0;
        screen.mouseClicked(x, y, 0);
        screen.mouseReleased(x, y, 0);
    }

    static String positions(Screen screen) {
        StringBuilder positions = new StringBuilder();
        for (AbstractWidget widget : whole(screen)) positions.append(describe(widget)).append('\n');
        return positions.toString();
    }

    static Optional<String> layoutProblem(Screen screen) {
        List<AbstractWidget> widgets = whole(screen);
        for (int i = 0; i < widgets.size(); i++) {
            AbstractWidget widget = widgets.get(i);
            if (widget.getX() < 0 || widget.getY() < 0 || widget.getX() + widget.getWidth() > screen.width
                    || widget.getY() + widget.getHeight() > screen.height) {
                return Optional.of(describe(widget) + " is outside the " + screen.width + "x" + screen.height + " screen");
            }
            for (AbstractWidget other : widgets.subList(i + 1, widgets.size())) {
                if (overlap(widget, other)) return Optional.of(describe(widget) + " overlaps " + describe(other));
            }
        }
        return Optional.empty();
    }

    private static boolean overlap(AbstractWidget first, AbstractWidget second) {
        return first.getX() < second.getX() + second.getWidth() && second.getX() < first.getX() + first.getWidth()
                && first.getY() < second.getY() + second.getHeight() && second.getY() < first.getY() + first.getHeight();
    }

    private static String describe(AbstractWidget widget) {
        return "\"" + narrated(widget) + "\" at " + widget.getX() + "," + widget.getY()
                + " size " + widget.getWidth() + "x" + widget.getHeight();
    }
}
