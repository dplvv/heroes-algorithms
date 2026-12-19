package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.SimulateBattle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Программы юнитов наносят урон. Симулятор управляет очередями и журналом. */
public class SimulateBattleImpl implements SimulateBattle {
    // Игра устанавливает это поле по имени через reflection.
    private PrintBattleLog printBattleLog;

    public void setPrintBattleLog(PrintBattleLog printBattleLog) {
        this.printBattleLog = printBattleLog;
    }

    @Override
    public void simulate(Army playerArmy, Army computerArmy) throws InterruptedException {
        Side player = new Side(playerArmy);
        Side computer = new Side(computerArmy);
        while (player.beginRound() && computer.beginRound()) {
            long initialHealth = player.health + computer.health;
            Side current = player.topAttack() >= computer.topAttack() ? player : computer;
            Side other = current == player ? computer : player;

            while (current.alive > 0 && other.alive > 0) {
                Unit attacker = current.next();
                if (attacker == null) {
                    if (!other.hasTurn()) {
                        break;
                    }
                } else {
                    Unit target = attacker.getProgram().attack();
                    if (printBattleLog != null) {
                        printBattleLog.printBattleLog(attacker, target);
                    }
                    // Программы игры обозначают пропуск через null или ссылку на самого атакующего.
                    if (!attacker.isAlive()) {
                        current.alive--;
                    }
                    if (target != null && target != attacker && !target.isAlive()) {
                        other.alive--;
                    }
                }
                Side previous = current;
                current = other;
                other = previous;
            }

            // Участники возвращаются на исходные клетки. Без урона и потерь возможен тупик.
            if (player.alive == 0 || computer.alive == 0
                    || player.remainingHealth() + computer.remainingHealth() == initialHealth) {
                return;
            }
        }
    }

    private static final class Side {
        private static final Comparator<Unit> ORDER =
                Comparator.comparingInt(Unit::getBaseAttack).reversed();

        private final List<Unit> queue = new ArrayList<>();
        private int index;
        private int alive;
        private long health;

        Side(Army army) {
            if (army != null && army.getUnits() != null) {
                for (Unit unit : army.getUnits()) {
                    if (unit != null && unit.isAlive() && unit.getProgram() != null) {
                        queue.add(unit);
                    }
                }
            }
        }

        boolean beginRound() {
            queue.removeIf(unit -> !unit.isAlive());
            queue.sort(ORDER);
            alive = queue.size();
            health = remainingHealth();
            index = 0;
            return alive > 0;
        }

        int topAttack() {
            return queue.get(0).getBaseAttack();
        }

        boolean hasTurn() {
            // Каждый элемент пропускается не более одного раза за раунд.
            while (index < queue.size() && !queue.get(index).isAlive()) {
                index++;
            }
            return index < queue.size();
        }

        Unit next() {
            return hasTurn() ? queue.get(index++) : null;
        }

        long remainingHealth() {
            long total = 0;
            for (Unit unit : queue) {
                if (unit.isAlive()) {
                    total += unit.getHealth();
                }
            }
            return total;
        }
    }
}
