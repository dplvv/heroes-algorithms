package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.computer.ComputerArcherProgram;
import com.battle.heroes.army.programs.computer.ComputerKnightProgram;
import com.battle.heroes.army.programs.computer.ComputerPikemanProgram;
import com.battle.heroes.army.programs.computer.ComputerSwordsmanProgram;
import com.battle.heroes.army.programs.user.UserArcherProgram;
import com.battle.heroes.army.programs.user.UserKnightProgram;
import com.battle.heroes.army.programs.user.UserPikemanProgram;
import com.battle.heroes.army.programs.user.UserSwordsmanProgram;
import com.battle.heroes.util.GameSpeedUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Настоящие программы из библиотеки курса с отключёнными задержками анимации. */
class HeroesIntegrationTest {
    @ParameterizedTest
    @CsvSource({"Knight,30,5,50", "Swordsman,20,4,40", "Pikeman,15,3,30", "Archer,10,2,20"})
    void realProgramsCanFinishADuel(String type, int hp, int attack, int price)
            throws InterruptedException {
        Unit player = new Unit(type + " 1", type, hp, attack, price,
                type.equals("Archer") ? "Ranged combat" : "Close combat",
                Map.of(), Map.of(), 26, 20);
        Army left = new GeneratePresetImpl().generate(List.of(player), price);
        Army right = new Army(List.of(player));
        Unit computer = left.getUnits().get(0);
        GameSpeedUtil speed = new GameSpeedUtil(0);
        var targets = new SuitableForAttackUnitsFinderImpl();
        var paths = new UnitTargetPathFinderImpl();
        switch (type) {
            case "Archer" -> {
                player.setProgram(new UserArcherProgram(player, right, left, speed));
                computer.setProgram(new ComputerArcherProgram(computer, left, right, speed));
            }
            case "Knight" -> {
                player.setProgram(new UserKnightProgram(player, right, left, speed, targets, paths));
                computer.setProgram(new ComputerKnightProgram(computer, left, right, speed, targets, paths));
            }
            case "Pikeman" -> {
                player.setProgram(new UserPikemanProgram(player, right, left, speed, targets, paths));
                computer.setProgram(new ComputerPikemanProgram(computer, left, right, speed, targets, paths));
            }
            case "Swordsman" -> {
                player.setProgram(new UserSwordsmanProgram(player, right, left, speed, targets, paths));
                computer.setProgram(new ComputerSwordsmanProgram(computer, left, right, speed, targets, paths));
            }
            default -> throw new AssertionError(type);
        }

        List<Unit> turns = new ArrayList<>();
        SimulateBattleImpl battle = new SimulateBattleImpl();
        battle.setPrintBattleLog((actor, target) -> {
            if (target == null) {
                assertFalse(computer.isAlive());
                assertSame(player, actor);
            } else {
                boolean playerTurn = turns.size() % 2 == 0;
                assertSame(playerTurn ? player : computer, actor);
                assertSame(playerTurn ? computer : player, target);
            }
            turns.add(actor);
        });
        battle.simulate(right, left);

        int winningHits = (hp + attack - 1) / attack;
        assertEquals(winningHits * 2, turns.size());
        assertTrue(player.isAlive());
        assertEquals(hp - (winningHits - 1) * attack, player.getHealth());
        assertFalse(computer.isAlive());
        assertEquals(26, player.getxCoordinate());
        assertEquals(20, player.getyCoordinate());
        assertEquals(2, computer.getxCoordinate());
        assertEquals(0, computer.getyCoordinate());
    }

    @ParameterizedTest
    @CsvSource({"5,2,1", "6,4,3"})
    void archerOpensEveryRoundAgainstStrongerKnight(int playerHp, int computerHp, int actions)
            throws InterruptedException {
        Unit archer = new Unit("P", "Archer", playerHp, 2, 20, "Ranged combat",
                Map.of(), Map.of(), 24, 5);
        Unit knight = new Unit("C", "Knight", computerHp, 5, 50, "Close combat",
                Map.of(), Map.of(), 2, 5);
        Army player = new Army(List.of(archer));
        Army computer = new Army(List.of(knight));
        GameSpeedUtil speed = new GameSpeedUtil(0);
        archer.setProgram(new UserArcherProgram(archer, player, computer, speed));
        knight.setProgram(new ComputerKnightProgram(knight, computer, player, speed,
                new SuitableForAttackUnitsFinderImpl(), new UnitTargetPathFinderImpl()));
        List<Unit> turns = new ArrayList<>();
        SimulateBattleImpl battle = new SimulateBattleImpl();
        battle.setPrintBattleLog((actor, target) -> {
            if (turns.size() == actions) {
                assertSame(archer, actor);
                assertNull(target);
            } else {
                assertSame(actor == archer ? knight : archer, target);
            }
            turns.add(actor);
        });

        battle.simulate(player, computer);

        assertEquals(actions + 1, turns.size());
        assertEquals(List.of(archer, knight, archer).subList(0, actions), turns.subList(0, actions));
        assertEquals(playerHp - 5 * (actions / 2), archer.getHealth());
        assertTrue(archer.isAlive());
        assertFalse(knight.isAlive());
    }

