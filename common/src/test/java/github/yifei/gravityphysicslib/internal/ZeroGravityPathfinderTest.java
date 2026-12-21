package github.yifei.gravityphysicslib.internal;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZeroGravityPathfinderTest {
    @Test
    void findsStraightPathWithoutIncludingTheStartCell() {
        List<ZeroGravityPathfinder.Cell> path = ZeroGravityPathfinder.find(
                0, 0, 0, 3, 0, 0, 64, 16, (x, y, z) -> true);
        assertEquals(3, path.size());
        assertEquals(new ZeroGravityPathfinder.Cell(3, 0, 0), path.getLast());
        assertFalse(path.contains(new ZeroGravityPathfinder.Cell(0, 0, 0)));
    }

    @Test
    void detoursAroundACollisionWall() {
        Set<ZeroGravityPathfinder.Cell> wall = new HashSet<>();
        for (int y = -1; y <= 2; y++) {
            for (int z = -1; z <= 1; z++) {
                wall.add(new ZeroGravityPathfinder.Cell(2, y, z));
            }
        }
        List<ZeroGravityPathfinder.Cell> path = ZeroGravityPathfinder.find(
                0, 0, 0, 4, 0, 0, 128, 16,
                (x, y, z) -> !wall.contains(new ZeroGravityPathfinder.Cell(x, y, z)));
        assertFalse(path.isEmpty());
        assertEquals(new ZeroGravityPathfinder.Cell(4, 0, 0), path.getLast());
        assertTrue(path.size() > 4);
        for (ZeroGravityPathfinder.Cell cell : path) {
            assertFalse(wall.contains(cell));
            assertNotEquals(new ZeroGravityPathfinder.Cell(0, 0, 0), cell);
        }
        for (int i = 1; i < path.size(); i++) {
            ZeroGravityPathfinder.Cell previous = path.get(i - 1);
            ZeroGravityPathfinder.Cell current = path.get(i);
            int steps = Math.abs(previous.x() - current.x())
                    + Math.abs(previous.y() - current.y())
                    + Math.abs(previous.z() - current.z());
            assertEquals(1, steps);
        }
    }

    @Test
    void fallsBackToNearestPassableGoalAndHandlesUnreachableGoals() {
        List<ZeroGravityPathfinder.Cell> fallback = ZeroGravityPathfinder.find(
                0, 0, 0, 3, 0, 0, 64, 16, (x, y, z) -> !(x == 3 && y == 0 && z == 0));
        assertFalse(fallback.isEmpty());
        ZeroGravityPathfinder.Cell end = fallback.getLast();
        int distance = Math.abs(end.x() - 3) + Math.abs(end.y()) + Math.abs(end.z());
        assertEquals(1, distance);

        assertTrue(ZeroGravityPathfinder.find(
                0, 0, 0, 3, 0, 0, 64, 16, (x, y, z) -> false).isEmpty());
        assertTrue(ZeroGravityPathfinder.find(
                0, 0, 0, 30, 0, 0, 64, 8, (x, y, z) -> true).isEmpty());
        assertTrue(ZeroGravityPathfinder.find(
                0, 0, 0, 3, 0, 0, 1, 16, (x, y, z) -> true).isEmpty());
        assertTrue(ZeroGravityPathfinder.find(
                0, 0, 0, 3, 0, 0, 64, 16, null).isEmpty());
    }
}
