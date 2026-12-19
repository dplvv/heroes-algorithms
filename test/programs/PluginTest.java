package programs;

import com.battle.heroes.army.programs.GeneratePreset;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.SimulateBattle;
import com.battle.heroes.army.programs.SuitableForAttackUnitsFinder;
import com.battle.heroes.army.programs.UnitTargetPathFinder;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginTest {
    @Test
    void gameCanInstantiateAllImplementationsAndInjectLog() throws Exception {
        Map<Class<?>, Class<?>> contracts = Map.of(
                GeneratePreset.class, GeneratePresetImpl.class,
                SimulateBattle.class, SimulateBattleImpl.class,
                SuitableForAttackUnitsFinder.class, SuitableForAttackUnitsFinderImpl.class,
                UnitTargetPathFinder.class, UnitTargetPathFinderImpl.class);
        String expected = System.getProperty("expectedPlugin");
        for (var entry : contracts.entrySet()) {
            Class<?> type = entry.getValue();
            assertTrue(entry.getKey().isInstance(type.getConstructor().newInstance()));
            if (expected != null) {
                var origin = type.getProtectionDomain().getCodeSource().getLocation();
                assertEquals(Path.of(expected).toRealPath(), Path.of(origin.toURI()).toRealPath());
            }
        }
        assertEquals(PrintBattleLog.class, SimulateBattleImpl.class
                .getDeclaredField("printBattleLog").getType());
    }
}
