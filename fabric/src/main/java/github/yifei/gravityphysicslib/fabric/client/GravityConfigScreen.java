package github.yifei.gravityphysicslib.fabric.client;

import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

/**
 * Client-side editor for the common gravity configuration.
 *
 * <p>The layout is a compact, fully custom-drawn settings sheet: category tabs at
 * the top, clickable rows with pill switches instead of check boxes, and themed
 * sliders grouped by what they affect. It is designed to fit the small logical
 * resolutions (around 427x240) ModMenu screens often receive.</p>
 */
public final class GravityConfigScreen extends Screen {
    private static final int TAB_ATTITUDE = 0;
    private static final int TAB_MOBS = 1;
    private static final int TAB_TUNING = 2;

    private enum ResetOverlay {
        NONE,
        CONFIRM,
        SUMMARY
    }

    private static final int TAB_COUNT = 3;
    private static final int MAX_CONTENT_WIDTH = 420;
    private static final int ROW_HEIGHT = 22;
    private static final int ROW_GAP = 2;
    // Keep the tuning sliders above the transient notice area (top at height - 47
    // for a single line) even at the compact 427 x 240 layout.
    private static final int SLIDER_HEIGHT = 27;
    private static final int SLIDER_GAP = 2;
    private static final long NOTICE_DURATION_MS = 4500L;
    private static final int NOTICE_ACCENT_INFO = 0xFF2DD4BF;
    private static final int NOTICE_TEXT_INFO = 0xFFCCFBF1;
    private static final int NOTICE_ACCENT_NOTICE = 0xFFF59E0B;
    private static final int NOTICE_TEXT_NOTICE = 0xFFFFE08A;

    private static final String TAB_KEYS[] = {
            "gravityphysicslib.config.tab.attitude",
            "gravityphysicslib.config.tab.mobs",
            "gravityphysicslib.config.tab.tuning"
    };

    private final Screen parent;
    private final GravityConfig.Data data;
    private int activeTab;
    private int warningY;
    private int warningHeight;
    private Component notice;
    private int noticeAccentColor = NOTICE_ACCENT_INFO;
    private int noticeTextColor = NOTICE_TEXT_INFO;
    private long noticeExpiresAt;
    private ResetOverlay resetOverlay = ResetOverlay.NONE;
    private List<Component> resetSummaryItems = List.of();

    private int contentX() {
        return Math.max(8, (this.width - this.contentWidth()) / 2);
    }

    private int contentWidth() {
        return Math.min(MAX_CONTENT_WIDTH, Math.max(120, this.width - 24));
    }

    public GravityConfigScreen(Screen parent) {
        super(Component.translatable("gravityphysicslib.config.title"));
        this.parent = parent;
        this.data = GravityConfig.copyData();
    }

    private void selectTab(int tab) {
        if (this.activeTab == tab) {
            return;
        }
        this.activeTab = tab;
        this.notice = null;
        this.rebuildWidgets();
    }

