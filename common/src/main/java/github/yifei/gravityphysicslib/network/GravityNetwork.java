package github.yifei.gravityphysicslib.network;

import dev.architectury.networking.NetworkManager;
import github.yifei.gravityphysicslib.internal.GravityManager;

/** Registers the gravity sync channels; receivers are queued on the game thread. */
public final class GravityNetwork {
    private GravityNetwork() {
    }

    public static void register() {
        NetworkManager.registerS2C(GravitySyncPayload.TYPE, GravitySyncPayload.CODEC,
                (payload, context) -> context.queue(
                        () -> GravityManager.INSTANCE.applyClientSync(payload)));
        NetworkManager.registerC2S(GravityOrientationPayload.TYPE, GravityOrientationPayload.CODEC,
                (payload, context) -> context.queue(
                        () -> GravityManager.INSTANCE.applyClientOrientation(
                                context.getPlayer(), payload)));
    }
}
