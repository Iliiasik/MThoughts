package mt.client.ui.config;

import com.mojang.blaze3d.platform.InputConstants;
import mt.client.render.OverlayRect;
import mt.client.ui.engine.RenderUtils;
import mt.common.EditorData;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.ConfigSnapshotPacket;
import mt.network.packet.EditorUploadPacket;
import mt.network.packet.RequestConfigSnapshotPacket;
import mt.network.packet.SaveConfigResultPacket;
import mt.platform.MTClientNetwork;
import mt.server.AchievementLoader;
import mt.server.UserContentInitializer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.DoubleSupplier;

public class MidnightThoughtsConfigScreen extends Screen {
    private static final String KEY = "screen.midnightthoughts.config";
    private static final String CURSEFORGE_URL = "https://www.curseforge.com/minecraft/mc-mods/midnight-thoughts";
    private static final String MODRINTH_URL = "https://modrinth.com/mod/midnight-thoughts";

    private static final int MARGIN = 20;
    private static final int TITLE_SCALE = 2;
    private static final int GRID_GAP = 8;
    private static final float DESIGN_WIDTH = 640.0f;
    private static final float DESIGN_HEIGHT = 360.0f;
    private static final float STATUS_WIDTH = 200.0f;
    private static final float TITLE_TEXEL = 2.1f;
    private static final int TITLE_GLYPH_TOP = 4;
    private static final int TITLE_GLYPH_BOTTOM = 19;
    private static final int MENU_STEP = 24;
    private static final int MENU_ROOMY_STEP = 25;
    private static final int MENU_TOP_GAP = 12;
    private static final int STATUS_GAP = 4;
    private static final int MENU_ROOMY_HEIGHT = 22;
    private static final int MENU_GROUP_GAP = 8;
    private static final int MENU_HEADER = 14;
    private static final int MENU_HEADER_GAP = 6;
    private static final float MENU_HEADER_LINE = 0.32f;
    private static final int MENU_COLUMN_GAP = 16;
    private static final float MENU_STAGGER = 0.1f;
    private static final float MAIN_LIFT = 70.0f;
    private static final int BUTTON_WIDTH = 90;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 4;
    private static final int LINK_GAP = 6;
    private static final int LIST_GAP = 10;
    private static final int PREVIEW_GAP = 36;
    private static final float PREVIEW_SLIDE_MS = 420.0f;
    private static final float PREVIEW_STAGGER = 0.2f;
    private static final int TITLE_BAR_WIDTH = 6;
    private static final int SUGGESTION_HEIGHT = 22;
    private static final int SUGGESTION_PADDING = 6;
    private static final int SUGGESTION_ROWS = 6;
    private static final int ERROR_PADDING = 8;
    private static final int ERROR_MIN_WIDTH = 60;
    private static final float WAVE_MS = 700.0f;
    private static final float WAVE_SPREAD = 18.0f;
    private static final float TOAST_IN_MS = 150.0f;
    private static final float TOAST_HOLD_MS = 1600.0f;
    private static final float TOAST_OUT_MS = 350.0f;
    private static final int DIALOG_WIDTH = 280;
    private static final int DIALOG_PADDING = 14;
    private static final float DIALOG_DIM = 0.6f;
    private static final long OUT_MS = 220;
    private static final long MAIN_OUT_MS = 450;
    private static final long IN_MS = 300;
    private static final float SWAP_MS = 180.0f;
    private static final ConfigTab[] EDITORS = {ConfigTab.SLIDES, ConfigTab.ACHIEVEMENTS, ConfigTab.WELL_RESTED};

    private static int uploads;

    private final Screen parent;
    private final NightSky sky = new NightSky();
    private final OverlayPreview preview = new OverlayPreview(false);
    private final OverlayPreview nightmarePreview = new OverlayPreview(true);
    private final SlidesEditor slidesEditor = new SlidesEditor();
    private final AchievementsEditor achievementsEditor = new AchievementsEditor();
    private final WellRestedEditor wellRestedEditor = new WellRestedEditor();
    private final Set<Object> invalid = new HashSet<>();
    private Mode mode;
    private EditorDraft draft;
    private int revision;
    private boolean requested;
    private boolean saving;
    private boolean closeAfterSave;
    private boolean rebuildPending;
    private boolean swapping;
    private final Reveal content = new Reveal(() -> !swapping, SWAP_MS);
    private EditorDraft.Snapshot pending;
    private Problem problem;
    private boolean waving;
    private long waveStart;
    private Component toast;
    private long toastStart;
    private final ConfigStyle.Fit toastFit = new ConfigStyle.Fit();

    private ConfigView current;
    private ConfigView previous;
    private long transitionStart;
    private long outMs = OUT_MS;
    private ConfigTab openTab;

    private StyledButton saveButton;
    private StyledButton doneButton;
    private final List<AbstractWidget> dialog = new ArrayList<>();
    private Dialog openDialog;
    private List<FormattedCharSequence> dialogLines = List.of();
    private Suggestions suggestions;
    private final ConfigStyle.Fit errorFit = new ConfigStyle.Fit();

    public MidnightThoughtsConfigScreen(Screen parent) {
        super(Component.translatable(KEY));
        this.parent = parent;
        this.mode = Minecraft.getInstance().level == null ? Mode.LOCAL : Mode.LOADING;
        this.draft = EditorDraft.local();
    }

    @Override
    protected void init() {
        long now = System.currentTimeMillis();
        Dropdown.close();
        sky.reset(now);
        int y = bottomRow();
        doneButton = new StyledButton(doneX(openTab), y, BUTTON_WIDTH, BUTTON_HEIGHT,
                CommonComponents.GUI_DONE, button -> onClose()).control();
        saveButton = new StyledButton(saveX(openTab), y, BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.translatable(KEY + ".save"), button -> save()).control();
        previous = null;
        invalid.clear();
        current = build(openTab);
        if (openDialog != null) showDialog(openDialog);
        else attach();
        if (mode == Mode.LOADING && !requested) {
            requested = true;
            MTClientNetwork.sendToServer(new RequestConfigSnapshotPacket());
        }
    }

