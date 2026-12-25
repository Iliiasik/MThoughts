package mt.client.ui.config;

import net.minecraft.network.chat.Component;

enum ConfigTab {
    OVERLAY("sleep_overlay", "sleepOverlay"),
    INTERFACE("interface", "ui"),
    SCORING("scoring", "scoring"),
    COMFORT("comfort", "comfort"),
    SERVER("server", "server"),
    INTEGRATIONS("integrations", "integrations"),
    EDITOR("editor", null),
    PERSONAL("personal", "personal"),
    SLIDES("editor.slides", null),
    ACHIEVEMENTS("editor.achievements", null),
    WELL_RESTED("editor.well_rested", "wellRested");

    private final String key;
    private final String section;

    ConfigTab(String key, String section) {
        this.key = key;
        this.section = section;
    }

    boolean personal() {
        return this == PERSONAL;
    }

    ConfigTab parent() {
        return this == SLIDES || this == ACHIEVEMENTS || this == WELL_RESTED ? EDITOR : null;
    }

    String section() {
        return section;
    }

    Component title() {
        return Component.translatable("screen.midnightthoughts.config." + key);
    }

    Component description() {
        return Component.translatable("screen.midnightthoughts.config." + key + ".description");
    }
}
