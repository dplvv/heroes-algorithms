package programs;

import com.battle.heroes.army.Unit;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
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
    void onlyImmediateLiveNeighboursInTheSameRowProvideCover() {
        Unit front = unit(0, 0);
        Unit middle = unit(0, 1);
        Unit back = unit(0, 2);
        Unit separated = unit(0, 4);
        Unit otherRow = unit(1, 3);
        List<List<Unit>> rows = List.of(List.of(middle, back, separated, front),
                List.of(otherRow), List.of());

        assertEquals(List.of(separated, front, otherRow), finder.getSuitableUnits(rows, true));
        middle.setAlive(false);
        assertEquals(List.of(back, separated, front, otherRow), finder.getSuitableUnits(rows, true));
    }

    @Test
    void rightArmyIsCheckedFromTheOppositeEnd() {
        Unit a = unit(24, 19);
        Unit b = unit(24, 20);
        Unit c = unit(26, 19);
        List<List<Unit>> rows = List.of(List.of(a, b), List.of(), List.of(c));

        assertEquals(List.of(b, c), finder.getSuitableUnits(rows, false));
        b.setAlive(false);
        assertEquals(List.of(a, c), finder.getSuitableUnits(rows, false));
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
    void gameCanShuffleResultWithoutModifyingArmy() {
        List<Unit> row = List.of(unit(26, 6), unit(26, 20));
        List<Unit> result = finder.getSuitableUnits(List.of(row), false);
        Collections.swap(result, 0, 1);
        assertEquals(List.of(row.get(1), row.get(0)), result);
        assertEquals(row, finder.getSuitableUnits(List.of(row), false));
    }

    @Test
    void allPatternsOfEightPositionsMatchIndependentPairwiseCheck() {
        for (boolean left : List.of(true, false)) {
            for (int mask = 0; mask < 256; mask++) {
                List<Unit> row = new LinkedList<>();
                for (int i = 0; i < 8; i++) {
                    if ((mask & (1 << i)) != 0) {
                        row.add(unit(left ? 2 : 25, left ? i : 20 - i));
                    }
                }
                List<Unit> expected = new ArrayList<>();
                for (Unit candidate : row) {
                    int neighbour = candidate.getyCoordinate() + (left ? -1 : 1);
                    if (row.stream().noneMatch(u -> u.getyCoordinate() == neighbour)) {
                        expected.add(candidate);
                    }
                }
                assertEquals(expected, finder.getSuitableUnits(List.of(row), left));
            }
        }
    }

    @Test
    void cornerBehindAClosedSquareOnlyOpensAfterAUnitDies() {
        for (boolean left : List.of(true, false)) {
            int rear = left ? 0 : 26;
            int edge = left ? 0 : 20;
            int dy = left ? 1 : -1;
            Unit corner = unit(rear, edge);
            Unit flank = unit(rear, edge + dy);
            Unit guard = unit(rear + dy, edge);
            Unit diagonal = unit(rear + dy, edge + dy);
            List<List<Unit>> rows = new ArrayList<>(List.of(
                    List.of(corner, flank), List.of(guard, diagonal), List.of()));
            if (!left) {
                Collections.reverse(rows);
            }
            assertEquals(List.of(guard), finder.getSuitableUnits(rows, left));
            diagonal.setAlive(false);
            assertEquals(left ? List.of(corner, guard) : List.of(guard, corner),
                    finder.getSuitableUnits(rows, left));
        }
    }

    @Test
    void aCompleteWallScreensTheRearEvenIfItIsNotAdjacentToIt() {
        List<Unit> front = new ArrayList<>();
        for (int y = 0; y < 21; y++) {
            front.add(unit(2, y));
        }
        Unit archer = unit(0, 10);
        List<List<Unit>> rows = List.of(List.of(archer), List.of(), front);
        assertEquals(List.of(front.get(0)), finder.getSuitableUnits(rows, true));
        front.get(20).setAlive(false);
        assertEquals(List.of(archer, front.get(0)), finder.getSuitableUnits(rows, true));
    }

    @Test
    void threeRowsMatchFullBoardSearchAtEveryOccupancy() {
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
                boolean[][] occupied = new boolean[27][21];
                for (int i = 0; i < positions.size(); i++) {
                    int row = positions.get(i) / 21;
                    int x = (left ? 0 : 24) + row;
                    int y = positions.get(i) % 21;
                    Unit fighter = unit(x, y);
                    fighter.setAlive(i < alive);
                    rows.get(row).add(fighter);
                    occupied[x][y] = fighter.isAlive();
                }

                boolean[][] reachable = searchFromCentre(occupied);
                List<Unit> expected = new ArrayList<>();
                for (List<Unit> row : rows) {
                    for (Unit fighter : row) {
                        int x = fighter.getxCoordinate();
                        int y = fighter.getyCoordinate();
                        int neighbour = y + (left ? -1 : 1);
                        boolean covered = neighbour >= 0 && neighbour < 21 && occupied[x][neighbour];
                        if (fighter.isAlive() && reachable[x][y] && !covered) {
                            expected.add(fighter);
                        }
                    }
                }
                assertEquals(expected, finder.getSuitableUnits(rows, left),
                        "left=" + left + ", trial=" + trial + ", alive=" + alive);
            }
        }
    }

    // Эталон обходит всё поле в глубину. В занятую клетку можно прийти, но нельзя пройти сквозь неё.
    private static boolean[][] searchFromCentre(boolean[][] occupied) {
        record Cell(int x, int y) {}
        boolean[][] seen = new boolean[27][21];
        ArrayDeque<Cell> stack = new ArrayDeque<>();
        stack.push(new Cell(13, 10));
        seen[13][10] = true;
        while (!stack.isEmpty()) {
            Cell cell = stack.pop();
            for (int x = Math.max(0, cell.x() - 1); x <= Math.min(26, cell.x() + 1); x++) {
                for (int y = Math.max(0, cell.y() - 1); y <= Math.min(20, cell.y() + 1); y++) {
                    if (!seen[x][y]) {
                        seen[x][y] = true;
                        if (!occupied[x][y]) {
                            stack.push(new Cell(x, y));
                        }
                    }
                }
            }
        }
        return seen;
    }

    private static Unit unit(int x, int y) {
        return new Unit("Knight 1", "Knight", 30, 5, 50, "Close combat",
                Map.of(), Map.of(), x, y);
    }
}
