package github.yifei.gravityphysicslib.network;

import dev.architectury.networking.NetworkManager;
import github.yifei.gravityphysicslib.internal.GravityManager;

/** Registers the S2C channel; the receiver only runs on the physical client. */
public final class GravityNetwork {
    private GravityNetwork() {
    }

    public static void register() {
        NetworkManager.registerS2C(GravitySyncPayload.TYPE, GravitySyncPayload.CODEC,
                (payload, context) -> context.queue(
                        () -> GravityManager.INSTANCE.applyClientSync(payload.entries())));
    }
}
