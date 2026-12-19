package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.SuitableForAttackUnitsFinder;

import java.util.ArrayList;
import java.util.List;

public class SuitableForAttackUnitsFinderImpl implements SuitableForAttackUnitsFinder {
    private static final int HEIGHT = 21;

    @Override
    public List<Unit> getSuitableUnits(List<List<Unit>> unitsByRow, boolean isLeftArmyTarget) {
        // Программы игры вызывают Collections.shuffle, поэтому результат должен быть изменяемым.
        List<Unit> targets = new ArrayList<>();
        if (unitsByRow == null || unitsByRow.isEmpty()) {
            return targets;
        }

        // Игра передаёт ряды в порядке возрастания x. Бит y обозначает живого бойца.
        int[] occupied = new int[unitsByRow.size()];
        int x = 0;
        for (List<Unit> row : unitsByRow) {
            if (row != null) {
                for (Unit unit : row) {
                    if (present(unit)) {
                        occupied[x] |= 1 << unit.getyCoordinate();
                    }
                }
            }
            x++;
        }
        int front = isLeftArmyTarget ? occupied.length - 1 : 0;
        int[] reachable = exposedCells(occupied, front);
        x = 0;
        for (List<Unit> row : unitsByRow) {
            // Слева прикрывает сосед y-1, справа — y+1. Сдвиг помечает прикрытые позиции.
            int covered = isLeftArmyTarget ? occupied[x] << 1 : occupied[x] >>> 1;
            int eligible = reachable[x] & ~covered;
            if (row != null) {
                for (Unit unit : row) {
                    if (present(unit) && (eligible & (1 << unit.getyCoordinate())) != 0) {
                        targets.add(unit);
                    }
                }
            }
            x++;
        }
        return targets;
    }

    // Из свободного центра поля можно войти в любую клетку переднего ряда.
    // Дальше идём только по свободным клеткам, но отмечаем и первых встреченных бойцов.
    private static int[] exposedCells(int[] occupied, int front) {
        int[] seen = new int[occupied.length];
        int[] queue = new int[occupied.length * HEIGHT];
        int tail = 0;
        for (int y = 0; y < HEIGHT; y++) {
            seen[front] |= 1 << y;
            if ((occupied[front] & (1 << y)) == 0) {
                queue[tail++] = front * HEIGHT + y;
            }
        }
        for (int head = 0; head < tail; head++) {
            int x = queue[head] / HEIGHT;
            int y = queue[head] % HEIGHT;
            for (int nx = Math.max(0, x - 1); nx <= Math.min(occupied.length - 1, x + 1); nx++) {
                for (int ny = Math.max(0, y - 1); ny <= Math.min(HEIGHT - 1, y + 1); ny++) {
                    int bit = 1 << ny;
                    if ((seen[nx] & bit) != 0) {
                        continue;
                    }
                    seen[nx] |= bit;
                    if ((occupied[nx] & bit) == 0) {
                        queue[tail++] = nx * HEIGHT + ny;
                    }
                }
            }
        }
        return seen;
    }

    private static boolean present(Unit unit) {
        return unit != null && unit.isAlive()
                && unit.getyCoordinate() >= 0 && unit.getyCoordinate() < HEIGHT;
    }
}
