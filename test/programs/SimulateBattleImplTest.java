package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Program;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class SimulateBattleImplTest {
    private record Turn(Unit attacker, Unit target) {}

    private final SimulateBattleImpl battle = new SimulateBattleImpl();
    private final List<Turn> log = new ArrayList<>();

    @BeforeEach
    void captureLog() {
        battle.setPrintBattleLog((attacker, target) -> log.add(new Turn(attacker, target)));
    }

    @Test
    void noTurnsWhenEitherSideHasNoSurvivors() throws InterruptedException {
        Fighter living = new Fighter("A", 5);
        Fighter fallen = new Fighter("B", 9);
        fallen.setAlive(false);

        battle.simulate(army(), army(living));
        battle.simulate(army(living), army());
        battle.simulate(army(fallen), army(living));
        battle.simulate(army(living), army(fallen));

        assertTrue(log.isEmpty());
    }

    @Test
    void playerOpensAndTheQueueResolvesTiesInGameOrder() throws InterruptedException {
        Fighter player = new Fighter("P", 4);
        player.setHealth(33);
        Fighter first = new Fighter("C1", 12);
        first.setHealth(5);
        Fighter equalA = new Fighter("C2", 10);
        Fighter equalB = new Fighter("C3", 10);
        Fighter last = new Fighter("C4", 1);
        Army computer = army(last, equalA, first, equalB);
        for (Fighter attacker : List.of(first, equalA, equalB, last)) {
            attacker.aimAt(player);
        }
        player.aimAt(first);

        battle.simulate(army(player), computer);

        assertEquals(List.of(new Turn(player, first), new Turn(first, player),
                new Turn(equalB, player), new Turn(equalA, player), new Turn(last, player),
                new Turn(first, null), new Turn(equalB, null),
                new Turn(equalA, null), new Turn(last, null)), log);
        assertFalse(player.isAlive());
        assertEquals(List.of(last, equalA, first, equalB), computer.getUnits());
    }

    @Test
    void lastWaitingOpponentDiesAndTheSurvivorsFinishTheirQueue() throws InterruptedException {
        Fighter player = new Fighter("P", 5);
        Fighter reserve = new Fighter("R", 2);
        Fighter opponent = new Fighter("C", 5);
        player.aimAt(opponent);
        reserve.act(() -> null);

        battle.simulate(army(reserve, player), army(opponent));

        assertEquals(List.of(new Turn(player, opponent), new Turn(player, null),
                new Turn(reserve, null)), log);
        assertFalse(opponent.isAlive());
    }

    @Test
    void bothQueuesRestartWithPlayerWhenAWaitingUnitDies() throws InterruptedException {
        Fighter a = new Fighter("A", 18);
        Fighter b = new Fighter("B", 12);
        Fighter c = new Fighter("C", 3);
        Fighter x = new Fighter("X", 17);
        Fighter y = new Fighter("Y", 5);
        a.aimAt(x);
        y.aimAt(b);
        c.aimAt(y);

        battle.simulate(army(c, b, a), army(y, x));

        assertEquals(List.of(new Turn(a, x), new Turn(a, null), new Turn(y, b),
                new Turn(c, y), new Turn(c, null)), log);
    }

    @Test
    void killingAUnitThatHasMovedDoesNotGiveTheAttackerARepeat() throws InterruptedException {
        Fighter first = new Fighter("P1", 5);
        Fighter second = new Fighter("P2", 4);
        Fighter enemy = new Fighter("C", 2);
        first.act(() -> null);
        second.aimAt(enemy);
        enemy.act(() -> null);

        battle.simulate(army(second, first), army(enemy));

        // Противник уже ходил. В следующем раунде у обоих победителей нет целей.
        assertEquals(List.of(new Turn(first, null), new Turn(enemy, null), new Turn(second, enemy),
                new Turn(first, null), new Turn(second, null)), log);
    }

    @Test
    void aRebuiltQueueMayChangeTheFirstFighterAmongEquals() throws InterruptedException {
        Fighter first = new Fighter("P0", 5);
        Fighter middle = new Fighter("P1", 5);
        Fighter last = new Fighter("P2", 5);
        Fighter x = new Fighter("C0", 3);
        Fighter y = new Fighter("C1", 1);
        first.act(() -> null);
        x.act(() -> null);
        last.aimAt(y);
        middle.aimAt(x);

        battle.simulate(army(first, middle, last), army(x, y));

        assertEquals(List.of(new Turn(first, null), new Turn(x, null), new Turn(last, y),
                new Turn(middle, x), new Turn(last, null), new Turn(first, null),
                new Turn(last, null), new Turn(middle, null)), log);
    }

    @Test
    void initiativeIsRecomputedBetweenRounds() throws InterruptedException {
        Fighter a = new Fighter("A", 9);
        Fighter b = new Fighter("B", 2);
        Fighter enemy = new Fighter("C", 7);
        a.setHealth(8);
        enemy.setHealth(21);
        a.aimAt(enemy);
        enemy.aimAt(a);
        b.act(() -> {
            if (!enemy.isAlive()) {
                return null;
            }
            b.hit(enemy);
            b.setBaseAttack(10);
            return enemy;
        });

        battle.simulate(army(a, b), army(enemy));

        assertEquals(List.of(new Turn(a, enemy), new Turn(enemy, a),
                new Turn(b, enemy), new Turn(b, enemy), new Turn(b, null), new Turn(a, null)), log);
        assertEquals(1, a.getHealth());
    }

    @Test
    void threeRoundsEndOnTheLastHitWithoutRetaliation() throws InterruptedException {
        Fighter a = new Fighter("A", 4);
        Fighter b = new Fighter("B", 3);
        a.setHealth(10);
        b.setHealth(12);
        a.aimAt(b);
        b.aimAt(a);

        battle.simulate(army(a), army(b));

        Turn hit = new Turn(a, b);
        Turn reply = new Turn(b, a);
        assertEquals(List.of(hit, reply, hit, reply, hit, new Turn(a, null)), log);
        assertEquals(4, a.getHealth());
        assertFalse(b.isAlive());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void simultaneousDeathsLeaveOnlySurvivorsInTheQueue(boolean hasReserve) throws InterruptedException {
        Fighter a = new Fighter("A", 9);
        Fighter b = new Fighter("B", 2);
        Fighter x = new Fighter("X", 8);
        Fighter y = new Fighter("Y", 1);
        a.act(() -> {
            a.setHealth(0);
            a.setAlive(false);
            return a.hit(x);
        });
        y.act(() -> hasReserve && b.isAlive() ? y.hit(b) : null);
        b.act(() -> null);

        battle.simulate(hasReserve ? army(a, b) : army(a), army(x, y));

        Turn first = new Turn(a, x);
        assertEquals(hasReserve
                ? List.of(first, new Turn(b, null), new Turn(y, b), new Turn(y, null))
                : List.of(first, new Turn(y, null)), log);
        assertTrue(y.isAlive());
    }

    @Test
    void bothArmiesCanMissAndAttackAgainInTheNextRound() throws InterruptedException {
        Fighter a = new Fighter("A", 2);
        Fighter b = new Fighter("B", 5);
        a.act(() -> log.isEmpty() || !b.isAlive() ? null : a.hit(b));
        b.act(() -> null);

        battle.simulate(army(a), army(b));

        assertEquals(List.of(new Turn(a, null), new Turn(b, null), new Turn(a, b), new Turn(a, null)), log);
        assertFalse(b.isAlive());
    }

    @ParameterizedTest
    @ValueSource(ints = {63, 64, 65, 10_000})
    void delayedFirstHitEndsBattleOnlyWhenTheOpponentDies(int skips) throws InterruptedException {
        Fighter player = new Fighter("P", 1);
        Fighter computer = new Fighter("C", 7);
        int[] turns = {0};
        player.act(() -> ++turns[0] <= skips || !computer.isAlive() ? null : player.hit(computer));
        computer.act(() -> null);

        battle.simulate(army(player), army(computer));

        assertEquals(2 * skips + 2, log.size());
        assertEquals(new Turn(player, null), log.get(2 * skips + 1));
        for (int round = 0; round < skips; round++) {
            assertEquals(new Turn(player, null), log.get(2 * round));
            assertEquals(new Turn(computer, null), log.get(2 * round + 1));
        }
        assertEquals(new Turn(player, computer), log.get(2 * skips));
        assertTrue(player.isAlive());
        assertFalse(computer.isAlive());
    }

    @Test
    void computerCanWinAfterBothSidesSkipManyRounds() throws InterruptedException {
        Fighter player = new Fighter("P", 9);
        Fighter computer = new Fighter("C", 1);
        int[] turns = {0};
        player.act(() -> player);
        computer.act(() -> ++turns[0] <= 65 || !player.isAlive() ? null : computer.hit(player));

        battle.simulate(army(player), army(computer));

        assertEquals(133, log.size());
        assertEquals(new Turn(computer, null), log.get(132));
        assertEquals(new Turn(player, player), log.get(130));
        assertEquals(new Turn(computer, player), log.get(131));
        assertFalse(player.isAlive());
        assertTrue(computer.isAlive());
    }

    @Test
    void longPausesBeforeAndBetweenSuccessfulHits() throws InterruptedException {
        Fighter a = new Fighter("A", 1);
        Fighter b = new Fighter("B", 7);
        b.setHealth(2);
        int[] turns = {0};
        int interval = 101;
        a.act(() -> ++turns[0] % interval == 0 ? a.hit(b) : null);
        b.act(() -> {
            assertEquals(new Turn(a, turns[0] % interval == 0 ? b : null), log.get(log.size() - 1));
            return b; // Игровая программа возвращает самого бойца, если пути нет.
        });

        battle.simulate(army(a), army(b));

        assertEquals(2 * interval + 1, turns[0]);
        assertEquals(4 * interval, log.size());
        assertEquals(new Turn(b, b), log.get(1));
        assertEquals(new Turn(a, b), log.get(log.size() - 2));
        assertEquals(new Turn(a, null), log.get(log.size() - 1));
        assertFalse(b.isAlive());
    }

    @Test
    void callerCanInterruptProgramsThatAlwaysSkip() {
        Fighter a = new Fighter("A", 9);
        Fighter b = new Fighter("B", 7);
        a.act(() -> null);
        b.act(() -> b);
        battle.setPrintBattleLog((actor, target) -> {
            log.add(new Turn(actor, target));
            assertTrue(log.size() <= 201, "После прерывания начался ещё один ход");
            if (log.size() == 201) {
                Thread.currentThread().interrupt();
            }
        });

        try {
            assertThrows(InterruptedException.class, () -> battle.simulate(army(a), army(b)));
        } finally {
            Thread.interrupted();
        }
        assertEquals(201, log.size());
        assertTrue(a.isAlive() && b.isAlive());
    }

    @Test
    void killingAnInactiveTargetCannotEliminateAnotherFighter() throws InterruptedException {
        Fighter player = new Fighter("P", 4);
        Fighter inactive = new Fighter("C", 5);
        Fighter active = new Fighter("C", 2);
        inactive.setProgram(null);
        player.act(() -> !active.isAlive() ? null : player.hit(inactive.isAlive() ? inactive : active));
        active.act(() -> null);

        battle.simulate(army(player), army(inactive, active));

        assertEquals(List.of(new Turn(player, inactive), new Turn(active, null),
                new Turn(player, active), new Turn(player, null)), log);
    }

    @Test
    void skippedTurnsDoNotCancelTheRestOfTheRound() throws InterruptedException {
        Fighter a = new Fighter("A", 9);
        Fighter b = new Fighter("B", 2);
        Fighter enemy = new Fighter("C", 7);
        a.act(() -> null);
        enemy.act(() -> null);
        b.aimAt(enemy);

        battle.simulate(army(a, b), army(enemy));

        assertEquals(List.of(new Turn(a, null), new Turn(enemy, null), new Turn(b, enemy),
                new Turn(a, null), new Turn(b, null)), log);
    }

    @Test
    void eachLethalHitOnAWaitingEnemyKeepsThePlayerInTheQueue() throws InterruptedException {
        Fighter player = new Fighter("P", 1);
        Fighter[] enemies = new Fighter[42];
        int health = 30;
        for (int i = 0; i < enemies.length; i++) {
            Fighter enemy = new Fighter("C" + i, enemies.length - i);
            enemy.setHealth(health);
            enemy.act(() -> null);
            enemies[i] = enemy;
        }
        int total = enemies.length * health;
        int[] hits = {0};
        player.act(() -> hits[0] == total ? null : player.hit(enemies[hits[0]++ / health]));

        battle.simulate(army(player), army(enemies));

        assertEquals(total, hits[0]);
        int event = 0;
        for (int hit = 0; hit < total; hit++) {
            assertEquals(new Turn(player, enemies[hit / health]), log.get(event++));
            if ((hit + 1) % health != 0) {
                for (int i = hit / health; i < enemies.length; i++) {
                    assertEquals(new Turn(enemies[i], null), log.get(event++));
                }
            }
        }
        assertEquals(new Turn(player, null), log.get(event++));
        assertEquals(event, log.size());
        assertFalse(enemies[enemies.length - 1].isAlive());
    }

    @Test
    void anInterruptedAttackPropagatesWithoutLoggingAnIncompleteTurn() {
        Fighter a = new Fighter("A", 8);
        Fighter b = new Fighter("B", 6);
        InterruptedException interrupted = new InterruptedException("Стоп");
        a.act(() -> { throw interrupted; });

        assertSame(interrupted, assertThrows(InterruptedException.class,
                () -> battle.simulate(army(a), army(b))));
        assertTrue(log.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(ints = {64, 512, 4096})
    void largeBattleDoesNotRescanBothArmiesOnOrdinaryTurns(int size) throws InterruptedException {
        Fighter[] players = new Fighter[size];
        Fighter[] enemies = new Fighter[size];
        for (int i = 0; i < size; i++) {
            players[i] = new Fighter("P" + i, i + 1);
            enemies[i] = new Fighter("C" + i, i + 1);
            players[i].setHealth(i + 2);
            players[i].aimAt(enemies[i]);
            enemies[i].aimAt(players[i]);
        }

        Random random = new Random(42);
        battle.simulate(shuffledArmy(players, random), shuffledArmy(enemies, random));

        // Первый удар вызывает пересчёт. Все прочие противники гибнут уже после хода.
        assertEquals(3 * size, log.size());
        int event = 0;
        assertEquals(new Turn(players[size - 1], enemies[size - 1]), log.get(event++));
        assertEquals(new Turn(players[size - 1], null), log.get(event++));
        for (int i = size - 2; i >= 0; i--) {
            assertEquals(new Turn(enemies[i], players[i]), log.get(event++));
            assertEquals(new Turn(players[i], enemies[i]), log.get(event++));
        }
        long reads = 0;
        for (int i = size - 1; i >= 0; i--) {
            assertEquals(new Turn(players[i], null), log.get(event++));
            reads += players[i].reads + enemies[i].reads;
        }
        assertEquals(log.size(), event);
        // Считаем обращения к статусу и атаке вместо замера времени конкретной машины.
        int n = 2 * size;
        int levels = Integer.SIZE - Integer.numberOfLeadingZeros(n);
        assertTrue(reads < 8L * n * levels, "Слишком много обращений к юнитам за раунд — " + reads);
    }

    private static Army army(Unit... units) {
        return new Army(List.of(units));
    }

    private static Army shuffledArmy(Unit[] units, Random random) {
        List<Unit> order = new ArrayList<>(List.of(units));
        Collections.shuffle(order, random);
        return new Army(order);
    }

    @FunctionalInterface
    private interface Attack {
        Unit execute() throws InterruptedException;
    }

    private static final class Fighter extends Unit {
        private int reads;

        Fighter(String name, int attack) {
            super(name, "Knight", 1, attack, 1, "Melee", Map.of(), Map.of(), 0, 0);
            act(() -> fail("Неожиданный ход " + name));
        }

        void aimAt(Fighter target) {
            act(() -> target.isAlive() ? hit(target) : null);
        }

        Fighter hit(Fighter target) {
            assertTrue(target.isAlive(), "Повторная атака погибшего юнита");
            target.setHealth(target.getHealth() - getBaseAttack());
            target.setAlive(target.getHealth() > 0);
            return target;
        }

        void act(Attack action) {
            setProgram(new Program(this, null, null, null) {
                @Override
                public Unit attack() throws InterruptedException {
                    assertTrue(unit.isAlive(), "Погибший юнит получил ход");
                    return action.execute();
                }
            });
        }

        @Override
        public int getBaseAttack() {
            reads++;
            return super.getBaseAttack();
        }

        @Override
        public boolean isAlive() {
            reads++;
            return super.isAlive();
        }

        @Override
        public String toString() {
            return getName();
        }
    }
}
