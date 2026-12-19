package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeneratePresetImplTest {
    private final GeneratePresetImpl generator = new GeneratePresetImpl();

    private static Unit model(String type, int hp, int attack, int price) {
        return new Unit(type, type, hp, attack, price,
                type.equals("Archer") ? "Ranged combat" : "Close combat",
                Map.of(), Map.of(), -1, -1);
    }

    private static List<Unit> catalog() {
        return List.of(model("Archer", 10, 2, 20), model("Knight", 30, 5, 50),
                model("Pikeman", 15, 3, 30), model("Swordsman", 20, 4, 40));
    }

    @Test
    void fullPresetAttainsBothUpperBoundsRegardlessOfInputOrder() {
        assertEquals(24, verifyOrders(new ArrayList<>(catalog()), 0));
    }

    private int verifyOrders(List<Unit> models, int fixed) {
        if (fixed == models.size()) {
            List<Unit> before = List.copyOf(models);
            Army army = generator.generate(models, 1500);
            assertEquals(before, models);
            assertEquals(1500, army.getPoints());
            assertEquals(Map.of("Knight", 11, "Swordsman", 11, "Pikeman", 11, "Archer", 9),
                    checkLimits(army, 1500));
            assertEquals(150, army.getUnits().stream().mapToInt(Unit::getBaseAttack).sum());
            assertEquals(805, army.getUnits().stream().mapToInt(Unit::getHealth).sum());
            return 1;
        }
        int orders = 0;
        for (int i = fixed; i < models.size(); i++) {
            Collections.swap(models, fixed, i);
            orders += verifyOrders(models, fixed + 1);
            Collections.swap(models, fixed, i);
        }
        return orders;
    }

    @Test
    void noAffordableCompositionBeatsThePresetOnAttackOrHealth() {
        Army army = generator.generate(catalog(), 1500);
        int bestAttack = 0;
        int bestHealth = 0;
        // Полный перебор по игровым характеристикам не использует приоритеты генератора.
        for (int knights = 0; knights <= 11; knights++) {
            for (int swords = 0; swords <= 11; swords++) {
                for (int pikes = 0; pikes <= 11; pikes++) {
                    for (int archers = 0; archers <= 11; archers++) {
                        int cost = 50 * knights + 40 * swords + 30 * pikes + 20 * archers;
                        if (cost <= 1500) {
                            int attack = 5 * knights + 4 * swords + 3 * pikes + 2 * archers;
                            int health = 30 * knights + 20 * swords + 15 * pikes + 10 * archers;
                            bestAttack = Math.max(bestAttack, attack);
                            bestHealth = Math.max(bestHealth, health);
                        }
                    }
                }
            }
        }
        assertEquals(bestAttack, army.getUnits().stream().mapToInt(Unit::getBaseAttack).sum());
        assertEquals(bestHealth, army.getUnits().stream().mapToInt(Unit::getHealth).sum());
    }

    @Test
    void batchRecruitmentReadsPricesLessOftenThanScanningTheCatalogForEachSlot() {
        int[] reads = {0};
        List<Unit> models = new ArrayList<>();
        for (Unit u : catalog()) {
            models.add(new Unit(u.getName(), u.getUnitType(), u.getHealth(), u.getBaseAttack(),
                    u.getCost(), u.getAttackType(), Map.of(), Map.of(), -1, -1) {
                @Override
                public int getCost() {
                    reads[0]++;
                    return super.getCost();
                }
            });
        }
        Army army = generator.generate(models, 1500);
        assertEquals(42, army.getUnits().size());
        int fullScans = army.getUnits().size() * models.size();
        assertTrue(reads[0] < fullScans, "Число обращений к ценам — " + reads[0]);
        System.out.printf("Чтений цены при наборе — %d, при полном переборе — %d%n", reads[0], fullScans);
    }

    @Test
    void meleeFightersHaveAnExitFromTheStartingFormation() {
        Army army = generator.generate(catalog(), 1500);
        Unit opponent = model("Knight", 30, 5, 50);
        opponent.setxCoordinate(25);
        opponent.setyCoordinate(10);
        var finder = new UnitTargetPathFinderImpl();
        for (Unit unit : army.getUnits()) {
            if (unit.getAttackType().equals("Close combat")) {
                assertFalse(finder.getTargetPath(unit, opponent, army.getUnits()).isEmpty(),
                        unit.getName());
            }
        }
    }

    @Test
    void everyBudgetThroughTheGameLimitIsRespected() {
        List<Unit> models = catalog();
        for (int budget = 0; budget <= 1500; budget++) {
            Army army = generator.generate(models, budget);
            Map<String, Integer> counts = checkLimits(army, budget);
            for (Unit model : models) {
                assertTrue(counts.getOrDefault(model.getUnitType(), 0) == 11
                        || model.getCost() > budget - army.getPoints());
            }
        }
    }

    @Test
    void attackPerPointTakesPriorityAndHealthBreaksTies() {
        Unit sturdy = model("A", 500, 4, 20);
        Unit fast = model("B", 1, 5, 20);
        Unit betterHealth = model("C", 100, 10, 40);
        Unit strongest = model("D", 1, 15, 100);
        Army result = generator.generate(List.of(sturdy, fast, betterHealth, strongest), 100);
        assertEquals(List.of("C 1", "C 2", "B 1"),
                result.getUnits().stream().map(Unit::getName).toList());
        assertEquals(100, result.getPoints());
    }

    @Test
    void fractionsAreComparedWithoutIntOverflowOrFloatingPointRounding() {
        int max = Integer.MAX_VALUE;
        Unit lower = model("A", 100, max - 2, max - 1);
        Unit higher = model("B", 1, max - 1, max);
        Army army = generator.generate(List.of(lower, higher), max);
        assertEquals("B", army.getUnits().get(0).getUnitType());
        assertEquals(max, army.getPoints());
    }

    @Test
    void eachRecruitOwnsItsStateAndBonuses() {
        Unit original = model("Knight", 30, 5, 50);
        original.setAttackBonuses(Map.of("Archer", 1.5));
        original.setDefenceBonuses(Map.of("Pikeman", 0.8));
        List<Unit> pair = generator.generate(List.of(original), 100).getUnits();
        Unit first = pair.get(0);
        Unit second = pair.get(1);
        assertNotSame(first, original);
        assertNotSame(first, second);
        assertEquals(original.getAttackType(), first.getAttackType());
        assertEquals(original.getAttackBonuses(), first.getAttackBonuses());
        assertEquals(original.getDefenceBonuses(), first.getDefenceBonuses());
        first.getAttackBonuses().clear();
        first.getDefenceBonuses().clear();
        first.setAlive(false);
        assertTrue(second.isAlive() && original.isAlive());
        assertEquals(Map.of("Archer", 1.5), second.getAttackBonuses());
        assertEquals(Map.of("Pikeman", 0.8), second.getDefenceBonuses());
        assertEquals(-1, original.getxCoordinate());
    }

    @Test
    void duplicateTemplatesDoNotMultiplyTheLimitAndUnaffordableTypesAreSkipped() {
        Unit strong = model("A", 10, 10, 10);
        Unit cheap = model("B", 1, 1, 4);
        Army result = generator.generate(List.of(strong, strong, cheap), 123);
        assertEquals(Map.of("A", 11, "B", 3), checkLimits(result, 123));
        assertEquals(122, result.getPoints());
    }

    @Test
    void emptyAndInvalidInputsGiveAnEmptyArmy() {
        for (int budget : new int[]{-1, 0, 19}) {
            assertTrue(generator.generate(catalog(), budget).getUnits().isEmpty());
        }
        assertTrue(generator.generate(null, 1500).getUnits().isEmpty());
        assertEquals(0, generator.generate(List.of(), 1500).getPoints());
        assertTrue(generator.generate(List.of(model("A", 1, 10, 0),
                model("B", 1, 10, -5)), 10).getUnits().isEmpty());
    }

    @Test
    void stopsAtBoardCapacityEvenWithAnExtendedCatalog() {
        List<Unit> models = new ArrayList<>();
        for (int i = 1; i <= 100; i++) {
            models.add(model("Type" + i, 20, i, 1));
        }
        Army army = generator.generate(models, Integer.MAX_VALUE);
        assertEquals(63, army.getUnits().size());
        checkLimits(army, Integer.MAX_VALUE);
    }

    private static Map<String, Integer> checkLimits(Army army, int budget) {
        Map<String, Integer> counts = new HashMap<>();
        Set<String> names = new HashSet<>();
        Set<Integer> cells = new HashSet<>();
        long cost = 0;
        for (Unit unit : army.getUnits()) {
            assertTrue(unit.isAlive());
            assertTrue(counts.merge(unit.getUnitType(), 1, Integer::sum) <= 11);
            assertTrue(names.add(unit.getName()));
            int x = unit.getxCoordinate();
            int y = unit.getyCoordinate();
            assertTrue(x >= 0 && x < 3 && y >= 0 && y < 21);
            assertTrue(cells.add(x * 21 + y));
            cost += unit.getCost();
        }
        assertTrue(cost <= budget);
        assertEquals(cost, army.getPoints());
        return counts;
    }
}
