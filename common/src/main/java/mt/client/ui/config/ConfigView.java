package mt.client.ui.config;

import mt.client.render.OverlayRect;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

final class ConfigView {
    final ConfigTab tab;
    final List<AbstractWidget> widgets = new ArrayList<>();
    final List<Pane> lists = new ArrayList<>();
    final List<Painter> painters = new ArrayList<>();
    final List<OverlayRect> zones = new ArrayList<>();
    MidnightThoughtsConfigScreen.MainLayout main;
    StyledButton back;

    ConfigView(ConfigTab tab) {
        this.tab = tab;
    }

    interface Painter {
        void paint(GuiGraphics graphics, int mouseX, int mouseY, float alpha);
    }

    record Area(int left, int top, int right, int bottom) {
        int width() {
            return right - left;
        }

        int height() {
            return bottom - top;
        }
    }

    @FunctionalInterface
    interface FloatSetter {
        void set(float value);
    }

    interface Host {
        EditorDraft draft();

        boolean canEdit();

        void changed();

        void invalid(Object field, boolean invalid);

        void rebuild();

        void swap();

        void announce(Component toast);

        DoubleSupplier content();
    }
}
