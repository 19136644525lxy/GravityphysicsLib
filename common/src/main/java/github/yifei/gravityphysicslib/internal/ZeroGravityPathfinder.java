package github.yifei.gravityphysicslib.internal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Small bounded 3D A* grid used by zero-gravity mobs. The world-specific
 * collision check is injected as a {@link Passability} callback so the search
 * can be unit tested without a Minecraft bootstrap.
 */
public final class ZeroGravityPathfinder {
    private static final int[][] NEIGHBOURS = {
            {1, 0, 0}, {-1, 0, 0},
            {0, 1, 0}, {0, -1, 0},
            {0, 0, 1}, {0, 0, -1}
    };

    private ZeroGravityPathfinder() {
    }

    @FunctionalInterface
    public interface Passability {
        boolean isPassable(int x, int y, int z);
    }

    public record Cell(int x, int y, int z) {
    }

    /**
     * Finds a path of block cells from start to goal, excluding the start cell
     * and including the goal (or nearest reachable passable cell). Returns an
     * empty list when the goal is unreachable within the limits.
     */
    public static List<Cell> find(int startX, int startY, int startZ,
                                  int goalX, int goalY, int goalZ,
                                  int maxNodes, int maxDistance, Passability passability) {
        if (passability == null || maxNodes <= 0 || maxDistance <= 0) {
            return List.of();
        }
        double dx = goalX - startX;
        double dy = goalY - startY;
        double dz = goalZ - startZ;
        if (dx * dx + dy * dy + dz * dz > (double) maxDistance * maxDistance) {
            return List.of();
        }
        Cell start = new Cell(startX, startY, startZ);
        Cell goal = findGoalCell(goalX, goalY, goalZ, passability);
        if (goal == null) {
            return List.of();
        }
        if (start.equals(goal)) {
            return List.of(goal);
        }

        Map<Cell, Double> bestCost = new HashMap<>();
        Map<Cell, Cell> cameFrom = new HashMap<>();
        Set<Cell> closed = new HashSet<>();
        PriorityQueue<Node> open = new PriorityQueue<>(
                Comparator.comparingDouble(Node::f).thenComparingInt(Node::y)
                        .thenComparingInt(Node::z).thenComparingInt(Node::x));
        bestCost.put(start, 0.0);
        open.add(new Node(start.x, start.y, start.z, 0.0, heuristic(start, goal)));
        int expanded = 0;
        while (!open.isEmpty()) {
            Node current = open.poll();
            Cell cell = new Cell(current.x, current.y, current.z);
            if (!closed.add(cell)) {
                continue;
            }
            if (cell.equals(goal)) {
                return reconstruct(cameFrom, cell);
            }
            if (++expanded > maxNodes) {
                return List.of();
            }
            for (int[] offset : NEIGHBOURS) {
                int nx = cell.x() + offset[0];
                int ny = cell.y() + offset[1];
                int nz = cell.z() + offset[2];
                Cell next = new Cell(nx, ny, nz);
                if (closed.contains(next) || !passability.isPassable(nx, ny, nz)) {
                    continue;
                }
                double g = current.g() + 1.0;
                Double old = bestCost.get(next);
                if (old != null && old <= g) {
                    continue;
                }
                bestCost.put(next, g);
                cameFrom.put(next, cell);
                open.add(new Node(nx, ny, nz, g, g + heuristic(next, goal)));
            }
        }
        return List.of();
    }

    private static Cell findGoalCell(int goalX, int goalY, int goalZ, Passability passability) {
        if (passability.isPassable(goalX, goalY, goalZ)) {
            return new Cell(goalX, goalY, goalZ);
        }
        Cell best = null;
        double bestSqr = Double.MAX_VALUE;
        for (int ox = -2; ox <= 2; ox++) {
            for (int oy = -2; oy <= 2; oy++) {
                for (int oz = -2; oz <= 2; oz++) {
                    if (ox == 0 && oy == 0 && oz == 0) {
                        continue;
                    }
                    if (!passability.isPassable(goalX + ox, goalY + oy, goalZ + oz)) {
                        continue;
                    }
                    double distance = ox * ox + oy * oy + oz * oz;
                    if (distance < bestSqr) {
                        bestSqr = distance;
                        best = new Cell(goalX + ox, goalY + oy, goalZ + oz);
                    }
                }
            }
        }
        return best;
    }

    private static List<Cell> reconstruct(Map<Cell, Cell> cameFrom, Cell goal) {
        ArrayList<Cell> path = new ArrayList<>();
        Cell current = goal;
        path.add(current);
        while (true) {
            Cell previous = cameFrom.get(current);
            if (previous == null) {
                break;
            }
            current = previous;
            if (cameFrom.get(current) == null) {
                break; // exclude the start cell
            }
            path.add(current);
        }
        Collections.reverse(path);
        return List.copyOf(path);
    }

    private static double heuristic(Cell from, Cell to) {
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double dz = to.z() - from.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private record Node(int x, int y, int z, double g, double f) {
    }
}
