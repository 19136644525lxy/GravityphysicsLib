package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GravityShuffleTest {
    private static final List<String> BUILT_IN_PRESETS = List.of(
            "vanilla", "earth", "moon", "mars", "jupiter", "mercury", "venus",
            "sun", "saturn", "uranus", "neptune", "pluto", "zero_g");

    @Test
    void intervalHelpersClampAndRoundUpRemainingTime() {
        assertEquals(300, GravityShuffle.DEFAULT_INTERVAL_SECONDS);
        assertEquals(10, GravityShuffle.COUNTDOWN_SECONDS);
        assertEquals(1, GravityShuffle.clampInterval(-5));
        assertEquals(1, GravityShuffle.clampInterval(0));
        assertEquals(300, GravityShuffle.clampInterval(300));
        assertEquals(86400, GravityShuffle.clampInterval(90000));
        assertEquals(6000, GravityShuffle.ticksForSeconds(300));
        assertEquals(0, GravityShuffle.remainingSeconds(0));
        assertEquals(1, GravityShuffle.remainingSeconds(1));
        assertEquals(1, GravityShuffle.remainingSeconds(20));
        assertEquals(2, GravityShuffle.remainingSeconds(21));
        assertEquals(300, GravityShuffle.remainingSeconds(6000));
    }

    @Test
    void countdownOnlyAppearsDuringFinalTenSeconds() {
        assertEquals(0, GravityShuffle.countdownSeconds(6000));
        assertEquals(0, GravityShuffle.countdownSeconds(201));
        assertEquals(10, GravityShuffle.countdownSeconds(200));
        assertEquals(10, GravityShuffle.countdownSeconds(199));
        assertEquals(10, GravityShuffle.countdownSeconds(181));
        assertEquals(9, GravityShuffle.countdownSeconds(180));
        assertEquals(9, GravityShuffle.countdownSeconds(161));
        assertEquals(2, GravityShuffle.countdownSeconds(40));
        assertEquals(2, GravityShuffle.countdownSeconds(21));
        assertEquals(1, GravityShuffle.countdownSeconds(20));
        assertEquals(1, GravityShuffle.countdownSeconds(1));
        assertEquals(0, GravityShuffle.countdownSeconds(0));
        assertEquals(0, GravityShuffle.countdownSeconds(-20));
    }

    @Test
    void pickIndexStaysInRangeAndNeverRepeatsPreviousWhenPossible() {
        int[] samples = {0, 1, 2, 7, 12345, -7, Integer.MAX_VALUE, Integer.MIN_VALUE};
        for (int size = 2; size <= 25; size++) {
            for (int previous = -1; previous < size; previous++) {
                for (int randomValue : samples) {
                    int picked = GravityShuffle.pickIndex(size, previous, randomValue);
                    assertTrue(picked >= 0 && picked < size);
                    if (previous >= 0 && previous < size) {
                        assertNotEquals(previous, picked);
                    }
                }
            }
        }
        assertEquals(0, GravityShuffle.pickIndex(1, 0, 42));
        assertEquals(-1, GravityShuffle.pickIndex(0, 0, 42));
    }

    @Test
    void shuffleDataSanitizesValuesAndClearsStoppedState() {
        GravityWorldData.ShuffleData stopped = GravityWorldData.ShuffleData.stopped();
        assertFalse(stopped.running());
        assertFalse(stopped.paused());
        assertEquals(300, stopped.intervalSeconds());
        assertEquals(0, stopped.ticksRemaining());
        assertEquals("", stopped.currentPreset());

        GravityWorldData.ShuffleData normalized =
                new GravityWorldData.ShuffleData(true, true, 0, -50, "  EARTH ");
        assertTrue(normalized.running());
        assertTrue(normalized.paused());
        assertEquals(1, normalized.intervalSeconds());
        assertEquals(0, normalized.ticksRemaining());
        assertEquals("earth", normalized.currentPreset());

        GravityWorldData.ShuffleData capped =
                new GravityWorldData.ShuffleData(true, false, 300, 9999999, "moon");
        assertEquals(6000, capped.ticksRemaining());

        GravityWorldData.ShuffleData notRunning =
                new GravityWorldData.ShuffleData(false, true, 300, 500, "mars");
        assertFalse(notRunning.running());
        assertFalse(notRunning.paused());
        assertEquals(0, notRunning.ticksRemaining());
        assertEquals("", notRunning.currentPreset());

        GravityWorldData.ShuffleData blankPreset =
                new GravityWorldData.ShuffleData(true, false, 300, 500, "  ");
        assertFalse(blankPreset.running());
        assertEquals(0, blankPreset.ticksRemaining());
        assertEquals("", blankPreset.currentPreset());
    }

    @Test
    void everyBuiltInPresetHasItsOwnColour() {
        Set<Integer> colours = new HashSet<>();
        for (String id : BUILT_IN_PRESETS) {
            int colour = GravityPresetDisplay.color(id);
            assertNotEquals(GravityPresetDisplay.FALLBACK_COLOR, colour, id);
            assertTrue(colours.add(colour), "duplicate colour for " + id);
            assertNotEquals("", GravityPresetDisplay.englishName(id));
        }
        assertEquals(BUILT_IN_PRESETS.size(), colours.size());
        assertEquals("earth", GravityPresetDisplay.normalize("  EARTH "));
        assertEquals("Earth", GravityPresetDisplay.englishName(" EARTH "));
        assertEquals("my_planet", GravityPresetDisplay.englishName("my_planet"));
        assertEquals(GravityPresetDisplay.FALLBACK_COLOR,
                GravityPresetDisplay.color("my_planet"));
        assertEquals(GravityPresetDisplay.FALLBACK_COLOR, GravityPresetDisplay.color(""));
    }

    @Test
    void changingIntervalRestartsCountdownAndPreservesPause() {
        GravityWorldData.ShuffleData running =
                new GravityWorldData.ShuffleData(true, false, 300, 1200, "moon");
        GravityWorldData.ShuffleData changed = running.withIntervalSeconds(45);
        assertEquals(45, changed.intervalSeconds());
        assertEquals(900, changed.ticksRemaining());
        assertEquals("moon", changed.currentPreset());
        assertTrue(changed.running());
        assertFalse(changed.paused());

        GravityWorldData.ShuffleData paused =
                new GravityWorldData.ShuffleData(true, true, 300, 500, "mars");
        GravityWorldData.ShuffleData pausedChanged = paused.withIntervalSeconds(999999);
        assertEquals(86400, pausedChanged.intervalSeconds());
        assertEquals(86400 * 20, pausedChanged.ticksRemaining());
        assertEquals("mars", pausedChanged.currentPreset());
        assertTrue(pausedChanged.paused());

        GravityWorldData.ShuffleData stopped =
                GravityWorldData.ShuffleData.stopped().withIntervalSeconds(60);
        assertFalse(stopped.running());
        assertEquals(300, stopped.intervalSeconds());
        assertEquals(0, stopped.ticksRemaining());
    }
}
