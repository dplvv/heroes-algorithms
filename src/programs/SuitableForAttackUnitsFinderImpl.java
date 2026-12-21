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
        int rowIndex = 0;
        for (List<Unit> row : unitsByRow) {
            if (row != null) {
                for (Unit unit : row) {
                    occupied[rowIndex] |= positionMask(unit);
                }
            }
            rowIndex++;
        }

        // Прикрывает только боец с тем же y в соседнем ряду со стороны противника.
        // У левой армии это x + 1, у правой — x - 1. Передний ряд всегда открыт.
        int direction = isLeftArmyTarget ? 1 : -1;
        rowIndex = 0;
        for (List<Unit> row : unitsByRow) {
            int adjacent = rowIndex + direction;
            int covered = adjacent >= 0 && adjacent < occupied.length ? occupied[adjacent] : 0;
            if (row != null) {
                for (Unit unit : row) {
                    int bit = positionMask(unit);
                    if (bit != 0 && (covered & bit) == 0) {
                        targets.add(unit);
                    }
                }
            }
            rowIndex++;
        }
        return targets;
    }

    private static int positionMask(Unit unit) {
        if (unit == null || !unit.isAlive()) {
            return 0;
        }
        int y = unit.getyCoordinate();
        return y >= 0 && y < HEIGHT ? 1 << y : 0;
    }
}