    public void onSnapshot(ConfigSnapshotPacket packet) {
        requested = false;
        EditorData data = EditorData.fromJson(packet.data());
        if (data == null || data.config == null) return;
        if (data.slides == null) data.slides = new LinkedHashMap<>();
        if (data.achievements == null) data.achievements = new ArrayList<>();
        data.config.getUi().copyPersonal(MidnightThoughtsConfig.getInstance().getUi());
        EditorDraft fresh = EditorDraft.of(data);
        fresh.config.getUi().copyPersonal(draft.config.getUi());
        if (fresh.dirty()) fresh.touch();
        draft = fresh;
        revision = packet.revision();
        mode = packet.canEdit() ? Mode.EDIT : Mode.READ_ONLY;
        rebuild();
    }

    public void onSaveResult(SaveConfigResultPacket packet) {
        saving = false;
        switch (packet.status()) {
            case SAVED -> {
                revision = packet.revision();
                if (pending != null) draft.markSaved(pending);
                pending = null;
                if (closeAfterSave) {
                    close();
                    return;
                }
            }
            case CONFLICT -> {
                closeAfterSave = false;
                showDialog(new Dialog(KEY + ".conflict", List.of(
                        new Choice(Component.translatable(KEY + ".overwrite"), () -> {
                            closeDialog();
                            saveRemote(true);
                        }),
                        new Choice(Component.translatable(KEY + ".reload"), () -> {
                            closeDialog();
                            reload();
                        }),
                        new Choice(CommonComponents.GUI_CANCEL, this::closeDialog))));
            }
            case DENIED -> {
                closeAfterSave = false;
                reload();
                showDialog(new Dialog(KEY + ".denied", List.of(new Choice(CommonComponents.GUI_OK, this::closeDialog))));
            }
            case INVALID -> {
                closeAfterSave = false;
                showDialog(new Dialog(KEY + ".invalid", List.of(new Choice(CommonComponents.GUI_OK, this::closeDialog))));
            }
        }
        onChanged();
    }

    private boolean canEdit() {
        return mode == Mode.LOCAL || mode == Mode.EDIT;
    }

    private void changed() {
        draft.touch();
        onChanged();
    }

    private void rebuild() {
        rebuildPending = true;
    }

    private final ConfigView.Host host = new ConfigView.Host() {
        @Override
        public EditorDraft draft() {
            return draft;
        }

        @Override
        public boolean canEdit() {
            return MidnightThoughtsConfigScreen.this.canEdit();
        }

        @Override
        public void changed() {
            MidnightThoughtsConfigScreen.this.changed();
        }

        @Override
        public void invalid(Object field, boolean value) {
            if (value) invalid.add(field);
            else invalid.remove(field);
            onChanged();
        }

        @Override
        public void rebuild() {
            MidnightThoughtsConfigScreen.this.rebuild();
        }

        @Override
        public void swap() {
            swapping = true;
        }

        @Override
        public DoubleSupplier content() {
            return content;
        }

        @Override
        public void announce(Component message) {
            MidnightThoughtsConfigScreen.this.announce(message);
        }
    };

    private void announce(Component message) {
        waving = true;
        waveStart = Util.getMillis();
        if (message != null) {
            toast = message;
            toastStart = waveStart;
        }
    }

    private void reload() {
        mode = Mode.LOADING;
        requested = true;
        MTClientNetwork.sendToServer(new RequestConfigSnapshotPacket());
        rebuild();
    }

    private void rebuildNow() {
        rebuildPending = false;
        Dropdown.close();
        List<Double> scroll = new ArrayList<>();
        for (Pane list : current.lists) scroll.add(list.getScrollAmount());
        invalid.clear();
        previous = null;
        current = build(openTab);
        for (int i = 0; i < Math.min(scroll.size(), current.lists.size()); i++) {
            current.lists.get(i).setScrollAmount(scroll.get(i));
        }
        clearFocus();
        if (openDialog == null) attach();
    }

    private boolean editable(ConfigTab tab) {
        return canEdit() || tab.personal();
    }

    private int bottomRow() {
        return height - MARGIN - BUTTON_HEIGHT;
    }

    private void attach() {
        clearWidgets();
        current.widgets.forEach(this::addWidget);
        current.lists.forEach(this::addWidget);
        onChanged();
        addWidget(saveButton);
        addWidget(doneButton);
    }

    private int doneX(ConfigTab tab) {
        return tab == null ? MARGIN + (BUTTON_WIDTH + BUTTON_GAP) * 2 : width - MARGIN - BUTTON_WIDTH;
    }

    private int saveX(ConfigTab tab) {
        return tab == null ? MARGIN + BUTTON_WIDTH + BUTTON_GAP : width - MARGIN - BUTTON_WIDTH * 2 - BUTTON_GAP;
    }

    private void switchTo(ConfigTab tab) {
        if (transitioning()) return;
        Dropdown.close();
        swapping = false;
        outMs = openTab == null ? MAIN_OUT_MS : OUT_MS;
        openTab = tab;
        waving = false;
        toast = null;
        invalid.clear();
        if (tab == ConfigTab.OVERLAY) {
            preview.restart();
            nightmarePreview.restart();
        }
        previous = current;
        current = build(tab);
        clearFocus();
        attach();
        transitionStart = System.currentTimeMillis();
    }

    private ConfigView build(ConfigTab tab) {
        return tab == null ? buildMain() : buildTab(tab);
    }

