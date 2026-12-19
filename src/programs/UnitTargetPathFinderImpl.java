package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.UnitTargetPathFinder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** На поле можно сделать шаг в любую из восьми соседних клеток за один ход. */
public class UnitTargetPathFinderImpl implements UnitTargetPathFinder {
    private static final int WIDTH = 27;
    private static final int HEIGHT = 21;
    private static final int UNSEEN = -1;
    private static final int BLOCKED = -2;

    @Override
    public List<Edge> getTargetPath(Unit attackUnit, Unit targetUnit, List<Unit> existingUnitList) {
        if (!onBoard(attackUnit) || !onBoard(targetUnit)) {
            return List.of();
        }
        List<Unit> units = existingUnitList == null ? List.of() : existingUnitList;
        int sx = attackUnit.getxCoordinate();
        int sy = attackUnit.getyCoordinate();
        int tx = targetUnit.getxCoordinate();
        int ty = targetUnit.getyCoordinate();

        List<Edge> direct = directPath(sx, sy, tx, ty);
        if (isClear(direct, units)) {
            return direct;
        }
        return breadthFirstSearch(sy * WIDTH + sx, ty * WIDTH + tx, units);
    }

    // Сначала идём по диагонали, а по достижении одной из координат — вдоль оси.
    private static List<Edge> directPath(int x, int y, int tx, int ty) {
        int steps = Math.max(Math.abs(tx - x), Math.abs(ty - y));
        List<Edge> path = new ArrayList<>(steps + 1);
        path.add(new Edge(x, y));
        while (x != tx || y != ty) {
            x += Integer.compare(tx, x);
            y += Integer.compare(ty, y);
            path.add(new Edge(x, y));
        }
        return path;
    }

    private static boolean isClear(List<Edge> path, List<Unit> units) {
        Edge start = path.get(0);
        for (Unit unit : units) {
            if (!onBoard(unit) || !unit.isAlive()) {
                continue;
            }
            int x = unit.getxCoordinate();
            int y = unit.getyCoordinate();
            // На прямом пути номер шага равен расстоянию Чебышёва от старта.
            int step = Math.max(Math.abs(x - start.getX()), Math.abs(y - start.getY()));
            if (step > 0 && step < path.size() - 1) {
                Edge point = path.get(step);
                if (point.getX() == x && point.getY() == y) {
                    return false;
                }
            }
        }
        return true;
    }

    private static List<Edge> breadthFirstSearch(int start, int target, List<Unit> units) {
        int[] parent = new int[WIDTH * HEIGHT];
        Arrays.fill(parent, UNSEEN);
        for (Unit unit : units) {
            if (onBoard(unit) && unit.isAlive()) {
                parent[unit.getyCoordinate() * WIDTH + unit.getxCoordinate()] = BLOCKED;
            }
        }
        // Оба конца пути допустимы, даже когда они входят в список занятых клеток.
        parent[start] = start;
        parent[target] = UNSEEN;
        int[] queue = new int[parent.length];
        int head = 0;
        int tail = 0;
        queue[tail++] = start;
        while (head < tail) {
            int current = queue[head++];
            int x = current % WIDTH;
            int y = current / WIDTH;
            for (int ny = Math.max(0, y - 1); ny <= Math.min(HEIGHT - 1, y + 1); ny++) {
                for (int nx = Math.max(0, x - 1); nx <= Math.min(WIDTH - 1, x + 1); nx++) {
                    int next = ny * WIDTH + nx;
                    if (parent[next] != UNSEEN) {
                        continue;
                    }
                    parent[next] = current;
                    if (next == target) {
                        return restorePath(parent, start, target);
                    }
                    queue[tail++] = next;
                }
            }
        }
        return List.of();
    }

    private static List<Edge> restorePath(int[] parent, int start, int target) {
        List<Edge> path = new ArrayList<>();
        for (int cell = target; cell != start; cell = parent[cell]) {
            path.add(new Edge(cell % WIDTH, cell / WIDTH));
        }
        path.add(new Edge(start % WIDTH, start / WIDTH));
        Collections.reverse(path);
        return path;
    }

    private static boolean onBoard(Unit unit) {
        return unit != null && unit.getxCoordinate() >= 0 && unit.getxCoordinate() < WIDTH
                && unit.getyCoordinate() >= 0 && unit.getyCoordinate() < HEIGHT;
    }
}
