package github.yifei.gravityphysicslib.internal;

import github.yifei.gravityphysicslib.api.GravityState;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundClearTitlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;

import java.util.Locale;

/** Styled, language-aware messages for the random gravity preset game. */
public final class GravityShuffleMessages {
    private static final int COLOR_GOLD = 0xFFD700;
    private static final int COLOR_AMBER = 0xFFAA00;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;

    private GravityShuffleMessages() {
    }

    public static void broadcastToAll(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    /** Shows only the localized, coloured preset name in the title area for every player. */
    public static void broadcastPresetTitle(MinecraftServer server, String presetId) {
        server.getPlayerList().broadcastAll(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        server.getPlayerList().broadcastAll(new ClientboundSetTitleTextPacket(
                GravityPresetDisplay.name(presetId)));
    }

    /** Shows only the countdown number in the title area; no chat message is sent. */
    public static void broadcastCountdownTitle(MinecraftServer server, int seconds) {
        server.getPlayerList().broadcastAll(new ClientboundSetTitlesAnimationPacket(0, 25, 0));
        server.getPlayerList().broadcastAll(new ClientboundSetTitleTextPacket(
                Component.literal(Integer.toString(seconds))
                        .withStyle(style -> style.withColor(seconds <= 3 ? COLOR_RED : COLOR_GOLD)
                                .withBold(true))));
    }

    /** Clears any title currently shown to players. */
    public static void clearTitle(MinecraftServer server) {
        server.getPlayerList().broadcastAll(new ClientboundClearTitlesPacket(true));
    }

    public static Component notActive() {
        return Component.translatable("gravityphysicslib.command.shuffle.not_active",
                        enableButton())
                .withStyle(style -> style.withColor(COLOR_AMBER));
    }

    private static Component enableButton() {
        return Component.translatable("gravityphysicslib.command.shuffle.enable_button")
                .withStyle(style -> style.withColor(COLOR_GREEN).withBold(true)
                        .withClickEvent(new ClickEvent.RunCommand(
                                "/gravityphysicslib enable confirm")));
    }

    public static Component started(GravityState state, int intervalSeconds) {
        return Component.translatable("gravityphysicslib.command.shuffle.started",
                        GravityPresetDisplay.name(state.id()),
                        speed(state),
                        intervalSeconds)
                .withStyle(style -> style.withColor(COLOR_GOLD));
    }

    public static Component rotated(GravityState state, int intervalSeconds) {
        return Component.translatable("gravityphysicslib.command.shuffle.rotated",
                        GravityPresetDisplay.name(state.id()),
                        speed(state),
                        intervalSeconds)
                .withStyle(style -> style.withColor(COLOR_GOLD));
    }

    public static Component paused(String presetId, int remainingSeconds) {
        return Component.translatable("gravityphysicslib.command.shuffle.paused",
                        GravityPresetDisplay.name(presetId),
                        remainingSeconds)
                .withStyle(style -> style.withColor(COLOR_AMBER));
    }

    public static Component resumed(String presetId, int remainingSeconds) {
        return Component.translatable("gravityphysicslib.command.shuffle.resumed",
                        GravityPresetDisplay.name(presetId),
                        remainingSeconds)
                .withStyle(style -> style.withColor(COLOR_GREEN));
    }

    public static Component stopped() {
        return Component.translatable("gravityphysicslib.command.shuffle.stopped",
                        GravityPresetDisplay.name("earth"))
                .withStyle(style -> style.withColor(COLOR_GOLD));
    }

    public static Component alreadyRunning(String presetId, int remainingSeconds, boolean paused) {
        return Component.translatable(paused
                        ? "gravityphysicslib.command.shuffle.already_running_paused"
                        : "gravityphysicslib.command.shuffle.already_running",
                        GravityPresetDisplay.name(presetId),
                        remainingSeconds)
                .withStyle(style -> style.withColor(COLOR_AMBER));
    }

    public static Component intervalChanged(int intervalSeconds, int remainingSeconds) {
        return Component.translatable("gravityphysicslib.command.shuffle.interval_changed",
                        intervalSeconds, remainingSeconds)
                .withStyle(style -> style.withColor(COLOR_GREEN));
    }

    public static Component intervalChangedPaused(int intervalSeconds, int remainingSeconds) {
        return Component.translatable("gravityphysicslib.command.shuffle.interval_changed_paused",
                        intervalSeconds, remainingSeconds)
                .withStyle(style -> style.withColor(COLOR_AMBER));
    }

    public static Component intervalUnchanged(int intervalSeconds) {
        return Component.translatable("gravityphysicslib.command.shuffle.interval_unchanged",
                        intervalSeconds)
                .withStyle(style -> style.withColor(COLOR_AMBER));
    }

    public static Component noPresets() {
        return Component.translatable("gravityphysicslib.command.shuffle.no_presets")
                .withStyle(style -> style.withColor(COLOR_AMBER));
    }

    public static Component notRunning() {
        return Component.translatable("gravityphysicslib.command.shuffle.not_running")
                .withStyle(style -> style.withColor(COLOR_AMBER));
    }

    public static Component alreadyPaused() {
        return Component.translatable("gravityphysicslib.command.shuffle.already_paused")
                .withStyle(style -> style.withColor(COLOR_AMBER));
    }

    public static Component notPaused() {
        return Component.translatable("gravityphysicslib.command.shuffle.not_paused")
                .withStyle(style -> style.withColor(COLOR_AMBER));
    }

    public static Component statusRunning(String presetId, int intervalSeconds, int remainingSeconds) {
        return Component.translatable("gravityphysicslib.command.shuffle.status_running",
                        GravityPresetDisplay.name(presetId),
                        intervalSeconds,
                        remainingSeconds)
                .withStyle(style -> style.withColor(COLOR_GOLD));
    }

    public static Component statusPaused(String presetId, int intervalSeconds, int remainingSeconds) {
        return Component.translatable("gravityphysicslib.command.shuffle.status_paused",
                        GravityPresetDisplay.name(presetId),
                        intervalSeconds,
                        remainingSeconds)
                .withStyle(style -> style.withColor(COLOR_AMBER));
    }

    public static Component statusStopped() {
        return Component.translatable("gravityphysicslib.command.shuffle.status_stopped")
                .withStyle(style -> style.withColor(COLOR_AMBER));
    }

    private static String speed(GravityState state) {
        return String.format(Locale.ROOT, "%.2f", state.metersPerSecondSquared());
    }
}
