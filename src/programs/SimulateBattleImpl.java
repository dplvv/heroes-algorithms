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
import java.util.PriorityQueue;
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
        // Как в игре, границу боя определяет состав при последнем пересчёте.
        // Если последняя цель уже ходила, победители ещё раз проходят очередь без целей.
        while (!player.roster.isEmpty() && !computer.roster.isEmpty()) {
            player.beginRound();
            computer.beginRound();
            boolean playerTurn = true;
            while (!player.queue.isEmpty() || !computer.queue.isEmpty()) {
                Side current = playerTurn ? player : computer;
                Side other = playerTurn ? computer : player;
                if (!current.queue.isEmpty() && attack(current, other)) {
                    player.rebuild();
                    computer.rebuild();
                    playerTurn = true;
                } else {
                    playerTurn = !playerTurn;
                }
            }
        }
    }

    /** Гибель ожидающего противника требует пересчитать обе очереди. */
    private boolean attack(Side current, Side other) throws InterruptedException {
        if (Thread.interrupted()) {
            throw new InterruptedException("Симуляция боя прервана");
        }
        Unit attacker = current.queue.remove();
        Unit target = attacker.getProgram().attack();
        if (printBattleLog != null) {
            printBattleLog.printBattleLog(attacker, target);
        }
        if (target != null && !target.isAlive() && other.pending.remove(target)) {
            // До пересчёта ход атакующего ещё не списан. Он может действовать снова.
            return true;
        }
        current.pending.remove(attacker);
        return false;
    }

    private static final class Side {
        private static final Comparator<Unit> ORDER =
                Comparator.comparingInt(Unit::getBaseAttack).reversed();

        private final List<Unit> roster = new ArrayList<>();
        private final Set<Unit> pending = Collections.newSetFromMap(new IdentityHashMap<>());
        private final PriorityQueue<Unit> queue = new PriorityQueue<>(ORDER);

        Side(Army army) {
            if (army != null && army.getUnits() != null) {
                for (Unit unit : army.getUnits()) {
                    if (unit != null && unit.isAlive() && unit.getProgram() != null && pending.add(unit)) {
                        roster.add(unit);
                    }
                }
            }
        }

        void beginRound() {
            pending.clear();
            pending.addAll(roster);
            rebuild();
        }

        void rebuild() {
            roster.removeIf(unit -> !unit.isAlive());
            queue.clear();
            // При равной силе порядок зависит от порядка добавления в PriorityQueue.
            for (Unit unit : roster) {
                if (pending.contains(unit)) {
                    queue.add(unit);
                }
            }
        }
    }
}