    private ConfigView buildMain() {
        ConfigView view = new ConfigView(null);
        ConfigTab[] tabs = Arrays.stream(ConfigTab.values()).filter(tab -> tab.parent() == null).toArray(ConfigTab[]::new);
        float unit = Math.min(width / DESIGN_WIDTH, height / DESIGN_HEIGHT);
        int textScale = Math.max(1, Math.round(unit));
        float titleScale = Math.min(TITLE_TEXEL * unit, (width - MARGIN * 2) / (float) ConfigStyle.MENU_TITLE_WIDTH);
        float titleTexel = ConfigStyle.pixelWidth(1, titleScale);
        float titleY = MARGIN - TITLE_GLYPH_TOP * titleTexel;
        int titleRight = Math.round(MARGIN + ConfigStyle.MENU_TITLE_WIDTH * titleTexel);
        int headerBottom = Math.round(titleY + TITLE_GLYPH_BOTTOM * titleTexel);

        int linkX = doneX(null) + BUTTON_WIDTH + GRID_GAP * 2;
        int bottomRight = linkX + ConfigStyle.LINK_WIDTH * 2 + LINK_GAP;
        float configX = width - MARGIN - ConfigStyle.MENU_CONFIG_WIDTH * titleTexel;
        float configY = height - MARGIN - TITLE_GLYPH_BOTTOM * titleTexel;
        int statusWidth = Math.max(80, Math.round(STATUS_WIDTH * unit / textScale));
        List<FormattedCharSequence> status = font.split(statusText(), statusWidth);
        int statusLeft = width - MARGIN;
        for (FormattedCharSequence line : status) statusLeft = Math.min(statusLeft, width - MARGIN - font.width(line) * textScale);
        boolean statusBeside = statusLeft >= titleRight + MARGIN * 2;
        int statusY = statusBeside ? MARGIN : headerBottom + STATUS_GAP;
        int statusBottom = statusY + status.size() * font.lineHeight * textScale;
        if (!statusBeside) headerBottom = statusBottom;
        boolean configShown = configX >= bottomRight + MARGIN;

        int menuTop = headerBottom + MENU_TOP_GAP;
        int menuBottom = bottomRow() - GRID_GAP;
        int groupStart = Arrays.asList(tabs).indexOf(ConfigTab.EDITOR);
        int roomyHeight = tabs.length * MENU_ROOMY_STEP - (MENU_ROOMY_STEP - MENU_ROOMY_HEIGHT) + MENU_GROUP_GAP
                + MENU_HEADER * 2;
        boolean compact = menuBottom - menuTop < roomyHeight;
        int columns = compact ? 2 : 1;
        int rows = (tabs.length + columns - 1) / columns;
        int step = compact ? MENU_STEP : MENU_ROOMY_STEP;
        int buttonHeight = compact ? BUTTON_HEIGHT : MENU_ROOMY_HEIGHT;
        int menuHeight = compact ? rows * step - (step - buttonHeight) : roomyHeight;
        int centered = compact ? headerBottom + (bottomRow() - headerBottom - menuHeight) / 2 : (height - menuHeight) / 2;
        int top = Math.max(menuTop, Math.min(menuBottom - menuHeight, centered));
        int footerWidth = BUTTON_WIDTH * 3 + BUTTON_GAP * 2;
        int buttonWidth = compact ? Math.min(footerWidth, (width - MARGIN * 2 - MENU_COLUMN_GAP) / 2) : footerWidth;
        int left = compact ? (width - columns * buttonWidth - (columns - 1) * MENU_COLUMN_GAP) / 2 : MARGIN;

        List<AbstractWidget> slide = new ArrayList<>();
        List<Integer> baseX = new ArrayList<>();
        List<MenuHeader> headers = new ArrayList<>();
        if (!compact) {
            headers.add(new MenuHeader(Component.translatable(KEY + ".menu.settings"), left, top, buttonWidth, false, 0));
            headers.add(new MenuHeader(Component.translatable(KEY + ".menu.more"), left,
                    top + MENU_HEADER + groupStart * step + MENU_GROUP_GAP, buttonWidth, true, groupStart));
        }
        for (int i = 0; i < tabs.length; i++) {
            ConfigTab tab = tabs[i];
            int x = left + (i / rows) * (buttonWidth + MENU_COLUMN_GAP);
            int y = compact ? top + (i % rows) * step
                    : top + MENU_HEADER + i * step + (i >= groupStart ? MENU_GROUP_GAP + MENU_HEADER : 0);
            StyledButton button = new StyledButton(x, y, buttonWidth, buttonHeight, tab.title(), b -> switchTo(tab));
            if (!compact && i >= groupStart) button.alignRight();
            else if (!compact) button.alignLeft();
            button.active = mode != Mode.LOADING || tab.personal();
            slide.add(button);
            baseX.add(x);
            view.widgets.add(button);
        }
        int buttons = slide.size();

        StyledButton resetAll = new StyledButton(MARGIN, bottomRow(), BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.translatable(KEY + ".reset_all"), b -> confirmResetAll()).control();
        resetAll.active = canEdit();
        int linkY = bottomRow() + (BUTTON_HEIGHT - ConfigStyle.LINK_HEIGHT) / 2;
        LinkButton curseforge = new LinkButton(linkX, linkY, ConfigStyle.CURSEFORGE, Component.literal("CurseForge"), CURSEFORGE_URL);
        LinkButton modrinth = new LinkButton(linkX + ConfigStyle.LINK_WIDTH + LINK_GAP, linkY, ConfigStyle.MODRINTH,
                Component.literal("Modrinth"), MODRINTH_URL);
        for (AbstractWidget widget : List.of(resetAll, curseforge, modrinth)) {
            slide.add(widget);
            baseX.add(widget.getX());
            view.widgets.add(widget);
        }

        view.main = new MainLayout(unit, textScale, titleScale, titleY, status, statusBeside, statusY,
                configShown ? titleScale : 0, configX, configY, slide, baseX, buttons, bottomRight, headers);
        view.zones.add(new OverlayRect(0, 0, titleRight, headerBottom));
        view.zones.add(statusBeside ? new OverlayRect(statusLeft, statusY, width, statusBottom)
                : new OverlayRect(MARGIN, statusY, width - MARGIN, statusBottom));
        if (configShown) {
            view.zones.add(new OverlayRect(Math.round(configX), Math.round(configY + TITLE_GLYPH_TOP * titleTexel), width, height));
        }
        view.zones.add(new OverlayRect(left, top, left + columns * (buttonWidth + MENU_COLUMN_GAP), top + menuHeight));
        return view;
    }

    private ConfigView buildTab(ConfigTab tab) {
        ConfigView view = new ConfigView(tab);
        view.back = new StyledButton(saveX(tab) - BUTTON_GAP - BUTTON_WIDTH, bottomRow(),
                BUTTON_WIDTH, BUTTON_HEIGHT, CommonComponents.GUI_BACK, b -> switchTo(tab.parent())).control();
        view.widgets.add(view.back);
        if (tab.section() != null) {
            StyledButton reset = new StyledButton(MARGIN, bottomRow(), BUTTON_WIDTH, BUTTON_HEIGHT,
                    Component.translatable(KEY + ".reset"), b -> confirmReset(tab)).control();
            reset.active = editable(tab);
            view.widgets.add(reset);
        }
        ConfigView.Area area = new ConfigView.Area(MARGIN, MARGIN + font.lineHeight * TITLE_SCALE + LIST_GAP,
                width - MARGIN, bottomRow() - LIST_GAP);
        if (area.height() <= 0) return view;
        switch (tab) {
            case SLIDES -> slidesEditor.build(view, area, host);
            case ACHIEVEMENTS -> achievementsEditor.build(view, area, host);
            case WELL_RESTED -> wellRestedEditor.build(view, area, host);
            case EDITOR -> view.lists.add(editorMenu(area));
            default -> view.lists.add(options(view, tab, area));
        }
        return view;
    }