    @Override
    protected void init() {
        int x = this.contentX();
        int width = this.contentWidth();
        if (this.resetOverlay != ResetOverlay.NONE) {
            this.warningY = 0;
            this.warningHeight = 0;
            int buttonY = this.height - 26;
            if (this.resetOverlay == ResetOverlay.CONFIRM) {
                int gap = 8;
                int buttonWidth = Math.min(180, Math.max(40, (width - gap) / 2));
                int left = (this.width - (buttonWidth * 2 + gap)) / 2;
                this.addRenderableWidget(Button.builder(
                                Component.translatable(
                                        "gravityphysicslib.config.reset.confirm.action"),
                                button -> this.confirmResetDefaults())
                        .bounds(left, buttonY, buttonWidth, 20)
                        .build());
                this.addRenderableWidget(Button.builder(
                                Component.translatable("gravityphysicslib.config.cancel"),
                                button -> this.dismissResetOverlay())
                        .bounds(left + buttonWidth + gap, buttonY, buttonWidth, 20)
                        .build());
                return;
            }
            int backWidth = Math.min(180, Math.max(80, width / 2));
            this.addRenderableWidget(Button.builder(
                            Component.translatable("gravityphysicslib.config.reset.back"),
                            button -> this.dismissResetOverlay())
                    .bounds((this.width - backWidth) / 2, buttonY, backWidth, 20)
                    .build());
            return;
        }

        int tabY = 24;
        int tabHeight = 22;
        int tabGap = 4;
        int tabWidth = Math.max(40, (width - tabGap * (TAB_COUNT - 1)) / TAB_COUNT);
        for (int i = 0; i < TAB_COUNT; i++) {
            final int tab = i;
            this.addRenderableWidget(new TabButton(
                    x + i * (tabWidth + tabGap), tabY, tabWidth, tabHeight,
                    TAB_KEYS[i], this.font, i == this.activeTab,
                    () -> this.selectTab(tab)));
        }

        this.warningY = 0;
        this.warningHeight = 0;
        int y = tabY + tabHeight + 7;

        if (this.activeTab == TAB_ATTITUDE) {
            y = this.addToggle(x, y, width, "gravityphysicslib.config.tumbling",
                    this.data.zeroGravityTumbling,
                    value -> this.data.zeroGravityTumbling = value);
            y = this.addToggle(x, y, width, "gravityphysicslib.config.camera_roll",
                    this.data.zeroGravityCameraRoll,
                    value -> this.data.zeroGravityCameraRoll = value);
            y = this.addToggle(x, y, width, "gravityphysicslib.config.elytra_roll",
                    this.data.elytraRollEnabled,
                    value -> this.data.elytraRollEnabled = value);
            y = this.addToggle(x, y, width, "gravityphysicslib.config.self_stabilize",
                    this.data.zeroGravityPlayerSelfStabilize,
                    value -> this.data.zeroGravityPlayerSelfStabilize = value);
            y = this.addToggle(x, y, width, "gravityphysicslib.config.unlimited_look",
                    this.data.zeroGravityUnlimitedLook,
                    value -> this.data.zeroGravityUnlimitedLook = value);

            Component warning = Component.translatable(
                    "gravityphysicslib.config.camera_roll_warning");
            int warningLines = Math.max(1,
                    this.font.split(warning, width - 26).size());
            this.warningY = y + 2;
            this.warningHeight = warningLines * 9 + 8;
        } else if (this.activeTab == TAB_MOBS) {
            y = this.addToggle(x, y, width, "gravityphysicslib.config.mob_wander",
                    this.data.zeroGravityMobWander,
                    value -> this.data.zeroGravityMobWander = value);
            y = this.addToggle(x, y, width, "gravityphysicslib.config.mob_aggro",
                    this.data.zeroGravityMobAggro,
                    value -> this.data.zeroGravityMobAggro = value);
            y = this.addToggle(x, y, width, "gravityphysicslib.config.mob_pathfinding",
                    this.data.zeroGravityMobPathfinding,
                    value -> this.data.zeroGravityMobPathfinding = value);

            y += 3;
            this.addRenderableWidget(new ValueSlider(x, y, width, SLIDER_HEIGHT,
                    this.font, "gravityphysicslib.config.aggro_range",
                    this.data.zeroGravityMobAggroRange, 4.0, 64.0, "%.0f",
                    value -> this.data.zeroGravityMobAggroRange = value,
                    this::showInfoNotice));
        } else {
            y = this.addToggle(x, y, width, "gravityphysicslib.config.chunk_skip",
                    this.data.chunkSkipEnabled,
                    value -> this.data.chunkSkipEnabled = value);
            this.addRenderableWidget(new ValueSlider(x, y, width, SLIDER_HEIGHT,
                    this.font, "gravityphysicslib.config.thrust",
                    this.data.zeroGravityThrust, 0.0, 1.0, "%.2f",
                    value -> this.data.zeroGravityThrust = value,
                    this::showInfoNotice));
            y += SLIDER_HEIGHT + SLIDER_GAP;
            this.addRenderableWidget(new ValueSlider(x, y, width, SLIDER_HEIGHT,
                    this.font, "gravityphysicslib.config.lift",
                    this.data.zeroGravityLift, 0.0, 1.0, "%.2f",
                    value -> this.data.zeroGravityLift = value,
                    this::showInfoNotice));
            y += SLIDER_HEIGHT + SLIDER_GAP;
            this.addRenderableWidget(new ValueSlider(x, y, width, SLIDER_HEIGHT,
                    this.font, "gravityphysicslib.config.spin_damping",
                    this.data.zeroGravitySpinDamping, 0.5, 1.0, "%.3f",
                    value -> this.data.zeroGravitySpinDamping = value,
                    this::showInfoNotice));
            y += SLIDER_HEIGHT + SLIDER_GAP;
            this.addRenderableWidget(new ValueSlider(x, y, width, SLIDER_HEIGHT,
                    this.font, "gravityphysicslib.config.spin_max_speed",
                    this.data.zeroGravitySpinMaxSpeed, 0.5, 10.0, "%.1f",
                    value -> this.data.zeroGravitySpinMaxSpeed = value,
                    this::showInfoNotice));
        }

        int buttonY = this.height - 26;
        int buttonGap = 4;
        int buttonWidth = Math.max(40, (width - buttonGap * 2) / 3);
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gravityphysicslib.config.reset"),
                        button -> this.requestResetDefaults())
                .bounds(x, buttonY, buttonWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gravityphysicslib.config.save"),
                        button -> this.save())
                .bounds(x + buttonWidth + buttonGap, buttonY, buttonWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gravityphysicslib.config.cancel"),
                        button -> this.onClose())
                .bounds(x + (buttonWidth + buttonGap) * 2, buttonY,
                        width - (buttonWidth + buttonGap) * 2, 20)
                .build());
    }

    private int addToggle(int x, int y, int width, String labelKey, boolean initial,
                          Consumer<Boolean> setter) {
        this.addRenderableWidget(new ToggleRow(x, y, width, ROW_HEIGHT,
                this.font, labelKey, initial, setter, this::showInfoNotice));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (this.resetOverlay != ResetOverlay.NONE) {
            graphics.fill(0, 0, this.width, this.height - 28, 0xE60A1322);
            if (this.resetOverlay == ResetOverlay.CONFIRM) {
                this.renderResetConfirmation(graphics);
            } else {
                this.renderResetSummary(graphics);
            }
            return;
        }
        graphics.centeredText(this.font, this.title, this.width / 2, 10, 0xFFF8FAFC);

        if (this.activeTab == TAB_ATTITUDE && this.data.zeroGravityCameraRoll
                && this.warningHeight > 0) {
            int x = this.contentX();
            int width = this.contentWidth();
            fillRounded(graphics, x, this.warningY, width, this.warningHeight,
                    5, 0xFF8A6320);
            fillRounded(graphics, x + 1, this.warningY + 1, width - 2,
                    this.warningHeight - 2, 4, 0xE6332818);
            fillRounded(graphics, x + 6, this.warningY + 5, 3,
                    this.warningHeight - 10, 1, 0xFFFFB74D);
            graphics.textWithWordWrap(this.font,
                    Component.translatable("gravityphysicslib.config.camera_roll_warning"),
                    x + 14, this.warningY + 4, width - 26, 0xFFFFD58A);
        }

        graphics.centeredText(this.font,
                Component.translatable("gravityphysicslib.config.hint"),
                this.width / 2, this.height - 38, 0xFF94A3B8);
        if (this.notice != null && System.currentTimeMillis() < this.noticeExpiresAt) {
            this.renderNotice(graphics, this.notice);
        }
    }

    private void showInfoNotice(Component message) {
        this.showNotice(message, NOTICE_ACCENT_INFO, NOTICE_TEXT_INFO);
    }

    private void showNotice(Component message, int accentColor, int textColor) {
        this.notice = message;
        this.noticeAccentColor = accentColor;
        this.noticeTextColor = textColor;
        this.noticeExpiresAt = System.currentTimeMillis() + NOTICE_DURATION_MS;
    }

    /** Draws a short-lived toast above the bottom buttons so feedback never hides controls. */
    private void renderNotice(GuiGraphicsExtractor graphics, Component message) {
        int x = this.contentX();
        int width = this.contentWidth();
        int maxTextWidth = width - 16;
        int lineCount = Math.max(1, this.font.split(message, maxTextWidth).size());
        int cardHeight = lineCount * 9 + 8;
        int top = this.height - 30 - cardHeight;
        fillRounded(graphics, x, top, width, cardHeight, 5, this.noticeAccentColor);
        fillRounded(graphics, x + 1, top + 1, width - 2, cardHeight - 2, 4, 0xF2132236);
        graphics.textWithWordWrap(this.font, message, x + 8, top + 4,
                maxTextWidth, this.noticeTextColor);
    }

    private void requestResetDefaults() {
        this.clearNotice();
        this.resetSummaryItems = List.of();
        this.resetOverlay = ResetOverlay.CONFIRM;
        this.rebuildWidgets();
    }

    private void confirmResetDefaults() {
        List<String> changed = GravityConfig.resetUiOptionsToDefaults(this.data);
        this.clearNotice();
        if (changed.isEmpty()) {
            this.resetOverlay = ResetOverlay.NONE;
            this.resetSummaryItems = List.of();
            this.rebuildWidgets();
            this.showNotice(Component.translatable(
                            "gravityphysicslib.config.notice.defaults_already"),
                    NOTICE_ACCENT_NOTICE, NOTICE_TEXT_NOTICE);
            return;
        }
        List<Component> items = new ArrayList<>(changed.size());
        for (String key : changed) {
            items.add(Component.translatable("gravityphysicslib.config." + key));
        }
        this.resetSummaryItems = List.copyOf(items);
        this.resetOverlay = ResetOverlay.SUMMARY;
        this.rebuildWidgets();
    }

    private void dismissResetOverlay() {
        this.resetOverlay = ResetOverlay.NONE;
        this.resetSummaryItems = List.of();
        this.rebuildWidgets();
    }

    private void clearNotice() {
        this.notice = null;
        this.noticeExpiresAt = 0L;
    }

    /**
     * Asks before touching the draft, so a stray click cannot discard edits.
     * The result is still only a draft until the player explicitly saves.
     */
    private void renderResetConfirmation(GuiGraphicsExtractor graphics) {
        int x = this.contentX();
        int width = this.contentWidth();
        int innerWidth = width - 20;
        Component heading = Component.translatable(
                "gravityphysicslib.config.reset.confirm.title");
        Component message = Component.translatable(
                "gravityphysicslib.config.reset.confirm.message");
        Component detail = Component.translatable(
                "gravityphysicslib.config.reset.confirm.detail");
        int messageLines = Math.max(1, this.font.split(message, innerWidth).size());
        int detailLines = Math.max(1, this.font.split(detail, innerWidth).size());
        int cardHeight = 10 + 9 + 5 + messageLines * 9 + 6 + detailLines * 9 + 10;
        int buttonY = this.height - 26;
        int availableTop = 6;
        int availableBottom = buttonY - 4;
        int top = availableTop + Math.max(0,
                (availableBottom - availableTop - cardHeight) / 2);

        fillRounded(graphics, x, top, width, cardHeight, 6, 0xFFF59E0B);
        fillRounded(graphics, x + 1, top + 1, width - 2, cardHeight - 2, 5, 0xFF241B10);

        int y = top + 10;
        graphics.text(this.font, heading, x + (width - this.font.width(heading)) / 2, y,
                0xFFFFD58A, true);
        y += 9 + 5;
        graphics.textWithWordWrap(this.font, message, x + 10, y, innerWidth, 0xFFFDE68A);
        y += messageLines * 9 + 6;
        graphics.textWithWordWrap(this.font, detail, x + 10, y, innerWidth, 0xFFCBD5E1);
    }

    /**
     * Lists every setting that was reset. The list is deliberately explicit so
     * players always know which options changed, even when a whole tab is reset.
     */
    private void renderResetSummary(GuiGraphicsExtractor graphics) {
        int x = this.contentX();
        int width = this.contentWidth();
        int innerWidth = width - 20;
        int itemWidth = innerWidth - 10;
        Component heading = Component.translatable("gravityphysicslib.config.reset.title");
        Component intro = Component.translatable("gravityphysicslib.config.reset.intro",
                this.resetSummaryItems.size());
        int introLines = Math.max(1, this.font.split(intro, innerWidth).size());
        int itemsHeight = 0;
        for (Component item : this.resetSummaryItems) {
            itemsHeight += Math.max(1, this.font.split(item, itemWidth).size()) * 9 + 3;
        }
        int cardHeight = 10 + 9 + 5 + introLines * 9 + 5 + itemsHeight + 4;
        int buttonY = this.height - 26;
        int availableTop = 6;
        int availableBottom = buttonY - 4;
        int top = availableTop + Math.max(0,
                (availableBottom - availableTop - cardHeight) / 2);

        fillRounded(graphics, x, top, width, cardHeight, 6, 0xFF2DD4BF);
        fillRounded(graphics, x + 1, top + 1, width - 2, cardHeight - 2, 5, 0xFF102033);

        int y = top + 10;
        graphics.text(this.font, heading, x + (width - this.font.width(heading)) / 2, y,
                0xFF5EEAD4, true);
        y += 9 + 5;
        graphics.textWithWordWrap(this.font, intro, x + 10, y, innerWidth, 0xFFCBD5E1);
        y += introLines * 9 + 5;
        for (Component item : this.resetSummaryItems) {
            graphics.text(this.font, "•", x + 10, y, 0xFF38BDF8, true);
            graphics.textWithWordWrap(this.font, item, x + 20, y, itemWidth, 0xFFF1F5F9);
            y += Math.max(1, this.font.split(item, itemWidth).size()) * 9 + 3;
        }
    }

    private void save() {
        GravityConfig.applyData(this.data);
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            server.execute(() -> GravityManager.INSTANCE.reloadConfig(server));
        }
        Minecraft.getInstance().setScreenAndShow(this.parent);
    }

    @Override
    public void onClose() {
        if (this.resetOverlay != ResetOverlay.NONE) {
            this.dismissResetOverlay();
            return;
        }
        Minecraft.getInstance().setScreenAndShow(this.parent);
    }

    /** Rounded rectangle assembled from horizontal spans; keeps the GUI pixel-crisp. */
    private static void fillRounded(GuiGraphicsExtractor graphics, int x, int y,
                                    int width, int height, int radius, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        if (r == 0) {
            graphics.fill(x, y, x + width, y + height, color);
            return;
        }
        for (int row = 0; row < r; row++) {
            double dy = r - 0.5 - row;
            int inset = (int) Math.round(r - Math.sqrt(Math.max(0.0, r * r - dy * dy)));
            inset = Math.max(0, Math.min(r, inset));
            graphics.fill(x + inset, y + row, x + width - inset, y + row + 1, color);
            graphics.fill(x + inset, y + height - 1 - row,
                    x + width - inset, y + height - row, color);
        }
        graphics.fill(x, y + r, x + width, y + height - r, color);
    }

    private static Component fitLabel(Font font, Component label, int maxWidth) {
        if (maxWidth <= 0) {
            return Component.empty();
        }
        if (font.width(label) <= maxWidth) {
            return label;
        }
        String text = label.getString();
        while (!text.isEmpty() && font.width(text + "…") > maxWidth) {
            text = text.substring(0, text.length() - 1);
        }
        return Component.literal(text + "…");
    }

    /** Category tab drawn as a soft rounded chip. */
    private static final class TabButton extends AbstractButton {
        private final Font font;
        private final boolean selected;
        private final Runnable action;

        private TabButton(int x, int y, int width, int height, String labelKey,
                          Font font, boolean selected, Runnable action) {
            super(x, y, width, height, Component.translatable(labelKey));
            this.font = font;
            this.selected = selected;
            this.action = action;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            this.action.run();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            int x = this.getX();
            int y = this.getY();
            int width = this.getWidth();
            int height = this.getHeight();
            boolean highlighted = this.isHovered() || this.isFocused();

            int border;
            int fill;
            int textColor;
            if (this.selected) {
                border = 0xFF67E8F9;
                fill = highlighted ? 0xFF0C879F : 0xFF0E7490;
                textColor = 0xFFFFFFFF;
            } else if (highlighted) {
                border = 0xFF4A789E;
                fill = 0xE61B2E47;
                textColor = 0xFFF1F5F9;
            } else {
                border = 0xFF263A55;
                fill = 0xCC111D2E;
                textColor = 0xFF9FB3C8;
            }
            fillRounded(graphics, x, y, width, height, 5, border);
            fillRounded(graphics, x + 1, y + 1, width - 2, height - 2, 4, fill);

            Component label = this.getMessage();
            int textX = x + (width - this.font.width(label)) / 2;
            int textY = y + (height - 8) / 2;
            graphics.text(this.font, label, textX, textY, textColor, true);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    /** Full-width clickable setting row with a pill switch and explicit On/Off label. */
    private static final class ToggleRow extends AbstractButton {
        private final Font font;
        private final String labelKey;
        private final Consumer<Boolean> setter;
        private final Consumer<Component> notifier;
        private boolean value;

        private ToggleRow(int x, int y, int width, int height, Font font,
                          String labelKey, boolean initial, Consumer<Boolean> setter,
                          Consumer<Component> notifier) {
            super(x, y, width, height, Component.empty());
            this.font = font;
            this.labelKey = labelKey;
            this.setter = setter;
            this.notifier = notifier;
            this.value = initial;
            this.refreshNarrationMessage();
        }

        private void refreshNarrationMessage() {
            if (this.labelKey == null) {
                return;
            }
            Component state = Component.translatable(this.value
                    ? "gravityphysicslib.config.state.on"
                    : "gravityphysicslib.config.state.off");
            this.setMessage(Component.translatable(
                    "gravityphysicslib.config.toggle.narration",
                    Component.translatable(this.labelKey), state));
        }

        @Override
        public void onPress(InputWithModifiers input) {
            this.value = !this.value;
            this.setter.accept(this.value);
            this.refreshNarrationMessage();
            if (this.notifier != null) {
                this.notifier.accept(Component.translatable(this.value
                        ? "gravityphysicslib.config.notice.toggled_on"
                        : "gravityphysicslib.config.notice.toggled_off",
                        Component.translatable(this.labelKey)));
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            int x = this.getX();
            int y = this.getY();
            int width = this.getWidth();
            int height = this.getHeight();
            boolean highlighted = this.isHovered() || this.isFocused();

            int border = this.isFocused() ? 0xFF67E8F9
                    : (this.isHovered() ? 0xFF42688F : 0xFF263A55);
            int background = highlighted ? 0xE61B2E47 : 0xD9182436;
            fillRounded(graphics, x, y, width, height, 5, border);
            fillRounded(graphics, x + 1, y + 1, width - 2, height - 2, 4, background);
            if (this.font == null || this.labelKey == null) {
                return;
            }

            int switchWidth = 36;
            int switchHeight = 16;
            int switchX = x + width - 10 - switchWidth;
            int switchY = y + (height - switchHeight) / 2;

            Component state = Component.translatable(this.value
                    ? "gravityphysicslib.config.state.on"
                    : "gravityphysicslib.config.state.off");
            int stateWidth = this.font.width(state);
            int stateX = switchX - 7 - stateWidth;
            int textY = y + (height - 8) / 2;
            graphics.text(this.font, state, stateX, textY,
                    this.value ? 0xFF5EEAD4 : 0xFF94A3B8, true);

            int labelX = x + 12;
            int labelMaxWidth = Math.max(0, stateX - 8 - labelX);
            Component label = fitLabel(this.font,
                    Component.translatable(this.labelKey), labelMaxWidth);
            graphics.text(this.font, label, labelX, textY,
                    highlighted ? 0xFFFFFFFF : 0xFFE2E8F0, true);

            int trackColor = this.value
                    ? (highlighted ? 0xFF2DD4BF : 0xFF14B8A6)
                    : 0xFF3B4D66;
            fillRounded(graphics, switchX, switchY, switchWidth, switchHeight, 8, trackColor);

            int thumbSize = 12;
            int thumbX = switchX + (this.value ? switchWidth - 2 - thumbSize : 2);
            int thumbY = switchY + 2;
            fillRounded(graphics, thumbX, thumbY + 1, thumbSize, thumbSize, 6, 0x55000000);
            fillRounded(graphics, thumbX, thumbY, thumbSize, thumbSize, 6,
                    this.value ? 0xFFFFFFFF : 0xFFE2E8F0);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    /** Themed slider: label and live value on the first line, track and knob below. */
    private static final class ValueSlider extends AbstractSliderButton {
        private final Font font;
        private final String labelKey;
        private final double min;
        private final double max;
        private final String format;
        private final DoubleConsumer setter;
        private final Consumer<Component> notifier;

        private ValueSlider(int x, int y, int width, int height, Font font,
                            String labelKey, double value, double min, double max,
                            String format, DoubleConsumer setter,
                            Consumer<Component> notifier) {
            super(x, y, width, height, Component.empty(),
                    max > min ? Math.max(0.0, Math.min(1.0, (value - min) / (max - min))) : 0.0);
            this.font = font;
            this.labelKey = labelKey;
            this.min = min;
            this.max = max;
            this.format = format;
            this.setter = setter;
            this.notifier = notifier;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            // AbstractSliderButton's constructor calls updateMessage() before
            // this subclass's fields have been assigned.
            if (this.labelKey == null) {
                return;
            }
            double current = this.min + (this.max - this.min) * this.value;
            this.setMessage(Component.translatable("gravityphysicslib.config.slider.label",
                    Component.translatable(this.labelKey),
                    String.format(Locale.ROOT, this.format, current)));
        }

        @Override
        protected void applyValue() {
            if (this.setter != null) {
                double current = this.min + (this.max - this.min) * this.value;
                this.setter.accept(current);
                if (this.notifier != null && this.labelKey != null) {
                    this.notifier.accept(Component.translatable(
                            "gravityphysicslib.config.notice.adjusted",
                            String.format(Locale.ROOT, this.format, current),
                            Component.translatable(this.labelKey)));
                }
            }
        }

        @Override
        public void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
            int x = this.getX();
            int y = this.getY();
            int width = this.getWidth();
            int height = this.getHeight();
            boolean hovered = this.isHovered() || this.isFocused();

            int border = this.isFocused() ? 0xFF67E8F9
                    : (this.isHovered() ? 0xFF42688F : 0xFF263A55);
            int background = hovered ? 0xE61B2E47 : 0xD9182436;
            fillRounded(graphics, x, y, width, height, 5, border);
            fillRounded(graphics, x + 1, y + 1, width - 2, height - 2, 4, background);
            if (this.font != null && this.labelKey != null) {
                int labelY = y + 5;
                graphics.text(this.font, Component.translatable(this.labelKey),
                        x + 10, labelY, 0xFFE2E8F0, true);
                String valueText = String.format(Locale.ROOT, this.format,
                        this.min + (this.max - this.min) * this.value);
                graphics.text(this.font, valueText,
                        x + width - 10 - this.font.width(valueText), labelY,
                        0xFF7DD3FC, true);

                int trackX = x + 10;
                int trackWidth = width - 20;
                int trackY = y + 18;
                int trackHeight = 4;
                if (trackWidth >= 10) {
                    fillRounded(graphics, trackX, trackY, trackWidth, trackHeight, 2,
                            0xFF2D4059);
                    int knobSize = 10;
                    int knobX = trackX + (int) Math.round(
                            this.value * (trackWidth - knobSize));
                    fillRounded(graphics, trackX, trackY,
                            Math.max(trackHeight, knobX + knobSize / 2 - trackX),
                            trackHeight, 2, 0xFF38BDF8);
                    fillRounded(graphics, knobX, trackY - 2, knobSize, knobSize,
                            knobSize / 2, 0x55000000);
                    fillRounded(graphics, knobX, trackY - 3, knobSize, knobSize,
                            knobSize / 2, hovered ? 0xFFBAE6FD : 0xFFFFFFFF);
                }
            }
            this.handleCursor(graphics);
        }
    }
}
