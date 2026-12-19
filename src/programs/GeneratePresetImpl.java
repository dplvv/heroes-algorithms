package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.GeneratePreset;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GeneratePresetImpl implements GeneratePreset {
    private static final int TYPE_LIMIT = 11;
    private static final int COLUMNS = 3;
    private static final int HEIGHT = 21;
    private static final int FRONT = HEIGHT / 3 * 2;
    private static final int MIDDLE_END = FRONT + HEIGHT;
    private static final int REAR_END = MIDDLE_END + HEIGHT;

    @Override
    public Army generate(List<Unit> unitList, int maxPoints) {
        Army army = new Army();
        if (unitList == null || maxPoints <= 0) {
            return army;
        }
        List<Unit> candidates = new ArrayList<>();
        for (Unit unit : unitList) {
            if (unit != null && unit.getUnitType() != null && !unit.getUnitType().isBlank()
                    && unit.getCost() > 0 && unit.getCost() <= maxPoints && unit.getHealth() > 0) {
                candidates.add(unit);
            }
        }
        candidates.sort(GeneratePresetImpl::byEfficiency);

        // Один расчёт на тип вместо поиска следующего бойца после каждой покупки.
        Set<String> recruited = new HashSet<>();
        List<Unit> units = army.getUnits();
        int remaining = maxPoints;
        for (Unit model : candidates) {
            int free = COLUMNS * HEIGHT - units.size();
            if (free == 0 || remaining == 0) {
                break;
            }
            if (model.getCost() > remaining || !recruited.add(model.getUnitType())) {
                continue;
            }
            int count = Math.min(Math.min(TYPE_LIMIT, free), remaining / model.getCost());
            for (int number = 1; number <= count; number++) {
                units.add(recruit(model, number, units.size()));
            }
            remaining -= count * model.getCost();
        }
        army.setPoints(maxPoints - remaining);
        return army;
    }

    private static int byEfficiency(Unit a, Unit b) {
        // Сравниваем дроби точно. Произведение двух положительных int помещается в long.
        int attack = Long.compare((long) b.getBaseAttack() * a.getCost(),
                                  (long) a.getBaseAttack() * b.getCost());
        if (attack != 0) {
            return attack;
        }
        int health = Long.compare((long) b.getHealth() * a.getCost(),
                                  (long) a.getHealth() * b.getCost());
        return health != 0 ? health : Integer.compare(b.getBaseAttack(), a.getBaseAttack());
    }

    private static Unit recruit(Unit model, int number, int slot) {
        int x;
        int y;
        if (slot < FRONT) {
            // В каждой тройке позиций оставляем среднюю для прохода из второй колонны.
            x = 2;
            y = (3 * slot + 1) / 2;
        } else if (slot < MIDDLE_END) {
            x = 1;
            y = slot - FRONT;
        } else if (slot < REAR_END) {
            // Шаг 2 обходит все 21 позиции тыла без повторов.
            x = 0;
            y = 2 * (slot - MIDDLE_END) % HEIGHT;
        } else {
            // Для расширенного набора типов можно занять и семь оставшихся клеток.
            x = 2;
            y = 1 + 3 * (slot - REAR_END);
        }
        String type = model.getUnitType();
        return new Unit(type + " " + number, type, model.getHealth(), model.getBaseAttack(),
                model.getCost(), model.getAttackType(), copy(model.getAttackBonuses()),
                copy(model.getDefenceBonuses()), x, y);
    }

    private static Map<String, Double> copy(Map<String, Double> bonuses) {
        return bonuses == null ? new HashMap<>() : new HashMap<>(bonuses);
    }
}
