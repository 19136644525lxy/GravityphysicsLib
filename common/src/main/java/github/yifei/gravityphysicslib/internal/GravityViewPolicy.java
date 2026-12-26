package github.yifei.gravityphysicslib.internal;

/**
 * Pure view rules shared by the client camera and the pitch-limit mixins.
 */
public final class GravityViewPolicy {
    private GravityViewPolicy() {
    }

    /**
     * Full-body attitude may replace the camera only in first person. Detached
     * cameras (F5 back and front views) keep their vanilla orientation so the
     * front view continues to face the player.
     */
    public static boolean applyFullBodyCamera(boolean firstPerson, boolean cameraFollowsAttitude) {
        return firstPerson && cameraFollowsAttitude;
    }

    /**
     * Elytra gliding unlocks vertical look independently of gravity. Regular
     * free look still requires an eligible zero-gravity posture. The shared
     * unlimited-look switch disables both paths when turned off.
     */
    public static boolean allowUnlimitedPitch(boolean unlimitedLookEnabled, boolean elytraGliding,
                                              boolean postureEligible) {
        return unlimitedLookEnabled && (elytraGliding || postureEligible);
    }
}