    private ScrollPage options(ConfigView view, ConfigTab tab, ConfigView.Area area) {
        boolean preview = tab == ConfigTab.OVERLAY && width >= OverlayPreview.MIN_SCREEN_WIDTH;
        int right = preview ? area.left() + area.width() / 2 : area.right();
        ScrollPage page = new ScrollPage(area.left(), area.top(), right + ScrollPage.GUTTER, area.bottom());
        ConfigOptions.fill(page, tab, draft.config, editable(tab), this::changed);
        if (preview) addPreview(view, page, right + PREVIEW_GAP, area);
        return page;
    }

    private void addPreview(ConfigView view, ScrollPage page, int left, ConfigView.Area area) {
        int columnWidth = area.right() - left;
        int column = Math.min(area.height(), page.fullHeight());
        int previewHeight = Math.min(columnWidth * 9 / 16, (column - GRID_GAP) / 2);
        if (previewHeight < 40) return;
        int previewWidth = Math.min(columnWidth, previewHeight * 16 / 9);
        int x = left + (columnWidth - previewWidth) / 2;
        int top = area.top() + Math.max(0, (column - previewHeight * 2 - GRID_GAP) / 2);
        MidnightThoughtsConfig.SleepOverlaySettings overlay = draft.config.getSleepOverlay();
        Reveal shown = new Reveal(() -> overlay.enableOverlay, PREVIEW_SLIDE_MS);
        List<FormattedCharSequence> hint = font.split(Component.translatable(KEY + ".preview.disabled"), previewWidth);
        int hintTop = top + previewHeight + GRID_GAP / 2 - hint.size() * font.lineHeight / 2;
        view.painters.add((graphics, mouseX, mouseY, alpha) -> {
            float visible = (float) shown.getAsDouble();
            slide(graphics, preview, overlay, x, top, previewWidth, previewHeight, visible, 0, alpha);
            slide(graphics, nightmarePreview, overlay, x, top + previewHeight + GRID_GAP, previewWidth, previewHeight,
                    visible, 1, alpha);
            for (int i = 0; i < hint.size(); i++) {
                FormattedCharSequence line = hint.get(i);
                ConfigStyle.text(graphics, font, line, x + (previewWidth - font.width(line)) / 2,
                        hintTop + i * font.lineHeight, alpha * (1.0f - visible) * ConfigStyle.QUIET);
            }
        });
    }

    private void slide(GuiGraphics graphics, OverlayPreview target, MidnightThoughtsConfig.SleepOverlaySettings overlay,
                       int x, int y, int w, int h, float visible, int index, float alpha) {
        float local = Math.max(0.0f, Math.min(1.0f, visible * (1.0f + PREVIEW_STAGGER) - PREVIEW_STAGGER * index));
        if (local <= 0.0f) return;
        graphics.pose().pushPose();
        graphics.pose().translate(Math.round((1.0f - local) * (width - x)), 0, 0);
        target.paint(graphics, overlay, x, y, w, h, alpha);
        graphics.pose().popPose();
    }

    private ScrollPage editorMenu(ConfigView.Area area) {
        ScrollPage page = new ScrollPage(area.left(), area.top(), area.right() + ScrollPage.GUTTER, area.bottom());
        for (int i = 0; i < EDITORS.length; i++) {
            ConfigTab editor = EDITORS[i];
            StyledButton open = new StyledButton(0, 0, PageKit.CONTROL_WIDTH, ConfigStyle.FIELD_HEIGHT,
                    Component.translatable(KEY + ".open"), b -> switchTo(editor));
            open.active = mode != Mode.LOADING;
            PageKit.option(page.block(PageKit.OPTION_HEIGHT), page.contentWidth(), editor.title(), editor.description(),
                    i < EDITORS.length - 1, open);
        }
        return page;
    }

    private void confirmReset(ConfigTab tab) {
        showDialog(new Dialog(KEY + ".reset_tab", List.of(
                new Choice(Component.translatable(KEY + ".reset"), () -> {
                    draft.config.resetSection(tab.section());
                    draft.touch();
                    closeDialog();
                    rebuildNow();
                    announce(Component.translatable(KEY + ".toast.reset_tab"));
                }),
                new Choice(CommonComponents.GUI_CANCEL, this::closeDialog))));
    }

    private void confirmResetAll() {
        showDialog(new Dialog(KEY + ".reset_all", List.of(
                new Choice(Component.translatable(KEY + ".reset"), () -> {
                    MidnightThoughtsConfig fresh = MidnightThoughtsConfig.defaults();
                    if (mode == Mode.EDIT && !Minecraft.getInstance().hasSingleplayerServer()) {
                        fresh.getUi().copyPersonal(draft.config.getUi());
                    }
                    draft.config = fresh;
                    draft.backup = true;
                    draft.touch();
                    closeDialog();
                    rebuildNow();
                    announce(Component.translatable(KEY + ".toast.reset_all"));
                }),
                new Choice(CommonComponents.GUI_CANCEL, this::closeDialog))));
    }

    private Component statusText() {
        String status = switch (mode) {
            case LOCAL -> "local";
            case LOADING -> "loading";
            case EDIT -> Minecraft.getInstance().hasSingleplayerServer() ? "singleplayer" : "operator";
            case READ_ONLY -> "readonly";
        };
        return Component.translatable(KEY + ".status." + status);
    }

    private boolean valid() {
        return problem == null;
    }

    private Problem findProblem() {
        if (!canEdit()) return null;
        if (!invalid.isEmpty()) {
            return new Problem(openTab == null ? ConfigTab.EDITOR : openTab,
                    Component.translatable(KEY + ".editor.error.values"));
        }
        Component achievement = AchievementsEditor.firstProblem(draft.achievements);
        if (achievement != null) return new Problem(ConfigTab.ACHIEVEMENTS, achievement);
        if (!WellRestedEditor.valid(draft.config)) {
            return new Problem(ConfigTab.WELL_RESTED, Component.translatable(KEY + ".editor.error.unknown_id"));
        }
        return null;
    }

    private boolean canLeave() {
        return problem == null || problem.tab() != openTab;
    }

    private void onChanged() {
        problem = findProblem();
        if (saveButton != null) saveButton.active = draft.touched() && !saving && valid();
        if (current != null && current.back != null) current.back.active = canLeave();
    }

