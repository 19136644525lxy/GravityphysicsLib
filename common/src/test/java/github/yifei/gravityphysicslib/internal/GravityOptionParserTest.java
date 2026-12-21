package github.yifei.gravityphysicslib.internal;

import github.yifei.gravityphysicslib.api.GravityOptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GravityOptionParserTest {
    @Test
    void parsesAllFields() {
        GravityOptions options = GravityOptionParser.parse(
                "drag=vanilla,jump=constant_height,fall=calibrated,terminal=0.4");

        assertEquals(GravityOptions.DragMode.VANILLA, options.dragMode());
        assertEquals(GravityOptions.JumpMode.CONSTANT_HEIGHT, options.jumpMode());
        assertEquals(GravityOptions.FallDamageMode.CALIBRATED, options.fallDamageMode());
        assertEquals(0.4, options.terminalVelocity());
    }

    @Test
    void parsesPartialAndInheritValues() {
        GravityOptions options = GravityOptionParser.parse("drag=off,jump=inherit,terminal=inherit");

        assertEquals(GravityOptions.DragMode.OFF, options.dragMode());
        assertNull(options.jumpMode());
        assertNull(options.fallDamageMode());
        assertNull(options.terminalVelocity());
        assertEquals(GravityOptions.INHERIT, GravityOptionParser.parse("inherit"));
    }

    @Test
    void rejectsMalformedOrUnknownOptions() {
        assertThrows(IllegalArgumentException.class, () -> GravityOptionParser.parse(""));
        assertThrows(IllegalArgumentException.class, () -> GravityOptionParser.parse("drag"));
        assertThrows(IllegalArgumentException.class, () -> GravityOptionParser.parse("drag="));
        assertThrows(IllegalArgumentException.class, () -> GravityOptionParser.parse("bogus=off"));
        assertThrows(IllegalArgumentException.class, () -> GravityOptionParser.parse("drag=bogus"));
        assertThrows(IllegalArgumentException.class, () -> GravityOptionParser.parse("terminal=-1"));
        assertThrows(IllegalArgumentException.class, () -> GravityOptionParser.parse("terminal=1000.1"));
        assertThrows(IllegalArgumentException.class, () -> GravityOptionParser.parse("terminal=abc"));
        assertThrows(IllegalArgumentException.class, () -> GravityOptionParser.parse("terminal=NaN"));
        assertThrows(IllegalArgumentException.class,
                () -> GravityOptionParser.parse("inherit,drag=off"));
    }
}
