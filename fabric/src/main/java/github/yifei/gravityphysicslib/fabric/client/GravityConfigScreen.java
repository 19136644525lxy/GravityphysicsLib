package github.yifei.gravityphysicslib.fabric.client;

import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.GravityManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import java.util.Locale;

/** Client-side editor for the common gravity configuration. */
public final class GravityConfigScreen extends Screen {
    private final Screen parent;
    private final GravityConfig.Data data;
    private int cameraRollWarningY;

    private int contentX() {
        return Math.max(10, this.width / 2 - 130);
    }

    private int contentWidth() {
        return Math.min(260, this.width - 20);
    }

    public GravityConfigScreen(Screen parent) {
        super(Component.translatable("gravityphysicslib.config.title"));
        this.parent = parent;
        this.data = GravityConfig.copyData();
    }

    @Override
    protected void init() {
        int x = contentX();
        int width = contentWidth();
        int colGap = 6;
        int colWidth = Math.max(60, (width - colGap) / 2);
        int rightX = x + colWidth + colGap;
        int y = 24;
        int rowHeight = 20;

        this.addRenderableWidget(Checkbox.builder(
                        Component.translatable("gravityphysicslib.config.tumbling"), this.font)
                .pos(x, y)
                .maxWidth(colWidth)
                .selected(this.data.zeroGravityTumbling)
                .onValueChange((checkbox, selected) -> this.data.zeroGravityTumbling = selected)
                .build());
        this.addRenderableWidget(Checkbox.builder(
                        Component.translatable("gravityphysicslib.config.camera_roll"), this.font)
                .pos(rightX, y)
                .maxWidth(colWidth)
                .selected(this.data.zeroGravityCameraRoll)
                .onValueChange((checkbox, selected) -> this.data.zeroGravityCameraRoll = selected)
                .build());
        y += rowHeight;

        this.addRenderableWidget(Checkbox.builder(
                        Component.translatable("gravityphysicslib.config.self_stabilize"), this.font)
                .pos(x, y)
                .maxWidth(colWidth)
                .selected(this.data.zeroGravityPlayerSelfStabilize)
                .onValueChange((checkbox, selected) ->
                        this.data.zeroGravityPlayerSelfStabilize = selected)
                .build());
        this.addRenderableWidget(Checkbox.builder(
                        Component.translatable("gravityphysicslib.config.mob_wander"), this.font)
                .pos(rightX, y)
                .maxWidth(colWidth)
                .selected(this.data.zeroGravityMobWander)
                .onValueChange((checkbox, selected) -> this.data.zeroGravityMobWander = selected)
                .build());
        y += rowHeight;

        this.addRenderableWidget(Checkbox.builder(
                        Component.translatable("gravityphysicslib.config.mob_aggro"), this.font)
                .pos(x, y)
                .maxWidth(colWidth)
                .selected(this.data.zeroGravityMobAggro)
                .onValueChange((checkbox, selected) -> this.data.zeroGravityMobAggro = selected)
                .build());
        this.addRenderableWidget(Checkbox.builder(
                        Component.translatable("gravityphysicslib.config.mob_pathfinding"), this.font)
                .pos(rightX, y)
                .maxWidth(colWidth)
                .selected(this.data.zeroGravityMobPathfinding)
                .onValueChange((checkbox, selected) ->
                        this.data.zeroGravityMobPathfinding = selected)
                .build());
        y += rowHeight;

        this.addRenderableWidget(Checkbox.builder(
                        Component.translatable("gravityphysicslib.config.unlimited_look"), this.font)
                .pos(x, y)
                .maxWidth(width)
                .selected(this.data.zeroGravityUnlimitedLook)
                .onValueChange((checkbox, selected) ->
                        this.data.zeroGravityUnlimitedLook = selected)
                .build());
        y += rowHeight;

        Component cameraRollWarning = Component.translatable(
                "gravityphysicslib.config.camera_roll_warning");
        int warningLines = Math.max(1,
                this.font.split(cameraRollWarning, width - 4).size());
        int warningHeight = warningLines * 9;
        this.cameraRollWarningY = y + 1;
        y += warningHeight + 4;

        int sliderHeight = 18;
        int buttonY = this.height - 24;
        int sliderStep = Math.max(14, Math.min(20, (buttonY - y - 6 - sliderHeight) / 4));
        this.addRenderableWidget(new ValueSlider(x, y, width, sliderHeight,
                "gravityphysicslib.config.thrust", this.data.zeroGravityThrust,
                0.0, 1.0, "%.2f",
                value -> this.data.zeroGravityThrust = value));
        y += sliderStep;
        this.addRenderableWidget(new ValueSlider(x, y, width, sliderHeight,
                "gravityphysicslib.config.lift", this.data.zeroGravityLift,
                0.0, 1.0, "%.2f",
                value -> this.data.zeroGravityLift = value));
        y += sliderStep;
        this.addRenderableWidget(new ValueSlider(x, y, width, sliderHeight,
                "gravityphysicslib.config.aggro_range", this.data.zeroGravityMobAggroRange,
                4.0, 64.0, "%.0f",
                value -> this.data.zeroGravityMobAggroRange = value));
        y += sliderStep;
        this.addRenderableWidget(new ValueSlider(x, y, width, sliderHeight,
                "gravityphysicslib.config.spin_damping", this.data.zeroGravitySpinDamping,
                0.5, 1.0, "%.3f",
                value -> this.data.zeroGravitySpinDamping = value));
        y += sliderStep;
        this.addRenderableWidget(new ValueSlider(x, y, width, sliderHeight,
                "gravityphysicslib.config.spin_max_speed", this.data.zeroGravitySpinMaxSpeed,
                0.5, 10.0, "%.1f",
                value -> this.data.zeroGravitySpinMaxSpeed = value));

        int halfWidth = Math.max(60, (width - 4) / 2);
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gravityphysicslib.config.save"), button -> this.save())
                .bounds(x, buttonY, halfWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gravityphysicslib.config.cancel"), button -> this.onClose())
                .bounds(x + halfWidth + 4, buttonY, halfWidth, 20)
                .build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.centeredText(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
        graphics.centeredText(this.font,
                Component.translatable("gravityphysicslib.config.hint"),
                this.width / 2, this.height - 36, 0xFFA0A0A0);
        if (this.cameraRollWarningY > 0) {
            graphics.textWithWordWrap(this.font,
                    Component.translatable("gravityphysicslib.config.camera_roll_warning"),
                    contentX() + 2, this.cameraRollWarningY, contentWidth() - 4,
                    0xFFFF5555);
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
        Minecraft.getInstance().setScreenAndShow(this.parent);
    }

    private static final class ValueSlider extends AbstractSliderButton {
        private final String labelKey;
        private final double min;
        private final double max;
        private final String format;
        private final java.util.function.DoubleConsumer setter;

        private ValueSlider(int x, int y, int width, int height, String labelKey,
                            double value, double min, double max, String format,
                            java.util.function.DoubleConsumer setter) {
            super(x, y, width, height, Component.empty(),
                    max > min ? Math.max(0.0, Math.min(1.0, (value - min) / (max - min))) : 0.0);
            this.labelKey = labelKey;
            this.min = min;
            this.max = max;
            this.format = format;
            this.setter = setter;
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
                this.setter.accept(this.min + (this.max - this.min) * this.value);
            }
        }
    }
}