    private static String serverPart(MidnightThoughtsConfig config) {
        MidnightThoughtsConfig copy = config.copy();
        copy.getUi().copyPersonal(new MidnightThoughtsConfig.UISettings());
        return copy.toJson();
    }

    private boolean personalDirty() {
        MidnightThoughtsConfig saved = draft.savedConfig();
        if (saved == null) return true;
        return !draft.config.getUi().samePersonal(saved.getUi());
    }

    private void savePersonal() {
        MidnightThoughtsConfig local = MidnightThoughtsConfig.getInstance().copy();
        local.getUi().copyPersonal(draft.config.getUi());
        MidnightThoughtsConfig.applyEdited(local);
    }

    private void save() {
        if (saving || !draft.touched() || !valid()) return;
        if (!draft.dirty()) {
            draft.markSaved();
            onChanged();
            return;
        }
        switch (mode) {
            case LOCAL -> saveLocal();
            case EDIT -> saveRemote(false);
            case LOADING, READ_ONLY -> {
                savePersonal();
                draft.markSaved();
            }
        }
        onChanged();
    }

    private void saveLocal() {
        EditorDraft.Snapshot snapshot = draft.snapshot();
        try {
            if (draft.slidesDirty()) UserContentInitializer.writeAll(draft.slides);
            if (draft.achievementsDirty()) AchievementLoader.save(draft.achievements);
        } catch (IOException exception) {
            closeAfterSave = false;
            showDialog(new Dialog(KEY + ".write_failed", List.of(new Choice(CommonComponents.GUI_OK, this::closeDialog))));
            return;
        }
        if (draft.configDirty() || draft.backup) {
            if (draft.backup) MidnightThoughtsConfig.backupCurrent();
            MidnightThoughtsConfig.applyEdited(draft.config);
        }
        draft.markSaved(snapshot);
    }

    private void saveRemote(boolean force) {
        boolean host = Minecraft.getInstance().hasSingleplayerServer();
        EditorDraft.Snapshot snapshot = draft.snapshot();
        if (!host && personalDirty()) savePersonal();
        MidnightThoughtsConfig saved = draft.savedConfig();
        boolean config = draft.backup || (host
                ? draft.configDirty()
                : saved == null || !serverPart(draft.config).equals(serverPart(saved)));
        if (!config && !draft.slidesDirty() && !draft.achievementsDirty()) {
            draft.markSaved(snapshot);
            return;
        }
        byte[] bytes = draft.changes(config).toJson().getBytes(StandardCharsets.UTF_8);
        int total = Math.max(1, (bytes.length + EditorUploadPacket.CHUNK_BYTES - 1) / EditorUploadPacket.CHUNK_BYTES);
        if (total > EditorUploadPacket.MAX_CHUNKS) {
            closeAfterSave = false;
            showDialog(new Dialog(KEY + ".too_large", List.of(new Choice(CommonComponents.GUI_OK, this::closeDialog))));
            return;
        }
        saving = true;
        pending = snapshot;
        int upload = ++uploads;
        for (int i = 0; i < total; i++) {
            int start = i * EditorUploadPacket.CHUNK_BYTES;
            byte[] chunk = Arrays.copyOfRange(bytes, start, Math.min(bytes.length, start + EditorUploadPacket.CHUNK_BYTES));
            MTClientNetwork.sendToServer(new EditorUploadPacket(upload, i, total, revision, force, chunk));
        }
        onChanged();
    }

    private void saveAndClose() {
        closeAfterSave = true;
        closeDialog();
        save();
        if (!saving && openDialog == null) close();
    }

    private void close() {
        Minecraft.getInstance().setScreen(parent);
    }

    private void showDialog(Dialog shown) {
        Dropdown.close();
        openDialog = shown;
        dialogLines = font.split(Component.translatable(shown.key() + ".message"), DIALOG_WIDTH - DIALOG_PADDING * 2);
        dialog.clear();
        int count = shown.choices().size();
        int rowY = dialogTop() + dialogHeight() - DIALOG_PADDING - BUTTON_HEIGHT;
        int buttonWidth = (DIALOG_WIDTH - DIALOG_PADDING * 2 - BUTTON_GAP * (count - 1)) / count;
        int x = (width - DIALOG_WIDTH) / 2 + DIALOG_PADDING;
        for (int i = 0; i < count; i++) {
            Choice choice = shown.choices().get(i);
            dialog.add(new StyledButton(x + i * (buttonWidth + BUTTON_GAP), rowY, buttonWidth, BUTTON_HEIGHT,
                    choice.label(), b -> choice.action().run()).control());
        }
        clearFocus();
        clearWidgets();
        dialog.forEach(this::addWidget);
    }

    private void closeDialog() {
        openDialog = null;
        dialog.clear();
        clearFocus();
        attach();
    }

    private int dialogHeight() {
        return DIALOG_PADDING * 3 + font.lineHeight * (2 + dialogLines.size()) + BUTTON_HEIGHT;
    }

    private boolean overDialog(double mouseX, double mouseY) {
        int x = (width - DIALOG_WIDTH) / 2;
        int y = dialogTop();
        return mouseX >= x && mouseX < x + DIALOG_WIDTH && mouseY >= y && mouseY < y + dialogHeight();
    }

    private int dialogTop() {
        return (height - dialogHeight()) / 2;
    }

    private boolean transitioning() {
        return previous != null && System.currentTimeMillis() - transitionStart < outMs + IN_MS;
    }

