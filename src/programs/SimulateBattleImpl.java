package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.SimulateBattle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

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
            // Атака задаёт порядок только внутри армии. Каждый раунд открывает игрок.
            while (player.hasTurn() || computer.hasTurn()) {
                if (player.hasTurn() && !takeTurn(player, computer)) {
                    return;
                }
                if (computer.hasTurn() && !takeTurn(computer, player)) {
                    return;
                }
            }
        }
    }

    /** Возвращает true, пока в обеих армиях есть участники боя. */
    private boolean takeTurn(Side current, Side other) throws InterruptedException {
        // Даже если обе программы пропускают ходы без ожидания, бой можно прервать.
        if (Thread.interrupted()) {
            throw new InterruptedException("Симуляция боя прервана");
        }
        Unit attacker = current.next();
        Unit target = attacker.getProgram().attack();
        if (printBattleLog != null) {
            printBattleLog.printBattleLog(attacker, target);
        }
        if (!attacker.isAlive()) {
            current.active.remove(attacker);
        }
        // При пропуске программа может вернуть null или самого атакующего.
        if (target != null && target != attacker && !target.isAlive()) {
            other.active.remove(target);
        }
        return !current.active.isEmpty() && !other.active.isEmpty();
    }

    private static final class Side {
        private static final Comparator<Unit> ORDER =
                Comparator.comparingInt(Unit::getBaseAttack).reversed();

        private final List<Unit> queue = new ArrayList<>();
        // Удаление по ссылке не затрагивает одноимённых бойцов или цели без программы.
        private final Set<Unit> active = Collections.newSetFromMap(new IdentityHashMap<>());
        private int index;

        Side(Army army) {
            if (army != null && army.getUnits() != null) {
                for (Unit unit : army.getUnits()) {
                    if (unit != null && unit.isAlive() && unit.getProgram() != null && active.add(unit)) {
                        queue.add(unit);
                    }
                }
            }
        }

        boolean beginRound() {
            queue.removeIf(unit -> !unit.isAlive());
            queue.sort(ORDER);
            index = 0;
            return !queue.isEmpty();
        }

        boolean hasTurn() {
            // Каждый элемент пропускается не более одного раза за раунд.
            while (index < queue.size() && !queue.get(index).isAlive()) {
                index++;
            }
            return index < queue.size();
        }

        Unit next() {
            return queue.get(index++);
        }
    }
}
