package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnitTargetPathFinderImplTest {
    private static final int WIDTH = 27;
    private static final int HEIGHT = 21;
    private final UnitTargetPathFinderImpl finder = new UnitTargetPathFinderImpl();

    @Test
    void includesBothEndpointsAndAllowsDiagonalSteps() {
        Unit start = unit(1, 2);
        Unit end = unit(0, 0);
        verify(start, end, List.of(start, end), 2);
        verify(end, start, List.of(start, end), 2);
        verify(start, start, List.of(start), 0);
        verify(end, unit(1, 1), List.of(), 1);
        verify(unit(26, 0), unit(26, 20), List.of(), 20);
        verify(unit(26, 20), unit(0, 20), List.of(), 26);
    }

    @Test
    void everyPairOnAnEmptyBoardHasTheMinimumNumberOfSteps() {
        List<Unit> cells = new ArrayList<>(WIDTH * HEIGHT);
        for (int x = 0; x < WIDTH; x++) {
            for (int y = 0; y < HEIGHT; y++) {
                cells.add(unit(x, y));
            }
        }
        for (Unit start : cells) {
            for (Unit end : cells) {
                int dx = Math.abs(start.getxCoordinate() - end.getxCoordinate());
                int dy = Math.abs(start.getyCoordinate() - end.getyCoordinate());
                verify(start, end, List.of(), Math.max(dx, dy));
            }
        }
    }

    @Test
    void usesOnlyTheDirectRouteWhenTheBoardIsClear() {
        Unit start = unit(0, 0);
        Unit end = unit(26, 20);
        List<Edge> path = finder.getTargetPath(start, end, List.of(start, end));
        assertEquals(27, path.size());
        for (int step = 0; step < path.size(); step++) {
            assertPoint(path.get(step), step, Math.min(step, 20));
        }
        // Дейкстра извлекает как минимум все 26 × 21 клетки на расстоянии < 26.
        Reference reference = dijkstra(start, end, new boolean[WIDTH][HEIGHT]);
        assertEquals(path.size() - 1, reference.distance());
        assertTrue(reference.expanded() >= 26 * 21);
    }

    @Test
    void handlesSolidWallThenOpeningWithoutReusingOldState() {
        Unit start = unit(12, 0);
        Unit end = unit(14, 0);
        List<Unit> units = new ArrayList<>(List.of(start, end));
        for (int y = 0; y < HEIGHT; y++) {
            units.add(unit(13, y));
        }
        verify(start, end, units, -1);
        units.get(units.size() - 1).setAlive(false);
        verify(start, end, units, 40);
        units.get(2).setAlive(false);
        verify(start, end, units, 2);
    }

    @Test
    void findsTheShortestDetourAroundALivingUnit() {
        Unit start = unit(0, 0);
        Unit end = unit(2, 2);
        Unit blocker = unit(1, 1);
        List<Unit> units = List.of(start, blocker, end);
        verify(start, end, units, 3);
        blocker.setAlive(false);
        verify(start, end, units, 2);
    }

    @Test
    void cannotReachASurroundedTarget() {
        List<Unit> ring = new ArrayList<>();
        for (int x = 9; x <= 11; x++) {
            for (int y = 9; y <= 11; y++) {
                if (x != 10 || y != 10) {
                    ring.add(unit(x, y));
                }
            }
        }
        verify(unit(0, 0), unit(10, 10), ring, -1);
        verify(unit(10, 10), unit(0, 0), ring, -1);
    }

    @Test
    void rejectsEndpointsOutsideTheBoard() {
        Unit valid = unit(0, 0);
        for (Unit invalid : List.of(unit(-1, 0), unit(27, 0), unit(0, -1), unit(0, 21))) {
            assertTrue(finder.getTargetPath(valid, invalid, List.of()).isEmpty());
            assertTrue(finder.getTargetPath(invalid, valid, List.of()).isEmpty());
        }
    }

    @Test
    void agreesWithDijkstraOnSeededMapsOfDifferentDensity() {
        Random random = new Random(7102026L);
        for (int trial = 0; trial < 500; trial++) {
            Unit start = unit(random.nextInt(WIDTH), random.nextInt(HEIGHT));
            Unit end = unit(random.nextInt(WIDTH), random.nextInt(HEIGHT));
            List<Unit> units = new ArrayList<>(List.of(start, end));
            double density = (trial % 10) / 10.0;
            boolean[][] blocked = new boolean[WIDTH][HEIGHT];
            for (int x = 0; x < WIDTH; x++) {
                for (int y = 0; y < HEIGHT; y++) {
                    if (!at(start, x, y) && !at(end, x, y) && random.nextDouble() < density) {
                        Unit obstacle = unit(x, y);
                        obstacle.setAlive(random.nextInt(10) != 0);
                        blocked[x][y] = obstacle.isAlive();
                        units.add(obstacle);
                    }
                }
            }
            verify(start, end, units, dijkstra(start, end, blocked).distance());
        }
    }

    private void verify(Unit start, Unit end, List<Unit> units, int distance) {
        List<Edge> path = finder.getTargetPath(start, end, units);
        assertEquals(distance + 1, path.size());
        if (distance < 0) {
            return;
        }
        assertPoint(path.get(0), start.getxCoordinate(), start.getyCoordinate());
        assertPoint(path.get(distance), end.getxCoordinate(), end.getyCoordinate());
        boolean[][] occupied = new boolean[WIDTH][HEIGHT];
        for (Unit unit : units) {
            if (unit.isAlive() && unit != start && unit != end) {
                occupied[unit.getxCoordinate()][unit.getyCoordinate()] = true;
            }
        }
        for (int i = 1; i < path.size(); i++) {
            Edge from = path.get(i - 1);
            int x = path.get(i).getX();
            int y = path.get(i).getY();
            assertTrue(x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT);
            assertFalse(occupied[x][y]);
            assertEquals(1, Math.max(Math.abs(x - from.getX()), Math.abs(y - from.getY())));
        }
    }

    // Эталон хранит расстояния отдельно от препятствий и обходит поле через очередь с приоритетом.
    private static Reference dijkstra(Unit start, Unit end, boolean[][] blocked) {
        record Node(int x, int y, int distance) {}
        PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparingInt(Node::distance));
        int[][] best = new int[WIDTH][HEIGHT];
        for (int[] column : best) {
            Arrays.fill(column, Integer.MAX_VALUE);
        }
        best[start.getxCoordinate()][start.getyCoordinate()] = 0;
        queue.add(new Node(start.getxCoordinate(), start.getyCoordinate(), 0));
        int expanded = 0;
        while (!queue.isEmpty()) {
            Node node = queue.remove();
            if (node.distance() != best[node.x()][node.y()]) {
                continue;
            }
            if (at(end, node.x(), node.y())) {
                return new Reference(node.distance(), expanded);
            }
            expanded++;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    int x = node.x() + dx;
                    int y = node.y() + dy;
                    if (x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT && !blocked[x][y]
                            && best[x][y] > node.distance() + 1) {
                        best[x][y] = node.distance() + 1;
                        queue.add(new Node(x, y, best[x][y]));
                    }
                }
            }
        }
        return new Reference(-1, expanded);
    }

    private record Reference(int distance, int expanded) {}

    private static boolean at(Unit unit, int x, int y) {
        return unit.getxCoordinate() == x && unit.getyCoordinate() == y;
    }

    private static void assertPoint(Edge point, int x, int y) {
        assertEquals(x, point.getX());
        assertEquals(y, point.getY());
    }

    private static Unit unit(int x, int y) {
        return new Unit("u" + x + "-" + y, "Knight", 10, 3, 5, "Melee", Map.of(), Map.of(), x, y);
    }
}