    @Override
    public void tick() {
        long now = System.currentTimeMillis();
        sky.tick(now);
        preview.tick(now);
        nightmarePreview.tick(now);
        GuiEventListener leaf = focusedLeaf();
        if (leaf instanceof EditBox box) box.tick();
        if (leaf instanceof MultiLineEditBox area) area.tick();
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics graphics) {
        sky.render(graphics, width, height, current.zones);
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean hidden = content.getAsDouble() <= 0.0;
        if (swapping && hidden) {
            swapping = false;
            rebuildNow();
        } else if (rebuildPending) {
            rebuildNow();
        }
        ConfigStyle.takeTooltip();
        renderBackground(graphics);
        boolean confirming = !dialog.isEmpty();
        long elapsed = System.currentTimeMillis() - transitionStart;
        if (previous != null && elapsed >= outMs + IN_MS) previous = null;
        ConfigView leaving = previous;
        boolean moving = leaving != null;
        int mx = moving || confirming ? -1 : mouseX;
        int my = moving || confirming ? -1 : mouseY;
        if (moving && elapsed < outMs) {
            renderView(graphics, leaving, 1.0f - Reveal.easeInOut(elapsed / (float) outMs), mx, my, partialTick);
        } else {
            float in = moving ? Reveal.easeInOut((elapsed - outMs) / (float) IN_MS) : 1.0f;
            renderView(graphics, current, in, mx, my, partialTick);
        }
        boolean error = problem != null && problem.tab() == openTab && openTab != null;
        if (error) renderError(graphics, problem, moving ? 0.0f : 1.0f);
        else if (toast != null && !moving) renderToast(graphics);
        if (!moving && !confirming) renderSuggestions(graphics, mouseX, mouseY);
        Dropdown<?> dropdown = Dropdown.open();
        if (dropdown != null && !moving && !confirming) dropdown.renderList(graphics, mouseX, mouseY, height);
        List<FormattedCharSequence> tooltip = ConfigStyle.takeTooltip();
        if (tooltip != null && !confirming && !moving) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 500);
            graphics.renderTooltip(font, tooltip, mouseX, mouseY);
            graphics.pose().popPose();
        }
        if (confirming) renderDialog(graphics, mouseX, mouseY, partialTick);
    }

    private void renderError(GuiGraphics graphics, Problem problem, float alpha) {
        if (alpha <= 0.01f) return;
        note(graphics, errorFit, problem.message(), ConfigStyle.ERROR, MARGIN + BUTTON_WIDTH + GRID_GAP,
                saveX(openTab) - BUTTON_GAP - BUTTON_WIDTH - GRID_GAP, alpha);
    }

    private void renderToast(GuiGraphics graphics) {
        float elapsed = Util.getMillis() - toastStart;
        if (elapsed >= TOAST_IN_MS + TOAST_HOLD_MS + TOAST_OUT_MS) {
            toast = null;
            return;
        }
        float alpha = elapsed < TOAST_IN_MS ? elapsed / TOAST_IN_MS
                : Math.min(1.0f, 1.0f - (elapsed - TOAST_IN_MS - TOAST_HOLD_MS) / TOAST_OUT_MS);
        if (openTab != null) {
            note(graphics, toastFit, toast, ConfigStyle.TOAST, MARGIN + BUTTON_WIDTH + GRID_GAP,
                    saveX(openTab) - BUTTON_GAP - BUTTON_WIDTH - GRID_GAP, alpha);
        } else if (current.main != null) {
            MainLayout layout = current.main;
            int to = layout.configScale() > 0 ? Math.round(layout.configX()) - GRID_GAP : width - MARGIN;
            note(graphics, toastFit, toast, ConfigStyle.TOAST, layout.bottomRight() + GRID_GAP, to, alpha);
        }
    }

    private void note(GuiGraphics graphics, ConfigStyle.Fit fit, Component message, ResourceLocation texture,
                      int from, int to, float alpha) {
        if (to - from < ERROR_MIN_WIDTH) return;
        fit.update(font, message, to - from - ERROR_PADDING * 2);
        int boxWidth = fit.width() + ERROR_PADDING * 2;
        int x = to - boxWidth;
        int y = bottomRow();
        ConfigStyle.panel(graphics, texture, x, y, boxWidth, BUTTON_HEIGHT, alpha);
        ConfigStyle.text(graphics, font, fit.text(), x + ERROR_PADDING, y + (BUTTON_HEIGHT - font.lineHeight) / 2 + 1,
                ConfigStyle.TEXT, alpha);
    }

    private void renderView(GuiGraphics graphics, ConfigView view, float alpha, int mouseX, int mouseY,
                            float partialTick) {
        if (alpha <= 0.01f) return;
        if (view.tab == null) {
            renderMain(graphics, view.main, alpha);
        } else {
            graphics.fill(0, MARGIN - 3, MARGIN - TITLE_BAR_WIDTH, MARGIN + font.lineHeight * TITLE_SCALE - 1,
                    ConfigStyle.argb(ConfigStyle.TITLE_BAR, alpha));
            renderLarge(graphics, view.tab.title().getString(), alpha);
        }
        for (ConfigView.Painter painter : view.painters) painter.paint(graphics, mouseX, mouseY, alpha);
        for (Pane list : view.lists) {
            list.setAlpha(alpha);
            list.render(graphics, mouseX, mouseY, partialTick);
        }
        for (AbstractWidget widget : view.widgets) {
            widget.setAlpha(alpha);
            widget.render(graphics, mouseX, mouseY, partialTick);
        }
        int shift = view.tab == null ? mainShift(view.main, alpha) : 0;
        saveButton.setX(saveX(view.tab) + shift);
        doneButton.setX(doneX(view.tab) + shift);
        saveButton.setAlpha(alpha);
        doneButton.setAlpha(alpha);
        saveButton.render(graphics, mouseX, mouseY, partialTick);
        doneButton.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderMain(GuiGraphics graphics, MainLayout layout, float alpha) {
        float unit = layout.unit();
        float shown = ease(alpha);
        float lift = (1.0f - shown) * MAIN_LIFT * unit;

        graphics.pose().pushPose();
        graphics.pose().translate(0, -lift, 0);
        ConfigStyle.pixelArt(graphics, ConfigStyle.MENU_TITLE, MARGIN, layout.titleY(),
                ConfigStyle.MENU_TITLE_WIDTH, ConfigStyle.MENU_TEXT_HEIGHT, layout.titleScale(), alpha);
        graphics.pose().popPose();

        int y = layout.statusY();
        for (FormattedCharSequence line : layout.status()) {
            int lineWidth = font.width(line) * layout.textScale();
            int lineX = layout.statusBeside() ? width - MARGIN - lineWidth : MARGIN;
            graphics.pose().pushPose();
            graphics.pose().translate(lineX, y - lift, 0);
            graphics.pose().scale(layout.textScale(), layout.textScale(), 1.0f);
            ConfigStyle.text(graphics, font, line, 0, 0, alpha * 0.8f);
            graphics.pose().popPose();
            y += font.lineHeight * layout.textScale();
        }

        if (layout.configScale() > 0.0f) {
            float drop = (1.0f - shown) * (height - layout.configY());
            ConfigStyle.pixelArt(graphics, ConfigStyle.MENU_CONFIG, layout.configX(), layout.configY() + drop,
                    ConfigStyle.MENU_CONFIG_WIDTH, ConfigStyle.MENU_TEXT_HEIGHT, layout.configScale(), alpha);
        }

        List<AbstractWidget> slide = layout.slide();
        int count = layout.buttons();
        for (MenuHeader header : layout.headers()) {
            float local = Math.max(0.0f, Math.min(1.0f, alpha * (1.0f + MENU_STAGGER * count) - MENU_STAGGER * header.order()));
            int shift = -Math.round((1.0f - ease(local)) * (header.width() + header.x() + MARGIN));
            renderMenuHeader(graphics, header, header.x() + shift, alpha);
        }
        for (int i = 0; i < slide.size(); i++) {
            AbstractWidget widget = slide.get(i);
            int order = Math.min(i, count);
            float local = Math.max(0.0f, Math.min(1.0f, alpha * (1.0f + MENU_STAGGER * count) - MENU_STAGGER * order));
            int away = widget.getWidth() + layout.baseX().get(i) + MARGIN;
            widget.setX(layout.baseX().get(i) - Math.round((1.0f - ease(local)) * away));
        }
    }

    private void renderMenuHeader(GuiGraphics graphics, MenuHeader header, int x, float alpha) {
        String text = header.text().getString().toUpperCase(Locale.ROOT);
        int textWidth = font.width(text);
        int textY = header.y() + (MENU_HEADER - font.lineHeight) / 2;
        int lineY = textY + font.lineHeight / 2 - 1;
        int line = ConfigStyle.argb(ConfigStyle.TEXT, alpha * MENU_HEADER_LINE);
        int textX = header.right() ? x + header.width() - StyledButton.TEXT_PADDING - textWidth : x + StyledButton.TEXT_PADDING;
        if (header.right()) graphics.fill(x, lineY, textX - MENU_HEADER_GAP, lineY + 2, line);
        else graphics.fill(textX + textWidth + MENU_HEADER_GAP, lineY, x + header.width(), lineY + 2, line);
        ConfigStyle.text(graphics, font, text, textX, textY, ConfigStyle.TEXT, alpha);
    }

    private int mainShift(MainLayout layout, float alpha) {
        int count = layout.buttons();
        float local = Math.max(0.0f, Math.min(1.0f, alpha * (1.0f + MENU_STAGGER * count) - MENU_STAGGER * count));
        return -Math.round((1.0f - ease(local)) * (layout.bottomRight() + MARGIN));
    }

    private static float ease(float t) {
        return 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
    }

    private void renderLarge(GuiGraphics graphics, String text, float alpha) {
        graphics.pose().pushPose();
        graphics.pose().translate(MARGIN, MARGIN, 0);
        graphics.pose().scale(TITLE_SCALE, TITLE_SCALE, 1.0f);
        float wave = waving ? (Util.getMillis() - waveStart) / WAVE_MS : 1.0f;
        if (wave >= 1.0f) {
            waving = false;
            ConfigStyle.text(graphics, font, text, 0, 0, ConfigStyle.TEXT, alpha);
        } else {
            float front = -WAVE_SPREAD + (font.width(text) + WAVE_SPREAD * 2) * Reveal.easeInOut(wave);
            int x = 0;
            for (int i = 0; i < text.length(); ) {
                int point = text.codePointAt(i);
                String glyph = new String(Character.toChars(point));
                int glyphWidth = font.width(glyph);
                float near = Math.max(0.0f, 1.0f - Math.abs(x + glyphWidth / 2.0f - front) / WAVE_SPREAD);
                ConfigStyle.text(graphics, font, glyph, x, 0, ConfigStyle.waveColor(near), alpha);
                x += glyphWidth;
                i += Character.charCount(point);
            }
        }
        graphics.pose().popPose();
    }

    private IdField suggesting() {
        IdField field = IdField.active();
        return field != null && field == focusedLeaf() && field.editable() ? field : null;
    }

    private Suggestions suggestions() {
        IdField field = suggesting();
        if (field == null) return null;
        List<String> found = field.suggestions();
        if (found.isEmpty()) return null;
        if (suggestions == null || suggestions.field() != field || suggestions.found() != found) {
            int menuWidth = field.getWidth();
            for (String id : found) {
                menuWidth = Math.max(menuWidth, Math.max(font.width(field.name(id)), font.width(id)) + SUGGESTION_PADDING * 2);
            }
            menuWidth = Math.min(menuWidth, width - MARGIN * 2);
            int textWidth = menuWidth - SUGGESTION_PADDING * 2;
            List<String> names = new ArrayList<>();
            List<String> ids = new ArrayList<>();
            for (String id : found) {
                names.add(RenderUtils.truncateWithEllipsis(font, field.name(id), textWidth));
                ids.add(RenderUtils.truncateWithEllipsis(font, id, textWidth));
            }
            suggestions = new Suggestions(field, found, menuWidth, names, ids);
        }
        return suggestions;
    }

    private Menu suggestionMenu(Suggestions shown) {
        IdField field = shown.field();
        int menuHeight = Math.min(shown.found().size(), SUGGESTION_ROWS) * SUGGESTION_HEIGHT + 4;
        int x = Math.max(MARGIN, Math.min(field.getX(), width - MARGIN - shown.width()));
        int below = field.getY() + field.getHeight() + 2;
        int y = below + menuHeight <= height - MARGIN ? below : field.getY() - 2 - menuHeight;
        return new Menu(x, y, shown.width(), menuHeight);
    }

    private void renderSuggestions(GuiGraphics graphics, int mouseX, int mouseY) {
        Suggestions shown = suggestions();
        if (shown == null) return;
        Menu menu = suggestionMenu(shown);
        int total = shown.found().size();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        ConfigStyle.panel(graphics, ConfigStyle.MODAL, menu.x(), menu.y(), menu.width(), menu.height(), 1.0f);
        int rows = Math.min(total, SUGGESTION_ROWS);
        int first = shown.field().scroll(total, rows);
        for (int row = 0; row < rows; row++) {
            int i = first + row;
            int top = menu.y() + 2 + row * SUGGESTION_HEIGHT;
            boolean over = mouseX >= menu.x() && mouseX < menu.x() + menu.width() && mouseY >= top && mouseY < top + SUGGESTION_HEIGHT;
            if (over) {
                graphics.fill(menu.x() + 2, top, menu.x() + menu.width() - 2, top + SUGGESTION_HEIGHT,
                        ConfigStyle.argb(ConfigStyle.TEXT, 0.12f));
            }
            ConfigStyle.text(graphics, font, shown.names().get(i), menu.x() + SUGGESTION_PADDING, top + 2, ConfigStyle.TEXT, 1.0f);
            ConfigStyle.text(graphics, font, shown.ids().get(i), menu.x() + SUGGESTION_PADDING, top + 2 + font.lineHeight + 1,
                    ConfigStyle.TEXT_ACCENT, 0.8f);
        }
        if (total > rows) {
            int track = menu.height() - 4;
            int thumb = Math.max(8, track * rows / total);
            int thumbY = menu.y() + 2 + (track - thumb) * first / (total - rows);
            graphics.fill(menu.x() + menu.width() - 4, thumbY, menu.x() + menu.width() - 2, thumbY + thumb,
                    ConfigStyle.argb(ConfigStyle.TEXT, 0.5f));
        }
        graphics.pose().popPose();
    }

    private boolean clickSuggestion(double mouseX, double mouseY) {
        Suggestions shown = suggestions();
        if (shown == null) return false;
        Menu menu = suggestionMenu(shown);
        int top = menu.y() + 2;
        int total = shown.found().size();
        int rows = Math.min(total, SUGGESTION_ROWS);
        if (mouseX < menu.x() || mouseX >= menu.x() + menu.width() || mouseY < top || mouseY >= top + rows * SUGGESTION_HEIGHT) {
            return false;
        }
        IdField field = shown.field();
        field.accept(shown.found().get(field.scroll(total, rows) + (int) ((mouseY - top) / SUGGESTION_HEIGHT)));
        return true;
    }

    private boolean scrollSuggestions(double mouseX, double mouseY, double delta) {
        Suggestions shown = suggestions();
        if (shown == null) return false;
        Menu menu = suggestionMenu(shown);
        if (mouseX < menu.x() || mouseX >= menu.x() + menu.width() || mouseY < menu.y() || mouseY >= menu.y() + menu.height()) {
            return false;
        }
        shown.field().scrollBy(-(int) Math.signum(delta));
        return true;
    }

    private void renderDialog(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, ConfigStyle.argb(ConfigStyle.DIM, DIALOG_DIM));
        int x = (width - DIALOG_WIDTH) / 2;
        int y = dialogTop();
        ConfigStyle.panel(graphics, ConfigStyle.MODAL, x, y, DIALOG_WIDTH, dialogHeight(), 1.0f);
        int textY = y + DIALOG_PADDING;
        ConfigStyle.text(graphics, font, Component.translatable(openDialog.key()).getString(),
                x + DIALOG_PADDING, textY, ConfigStyle.TEXT, 1.0f);
        textY += font.lineHeight * 2;
        for (FormattedCharSequence line : dialogLines) {
            ConfigStyle.text(graphics, font, line, x + DIALOG_PADDING, textY, ConfigStyle.QUIET);
            textY += font.lineHeight;
        }
        for (AbstractWidget widget : dialog) widget.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (transitioning()) return true;
        if (openDialog != null && !overDialog(mouseX, mouseY)) {
            closeDialog();
            return true;
        }
        Dropdown<?> dropdown = Dropdown.open();
        if (dropdown != null && openDialog == null) {
            if (button == 0 && dropdown.clickList(mouseX, mouseY, height)) return true;
            if (!dropdown.isMouseOver(mouseX, mouseY)) {
                Dropdown.close();
                return true;
            }
        }
        if (openDialog == null && button == 0 && clickSuggestion(mouseX, mouseY)) return true;
        GuiEventListener before = focusedLeaf();
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (!handled) clearFocus();
        else if (before != null && before != focusedLeaf()) before.setFocused(false);
        return handled;
    }

    private GuiEventListener focusedLeaf() {
        GuiEventListener focused = getFocused();
        while (focused instanceof ContainerEventHandler container && container.getFocused() != null) {
            focused = container.getFocused();
        }
        return focused;
    }

    private void clearFocus() {
        GuiEventListener focused = getFocused();
        while (focused instanceof ContainerEventHandler container && container.getFocused() != null) {
            GuiEventListener inner = container.getFocused();
            container.setFocused(null);
            focused = inner;
        }
        if (focused != null) focused.setFocused(false);
        setFocused(null);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        Dropdown<?> dropdown = Dropdown.open();
        if (dropdown != null && openDialog == null && dropdown.scrollList(mouseX, mouseY, delta, height)) return true;
        if (openDialog == null && scrollSuggestions(mouseX, mouseY, delta)) return true;
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        for (Pane list : current.lists) list.release(button);
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        GuiEventListener leaf = focusedLeaf();
        boolean typing = leaf instanceof EditBox || leaf instanceof MultiLineEditBox;
        if (typing && (keyCode == InputConstants.KEY_ESCAPE
                || keyCode == InputConstants.KEY_RETURN && leaf instanceof EditBox)) {
            clearFocus();
            return true;
        }
        if (keyCode == InputConstants.KEY_ESCAPE) {
            if (Dropdown.open() != null) Dropdown.close();
            else if (openDialog != null) closeDialog();
            else if (openTab != null && canLeave()) switchTo(openTab.parent());
            else onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        if (!draft.touched() || !draft.dirty()) {
            close();
            return;
        }
        List<Choice> choices = new ArrayList<>();
        if (valid()) choices.add(new Choice(Component.translatable(KEY + ".save"), this::saveAndClose));
        choices.add(new Choice(Component.translatable(KEY + ".discard"), this::close));
        choices.add(new Choice(CommonComponents.GUI_CANCEL, this::closeDialog));
        showDialog(new Dialog(KEY + ".unsaved", choices));
    }

    private enum Mode { LOCAL, LOADING, EDIT, READ_ONLY }

    record MainLayout(float unit, int textScale, float titleScale, float titleY,
                      List<FormattedCharSequence> status, boolean statusBeside, int statusY, float configScale, float configX, float configY,
                      List<AbstractWidget> slide, List<Integer> baseX, int buttons, int bottomRight,
                      List<MenuHeader> headers) {}

    record MenuHeader(Component text, int x, int y, int width, boolean right, int order) {}

    private record Choice(Component label, Runnable action) {}

    private record Problem(ConfigTab tab, Component message) {}

    private record Menu(int x, int y, int width, int height) {}

    private record Suggestions(IdField field, List<String> found, int width, List<String> names, List<String> ids) {}

    private record Dialog(String key, List<Choice> choices) {}
}
