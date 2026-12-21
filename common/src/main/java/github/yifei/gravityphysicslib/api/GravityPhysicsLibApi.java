package github.yifei.gravityphysicslib.api;

import github.yifei.gravityphysicslib.internal.GravityManager;

/**
 * Stable facade for GravityPhysicsLib. Add the mod as a compileOnly
 * dependency and use {@link #service()} to interact with gravity.
 */
public final class GravityPhysicsLibApi {
    public static final String MOD_ID = "gravityphysicslib";
    public static final String API_VERSION = "0.1";

    private GravityPhysicsLibApi() {
    }

    public static GravityService service() {
        return GravityManager.INSTANCE;
    }
}
