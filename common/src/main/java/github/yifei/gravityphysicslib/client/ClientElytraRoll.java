package github.yifei.gravityphysicslib.client;

import dev.architectury.networking.NetworkManager;
import github.yifei.gravityphysicslib.internal.ElytraFlightOrientation;
import github.yifei.gravityphysicslib.internal.GravityManager;
import github.yifei.gravityphysicslib.internal.OrientationStreamGate;
import github.yifei.gravityphysicslib.internal.ZeroGravityOrientation;
import github.yifei.gravityphysicslib.network.GravityOrientationPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Opt-in client-side mouse attitude for elytra gliding. Horizontal mouse
 * movement banks the wings and vertical movement pitches around the banked
 * local right axis; no keyboard key changes the attitude. The local player
 * owns the quaternion, streams meaningful changes (with a low-frequency
 * keepalive) through the validated orientation channel and renders it with
 * short frame-time smoothing so the view never snaps.
 */
public final class ClientElytraRoll {
    public static final ClientElytraRoll INSTANCE = new ClientElytraRoll();
    private static final double VISUAL_RESPONSE = 48.0;

    private LocalPlayer tracked;
    private ZeroGravityOrientation.Pose pose;
    private ZeroGravityOrientation.Pose visualPose;
    private long lastVisualNanos;
    private final OrientationStreamGate orientationStream = new OrientationStreamGate();

    private ClientElytraRoll() {
    }

    public boolean isEligible(Player player) {
        return GravityManager.INSTANCE.isPlayerElytraRollEligible(player);
    }

    private void ensure(LocalPlayer player) {
        if (tracked != player || pose == null) {
            tracked = player;
            pose = ZeroGravityOrientation.viewPose(player.getXRot(), player.getYRot());
            visualPose = pose;
            lastVisualNanos = 0L;
            orientationStream.reset();
        }
    }

    /**
     * Consumes mouse look while gliding: horizontal input banks the wings,
     * vertical input pitches around the banked local right axis.
     */
    public boolean handlePlayerTurn(Player player, float yawDelta, float pitchDelta) {
        if (!(player instanceof LocalPlayer localPlayer)
                || Minecraft.getInstance().player != localPlayer
                || !isEligible(localPlayer)) {
            return false;
        }
        if (!Float.isFinite(yawDelta) || !Float.isFinite(pitchDelta)) {
            return true;
        }
        ensure(localPlayer);
        pose = ElytraFlightOrientation.steer(pose, yawDelta, pitchDelta);
        applyEntityRotation(localPlayer);
        return true;
    }

    /** Called at the tail of LocalPlayer.tick after the zero-gravity handler. */
    public void tick(LocalPlayer player) {
        if (player == null || !isEligible(player)) {
            reset();
            return;
        }
        ensure(player);
        // Only the visual inertia eases here. Keyboard movement never feeds
        // this controller, so A/D cannot rotate or continuously spin the wings.
        pose = ElytraFlightOrientation.settleAnimation(pose);
        applyEntityRotation(player);
        sendOrientationIfNeeded();
    }

    /**
     * Smoothed world attitude for the local gliding player. Logical steering
     * still updates immediately; only the rendered/camera attitude eases
     * toward it over real frame time.
     */
    public ZeroGravityOrientation.Pose currentPose(Entity entity) {
        if (entity == null || entity != tracked || pose == null) {
            return null;
        }
        if (!(entity instanceof Player player) || !isEligible(player)) {
            return null;
        }
        long now = System.nanoTime();
        if (visualPose == null || lastVisualNanos == 0L) {
            visualPose = pose;
            lastVisualNanos = now;
            return visualPose;
        }
        double elapsed = Math.max(0.0,
                Math.min(0.1, (now - lastVisualNanos) / 1_000_000_000.0));
        lastVisualNanos = now;
        if (elapsed > 0.0) {
            float alpha = (float) (1.0 - Math.exp(-elapsed * VISUAL_RESPONSE));
            visualPose = ZeroGravityOrientation.nlerp(visualPose, pose, alpha);
        }
        return visualPose;
    }

    private void applyEntityRotation(LocalPlayer player) {
        ZeroGravityOrientation.LookAngles look = ZeroGravityOrientation.lookAngles(pose);
        float yaw = look.yawDegrees();
        float pitch = look.pitchDegrees();
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yRotO = yaw;
        player.xRotO = pitch;
    }

    private void sendOrientationIfNeeded() {
        if (!NetworkManager.canServerReceive(GravityOrientationPayload.TYPE)) {
            return;
        }
        ZeroGravityOrientation.Pose outgoing = orientationStream.poll(pose);
        if (outgoing != null) {
            NetworkManager.sendToServer(GravityOrientationPayload.of(outgoing));
        }
    }

    private void reset() {
        tracked = null;
        pose = null;
        visualPose = null;
        lastVisualNanos = 0L;
        orientationStream.reset();
    }
}
