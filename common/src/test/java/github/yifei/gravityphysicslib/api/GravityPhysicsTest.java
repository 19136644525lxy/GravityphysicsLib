package github.yifei.gravityphysicslib.api;

import github.yifei.gravityphysicslib.internal.GravityWorldData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GravityPhysicsTest {
    private static final double EPSILON = 1.0E-12;

    @Test
    void earthGravityIsNinePointEightOneMetresPerSecondSquared() {
        assertEquals(0.024525, GravityPhysics.EARTH_GRAVITY, EPSILON);
        assertEquals(0.024525, GravityPhysics.accelerationForFactor(1.0), EPSILON);
        assertEquals(1.0, GravityPhysics.factorForAcceleration(GravityPhysics.EARTH_GRAVITY), EPSILON);
    }

    @Test
    void calibratedFallDistanceScalesWithGravity() {
        double earthEquivalent = 10.0 * GravityPhysics.EARTH_GRAVITY / GravityPhysics.VANILLA_LIVING_GRAVITY;
        assertEquals(earthEquivalent, GravityPhysics.calibratedFallDistance(10.0, 1.0), EPSILON);
        assertEquals(earthEquivalent * 0.5, GravityPhysics.calibratedFallDistance(10.0, 0.5), EPSILON);
        assertEquals(0.0, GravityPhysics.calibratedFallDistance(10.0, 0.0), EPSILON);
        assertEquals(0.0, GravityPhysics.calibratedFallDistance(-1.0, 1.0), EPSILON);
    }

    @Test
    void constantHeightJumpScalesWithSquareRootOfGravity() {
        assertEquals(0.42,
                GravityPhysics.jumpVelocityForConstantHeight(GravityPhysics.VANILLA_LIVING_GRAVITY, 0.42),
                EPSILON);
        double earthJump = GravityPhysics.jumpVelocityForConstantHeight(GravityPhysics.EARTH_GRAVITY, 0.42);
        assertTrue(earthJump < 0.42 && earthJump > 0.0);
        assertEquals(0.0, GravityPhysics.jumpVelocityForConstantHeight(0.0, 0.42), EPSILON);
    }

    @Test
    void gravityStatesValidateAndProduceDownwardVectors() {
        GravityState earth = GravityState.custom(1.0);
        assertEquals(-0.024525, earth.vector().y(), EPSILON);
        assertEquals(0.024525, earth.vector().magnitude(), EPSILON);
        assertTrue(GravityState.custom(0.0).vector().magnitude() == 0.0);
        assertThrows(IllegalArgumentException.class, () -> GravityState.custom(-0.1));
        assertThrows(IllegalArgumentException.class,
                () -> GravityState.custom(GravityPhysics.MAX_FACTOR + 0.1));
        assertThrows(IllegalArgumentException.class, () -> new GravityState(" ", 1.0, 0));
        assertThrows(IllegalArgumentException.class, () -> GravityState.custom(Double.NaN));
    }

    @Test
    void presetsExposeExpectedIdsAndFactors() {
        assertEquals(1.0, GravityPresets.EARTH.factor(), EPSILON);
        assertEquals(0.0, GravityPresets.ZERO_G.factor(), EPSILON);
        assertEquals(GravityPhysics.MOON_FACTOR, GravityPresets.MOON.factor(), EPSILON);
        assertTrue(GravityPresets.byId("EARTH").isPresent());
        assertTrue(GravityPresets.byId("missing").isEmpty());
        assertEquals(6, GravityPresets.all().size());
    }

    @Test
    void savedDataTypeIsInitializedWithItsCodec() {
        assertNotNull(GravityWorldData.TYPE.codec());
    }

    @Test
    void optionsDefaultToInheritAndSurvivePriorityChanges() {
        GravityState custom = new GravityState("custom_state", 1.5, 2);
        assertEquals(GravityOptions.INHERIT, custom.options());
        assertFalse(GravityOptions.INHERIT.overridesAnything());

        GravityOptions options = GravityOptions.INHERIT.withDragMode(GravityOptions.DragMode.VANILLA);
        GravityState overridden = custom.withOptions(options).withPriority(5);

        assertEquals(options, overridden.options());
        assertEquals(5, overridden.priority());
        assertEquals("custom_state", overridden.id());
        assertEquals(1.5, overridden.factor(), EPSILON);
        assertTrue(options.overridesAnything());
        assertEquals(GravityOptions.JumpMode.REALISTIC,
                GravityOptions.INHERIT.withJumpMode(GravityOptions.JumpMode.REALISTIC).jumpMode());
    }
}