    @Test
    void knightGetsAnotherAttackAfterKillingTheWaitingSwordsman() throws InterruptedException {
        Unit knight = new Unit("P", "Knight", 30, 5, 50, "Close combat",
                Map.of(), Map.of(), 24, 10);
        Unit sword = new Unit("S", "Swordsman", 20, 4, 40, "Close combat",
                Map.of(), Map.of(), 2, 10);
        Unit pike = new Unit("L", "Pikeman", 15, 3, 30, "Close combat",
                Map.of(), Map.of(), 1, 10);
        Army player = new Army(List.of(knight));
        Army computer = new Army(List.of(sword, pike));
        GameSpeedUtil speed = new GameSpeedUtil(0);
        var targets = new SuitableForAttackUnitsFinderImpl();
        var paths = new UnitTargetPathFinderImpl();
        knight.setProgram(new UserKnightProgram(knight, player, computer, speed, targets, paths));
        sword.setProgram(new ComputerSwordsmanProgram(sword, computer, player, speed, targets, paths));
        pike.setProgram(new ComputerPikemanProgram(pike, computer, player, speed, targets, paths));

        SimulateBattleImpl battle = new SimulateBattleImpl();
        List<String> moves = new ArrayList<>();
        battle.setPrintBattleLog((actor, target) ->
                moves.add(actor.getName() + ">" + (target == null ? "-" : target.getName())));
        battle.simulate(player, computer);

        assertEquals(List.of("P>S", "S>P", "L>P", "P>S", "S>P", "L>P", "P>S", "S>P", "L>P",
                "P>S", "P>L", "L>P", "P>L", "L>P", "P>L", "P>-"), moves);
        assertEquals(3, knight.getHealth());
        assertTrue(knight.isAlive());
        assertFalse(sword.isAlive());
        assertFalse(pike.isAlive());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void realKnightCanOnlyStrikeTheFrontOfThreeAlignedEnemies(boolean targetLeft)
            throws InterruptedException {
        Unit attacker = knightAt(targetLeft ? 24 : 2);
        Unit front = knightAt(targetLeft ? 2 : 24);
        Unit middle = knightAt(targetLeft ? 1 : 25);
        Unit rear = knightAt(targetLeft ? 0 : 26);
        Army own = new Army(List.of(attacker));
        Army enemies = new Army(List.of(rear, middle, front));
        GameSpeedUtil speed = new GameSpeedUtil(0);
        var targets = new SuitableForAttackUnitsFinderImpl();
        var paths = new UnitTargetPathFinderImpl();
        attacker.setProgram(targetLeft
                ? new UserKnightProgram(attacker, own, enemies, speed, targets, paths)
                : new ComputerKnightProgram(attacker, own, enemies, speed, targets, paths));

        assertSame(front, attacker.getProgram().attack());
        assertFalse(front.isAlive());
        assertSame(middle, attacker.getProgram().attack());
        assertFalse(middle.isAlive());
        assertSame(rear, attacker.getProgram().attack());
        assertFalse(rear.isAlive());
    }

    private static Unit knightAt(int x) {
        return new Unit("Knight " + x, "Knight", 5, 5, 50, "Close combat",
                Map.of(), Map.of(), x, 10);
    }

    @Test
    void everyExposedPresetUnitIsReachableFromTheOpenField() {
        List<Unit> types = new ArrayList<>();
        for (String type : List.of("Knight", "Swordsman", "Pikeman", "Archer")) {
            types.add(new Unit(type, type, 10, 2, 20, "Close combat",
                    Map.of(), Map.of(), 0, 0));
        }
        // Заполняем все 44 места. При меньшем бюджете клетки могут только освободиться.
        List<Unit> defenders = new GeneratePresetImpl().generate(types, 44 * 20).getUnits();
        assertEquals(44, defenders.size());
        var paths = new UnitTargetPathFinderImpl();
        for (Unit target : defenders) {
            // Снимаем только непосредственное прикрытие, оставляя все прочие препятствия.
            List<Unit> obstacles = defenders.stream()
                    .filter(u -> u.getxCoordinate() != target.getxCoordinate() + 1
                            || u.getyCoordinate() != target.getyCoordinate())
                    .toList();
            assertFalse(paths.getTargetPath(knightAt(24), target, obstacles).isEmpty(),
                    "Нет пути к " + target.getName());
        }
    }

    @Test
    void twoDenseCornerFormationsFinishWithOneWinner() throws InterruptedException {
        var targets = new SuitableForAttackUnitsFinderImpl();
        var paths = new UnitTargetPathFinderImpl();
        GameSpeedUtil speed = new GameSpeedUtil(0);
        Army left = square(false);
        Army right = square(true);
        for (Unit u : left.getUnits()) {
            u.setProgram(new ComputerKnightProgram(u, left, right, speed, targets, paths));
        }
        for (Unit u : right.getUnits()) {
            u.setProgram(new UserKnightProgram(u, right, left, speed, targets, paths));
        }
        SimulateBattleImpl battle = new SimulateBattleImpl();
        battle.simulate(right, left);
        boolean playerAlive = right.getUnits().stream().anyMatch(Unit::isAlive);
        boolean computerAlive = left.getUnits().stream().anyMatch(Unit::isAlive);
        assertTrue(playerAlive ^ computerAlive);
    }

    private static Army square(boolean right) {
        Army result = new Army();
        for (int i = 0; i < 4; i++) {
            int x = i / 2;
            int y = i % 2;
            result.getUnits().add(new Unit("Knight " + (i + 1), "Knight", 30, 5, 50,
                    "Close combat", Map.of(), Map.of(), right ? 26 - x : x, right ? 20 - y : y));
        }
        return result;
    }
}
