package mt.client.ui.config;

import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;

interface Pane extends GuiEventListener, NarratableEntry, Renderable {
    void setAlpha(float alpha);

    void release(int button);

    double getScrollAmount();

    void setScrollAmount(double amount);
}
