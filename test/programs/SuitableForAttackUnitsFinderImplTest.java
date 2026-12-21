package programs;

import com.battle.heroes.army.Unit;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SuitableForAttackUnitsFinderImplTest {
    private final SuitableForAttackUnitsFinderImpl finder = new SuitableForAttackUnitsFinderImpl();

    @Test
    void attackingLeftArmyChecksNextRowAtTheSameY() {
        Unit rear = unit(0, 5);
        Unit guard = unit(1, 5);
        Unit neighbour = unit(1, 6);
        List<List<Unit>> rows = List.of(List.of(rear), List.of(guard, neighbour), List.of());

        assertEquals(List.of(guard, neighbour), finder.getSuitableUnits(rows, true));
        guard.setAlive(false);
        assertEquals(List.of(rear, neighbour), finder.getSuitableUnits(rows, true));
    }

    @Test
    void attackingRightArmyChecksPreviousRowAtTheSameY() {
        Unit front = unit(24, 5);
        Unit middle = unit(25, 5);
        Unit rear = unit(26, 5);
        List<List<Unit>> rows = List.of(List.of(front), List.of(middle), List.of(rear));

        assertEquals(List.of(front), finder.getSuitableUnits(rows, false));
        front.setAlive(false);
        assertEquals(List.of(middle), finder.getSuitableUnits(rows, false));
        middle.setAlive(false);
        assertEquals(List.of(rear), finder.getSuitableUnits(rows, false));
    }

    @Test
    void bothEdgesOfTheBoardUseOnlyDirectCover() {
        for (boolean left : List.of(true, false)) {
            int x = left ? 0 : 24;
            Unit low = unit(x + 1, 0);
            Unit high = unit(x + 1, 20);
            Unit cover = unit(left ? 2 : 24, 20);
            Unit diagonal = unit(left ? 2 : 24, 1);
            List<Unit> front = List.of(cover, diagonal);
            List<Unit> middle = List.of(high, low);
            List<List<Unit>> rows = left
                    ? List.of(List.of(), middle, front)
                    : List.of(front, middle, List.of());
            List<Unit> expected = left ? List.of(low, cover, diagonal) : List.of(cover, diagonal, low);
            assertEquals(expected, finder.getSuitableUnits(rows, left));
        }
    }

    @Test
    void emptyRowsAndDeadUnitsGiveNoTargets() {
        Unit corpse = unit(1, 7);
        corpse.setAlive(false);
        List<List<Unit>> rows = Arrays.asList(null, Arrays.asList(corpse, null), List.of());
        assertTrue(finder.getSuitableUnits(rows, true).isEmpty());
        assertTrue(finder.getSuitableUnits(null, false).isEmpty());
        assertTrue(finder.getSuitableUnits(List.of(), true).isEmpty());
    }

    @Test
    void nullRowDoesNotCollapseTheGapBetweenTwoLiveRows() {
        Unit front = unit(24, 0);
        Unit rear = unit(26, 0);
        List<List<Unit>> rows = Arrays.asList(List.of(front), null, List.of(rear));
        assertEquals(List.of(front, rear), finder.getSuitableUnits(rows, false));
    }

    @Test
    void gameCanShuffleResultWithoutModifyingArmy() {
        List<Unit> row = List.of(unit(26, 6), unit(26, 20));
        List<Unit> result = finder.getSuitableUnits(List.of(row), false);
        Collections.swap(result, 0, 1);
        assertEquals(List.of(row.get(1), row.get(0)), result);
        assertEquals(row, finder.getSuitableUnits(List.of(row), false));
    }

    @Test
    void unitsInOneRowNeverCoverOneAnother() {
        for (boolean left : List.of(true, false)) {
            for (int mask = 0; mask < 256; mask++) {
                List<Unit> row = new LinkedList<>();
                for (int i = 0; i < 8; i++) {
                    if ((mask & (1 << i)) != 0) {
                        row.add(unit(left ? 1 : 25, left ? i : 20 - i));
                    }
                }
                List<List<Unit>> rows = List.of(List.of(), row, List.of());
                assertEquals(row, finder.getSuitableUnits(rows, left));
            }
        }
    }

    @Test
    void aWallBeyondAnEmptyRowIsNotImmediateCover() {
        List<Unit> front = new ArrayList<>();
        for (int y = 0; y < 21; y++) {
            front.add(unit(2, y));
        }
        Unit archer = unit(0, 10);
        List<List<Unit>> rows = List.of(List.of(archer), List.of(), front);
        List<Unit> expected = new ArrayList<>();
        expected.add(archer);
        expected.addAll(front);
        assertEquals(expected, finder.getSuitableUnits(rows, true));
    }

    @Test
    void allThreeByThreeFormationsOnBothSidesMatchPairwiseCheck() {
        for (boolean left : List.of(true, false)) {
            for (int mask = 0; mask < 512; mask++) {
                List<List<Unit>> rows = new LinkedList<>();
                for (int row = 0; row < 3; row++) {
                    List<Unit> units = new LinkedList<>();
                    for (int i = 0; i < 3; i++) {
                        if ((mask & (1 << (3 * row + i))) != 0) {
                            units.add(unit((left ? 0 : 24) + row, 5 + i));
                        }
                    }
                    rows.add(units);
                }
                assertEquals(pairwiseTargets(rows, left), finder.getSuitableUnits(rows, left),
                        "left=" + left + ", mask=" + mask);
            }
        }
    }

    @Test
    void shuffledRowsMatchPairwiseCheckAtEveryOccupancy() {
        Random random = new Random(19122026L);
        List<Integer> positions = new ArrayList<>();
        for (int i = 0; i < 63; i++) {
            positions.add(i);
        }
        for (boolean left : List.of(true, false)) {
            for (int trial = 0; trial < 512; trial++) {
                int alive = trial % 64;
                Collections.shuffle(positions, random);
                List<List<Unit>> rows = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
                for (int i = 0; i < positions.size(); i++) {
                    int row = positions.get(i) / 21;
                    int x = (left ? 0 : 24) + row;
                    int y = positions.get(i) % 21;
                    Unit fighter = unit(x, y);
                    fighter.setAlive(i < alive);
                    rows.get(row).add(fighter);
                }
                assertEquals(pairwiseTargets(rows, left), finder.getSuitableUnits(rows, left),
                        "left=" + left + ", trial=" + trial + ", alive=" + alive);
            }
        }
    }

    // Сравниваем координаты самих бойцов без индексов рядов и битовых масок.
    private static List<Unit> pairwiseTargets(List<List<Unit>> rows, boolean left) {
        List<Unit> live = rows.stream().flatMap(List::stream).filter(Unit::isAlive).toList();
        List<Unit> expected = new ArrayList<>();
        for (Unit fighter : live) {
            int adjacentX = fighter.getxCoordinate() + (left ? 1 : -1);
            boolean covered = live.stream().anyMatch(other -> other.getxCoordinate() == adjacentX
                    && other.getyCoordinate() == fighter.getyCoordinate());
            if (!covered) {
                expected.add(fighter);
            }
        }
        return expected;
    }

    private static Unit unit(int x, int y) {
        return new Unit("Knight 1", "Knight", 30, 5, 50, "Close combat",
                Map.of(), Map.of(), x, y);
    }
}
