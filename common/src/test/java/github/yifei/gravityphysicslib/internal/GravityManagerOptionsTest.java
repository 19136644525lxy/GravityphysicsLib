package github.yifei.gravityphysicslib.internal;

import github.yifei.gravityphysicslib.api.GravityOptions;
import github.yifei.gravityphysicslib.api.GravityPresets;
import github.yifei.gravityphysicslib.api.GravityState;
import github.yifei.gravityphysicslib.config.GravityConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GravityManagerOptionsTest {
    @Test
    void stateOptionsOverrideGlobalConfiguration() {
        GravityConfig.Settings settings = settings(
                GravityConfig.DragMode.OFF,
                GravityConfig.JumpMode.REALISTIC,
                GravityConfig.FallDamageMode.CALIBRATED);
        GravityState state = GravityPresets.EARTH.withOptions(new GravityOptions(
                GravityOptions.DragMode.VANILLA,
                GravityOptions.JumpMode.CONSTANT_HEIGHT,
                GravityOptions.FallDamageMode.VANILLA));

        assertEquals(GravityOptions.DragMode.VANILLA,
                GravityManager.resolveDragMode(state, settings));
        assertEquals(GravityOptions.JumpMode.CONSTANT_HEIGHT,
                GravityManager.resolveJumpMode(state, settings));
        assertEquals(GravityOptions.FallDamageMode.VANILLA,
                GravityManager.resolveFallDamageMode(state, settings));
    }

    @Test
    void nullOptionsInheritGlobalConfiguration() {
        GravityConfig.Settings settings = settings(
                GravityConfig.DragMode.OFF,
                GravityConfig.JumpMode.CONSTANT_HEIGHT,
                GravityConfig.FallDamageMode.VANILLA);
        GravityState state = GravityPresets.MOON;

        assertEquals(GravityOptions.DragMode.OFF,
                GravityManager.resolveDragMode(state, settings));
        assertEquals(GravityOptions.JumpMode.CONSTANT_HEIGHT,
                GravityManager.resolveJumpMode(state, settings));
        assertEquals(GravityOptions.FallDamageMode.VANILLA,
                GravityManager.resolveFallDamageMode(state, settings));
    }

    @Test
    void partialOptionsOverrideOnlyTheirOwnField() {
        GravityConfig.Settings settings = settings(
                GravityConfig.DragMode.OFF,
                GravityConfig.JumpMode.CONSTANT_HEIGHT,
                GravityConfig.FallDamageMode.CALIBRATED);
        GravityState state = GravityPresets.EARTH.withOptions(
                GravityOptions.INHERIT.withDragMode(GravityOptions.DragMode.VANILLA));

        assertEquals(GravityOptions.DragMode.VANILLA,
                GravityManager.resolveDragMode(state, settings));
        assertEquals(GravityOptions.JumpMode.CONSTANT_HEIGHT,
                GravityManager.resolveJumpMode(state, settings));
        assertEquals(GravityOptions.FallDamageMode.CALIBRATED,
                GravityManager.resolveFallDamageMode(state, settings));
    }

    private static GravityConfig.Settings settings(GravityConfig.DragMode drag,
                                                   GravityConfig.JumpMode jump,
                                                   GravityConfig.FallDamageMode fall) {
        return new GravityConfig.Settings(false, 1.0, drag, jump, fall,
                false, 1.0, 0.1, 10, true, 20, 0.05);
    }
}
