package github.yifei.gravityphysicslib.client;

import dev.architectury.networking.NetworkManager;
import github.yifei.gravityphysicslib.config.GravityConfig;
import github.yifei.gravityphysicslib.internal.GravityManager;
import github.yifei.gravityphysicslib.internal.OrientationStreamGate;
import github.yifei.gravityphysicslib.internal.ZeroGravityOrientation;
import github.yifei.gravityphysicslib.network.GravityOrientationPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Client-side owner of the local zero-gravity player's full 3D body attitude.
 * Mouse look rotates the body around its local axes, strafing adds roll, and
 * the resulting quaternion is shared by the model renderer and first-person
 * camera without waiting for a server round trip. Meaningful pose changes are
 * streamed to the server with a low-frequency keepalive so other players see
 * the same orientation without steady clients sending every tick.
 */
public final class ClientPlayerAttitude implements GravityManager.ClientLookHandler {
    public static final ClientPlayerAttitude INSTANCE = new ClientPlayerAttitude();
    private static final double VISUAL_RESPONSE = 48.0;

    private LocalPlayer tracked;
    private ZeroGravityOrientation.Pose pose;
    private ZeroGravityOrientation.Pose visualPose;
    private long lastVisualNanos;
    private final OrientationStreamGate orientationStream = new OrientationStreamGate();

    private ClientPlayerAttitude() {
    }

    public void setHandler() {
        GravityManager.INSTANCE.setClientLookHandler(this);
    }

    /** Whether the local player currently satisfies the zero-gravity pose rules. */
    public boolean isEligible(Player player) {
        return player != null
                && GravityConfig.get().zeroGravityTumbling()
                && GravityManager.INSTANCE.isPlayerPostureEligible(player);
    }

    /** Installs the local handler and starts from the player's current look direction. */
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
     * Called from Entity.turn for the local player. Consumes the mouse delta
     * as a local-axis yaw/pitch rotation of the whole body and immediately
     * publishes the resulting forward direction to the entity so the vanilla
     * camera and movement code agree with the new attitude.
     */
    @Override
    public boolean handlePlayerTurn(Player player, float yawDelta, float pitchDelta) {
        if (!(player instanceof LocalPlayer localPlayer)
                || Minecraft.getInstance().player != localPlayer) {
            return false;
        }
        if (!isEligible(localPlayer)) {
            return ClientElytraRoll.INSTANCE.handlePlayerTurn(localPlayer, yawDelta, pitchDelta);
        }
        if (!Float.isFinite(yawDelta) || !Float.isFinite(pitchDelta)) {
            return true;
        }
        ensure(localPlayer);
        pose = ZeroGravityOrientation.applyLookDelta(pose, yawDelta, pitchDelta);
        applyEntityRotation(localPlayer);
        return true;
    }

    /** Called at the tail of LocalPlayer.tick on the client main thread. */
    public void tick(LocalPlayer player) {
        if (player == null || !isEligible(player)) {
            reset();
            return;
        }
        ensure(player);
        GravityConfig.Settings settings = GravityConfig.get();
        double rollInput = 0.0;
        if (player.input != null && player.input.keyPresses != null) {
            rollInput = (player.input.keyPresses.left() ? 1.0 : 0.0)
                    - (player.input.keyPresses.right() ? 1.0 : 0.0);
        }
        pose = ZeroGravityOrientation.stepFree(pose, rollInput,
                settings.zeroGravitySpinDamping(), settings.zeroGravitySpinMaxSpeed(),
                settings.zeroGravityPlayerSelfStabilize());
        applyEntityRotation(player);
        sendOrientationIfNeeded();
    }

    /**
     * World-space attitude for an entity being rendered, or null when this is
     * not the locally controlled zero-gravity player.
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
