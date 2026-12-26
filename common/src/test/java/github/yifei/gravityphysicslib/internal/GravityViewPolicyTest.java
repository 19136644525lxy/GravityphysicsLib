package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GravityViewPolicyTest {
    @Test
    void fullBodyCameraNeverOverridesDetachedThirdPersonViews() {
        assertFalse(GravityViewPolicy.applyFullBodyCamera(false, true));
        assertFalse(GravityViewPolicy.applyFullBodyCamera(false, false));
    }

    @Test
    void fullBodyCameraAppliesOnlyWhenFirstPersonAndOptionEnabled() {
        assertTrue(GravityViewPolicy.applyFullBodyCamera(true, true));
        assertFalse(GravityViewPolicy.applyFullBodyCamera(true, false));
    }

    @Test
    void glidingUnlocksPitchWithoutZeroGravityPostureEligibility() {
        assertTrue(GravityViewPolicy.allowUnlimitedPitch(true, true, false));
    }

    @Test
    void nonGlidingFreeLookStillRequiresPostureEligibility() {
        assertTrue(GravityViewPolicy.allowUnlimitedPitch(true, false, true));
        assertFalse(GravityViewPolicy.allowUnlimitedPitch(true, false, false));
    }

    @Test
    void disabledUnlimitedLookOptionAlsoDisablesGlidingUnlock() {
        assertFalse(GravityViewPolicy.allowUnlimitedPitch(false, true, true));
        assertFalse(GravityViewPolicy.allowUnlimitedPitch(false, true, false));
    }
}
