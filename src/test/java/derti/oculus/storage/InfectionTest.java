package derti.oculus.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.mycelium.Infection;
import derti.oculus.applications.mycelium.Infection.Stage;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class InfectionTest {

    private static final Infection.Growth GROWTH = new Infection.Growth(100, 500, 2000);
    private static final long START = 1_000_000;

    @Test
    void itGrowsWithTime() {
        Infection caught = Infection.NONE.caught(START, 0);
        assertEquals(Stage.NONE, Infection.NONE.stage(START, GROWTH));
        assertEquals(Stage.HIDDEN, caught.stage(START + 99, GROWTH));
        assertEquals(Stage.SIGNS, caught.stage(START + 100, GROWTH));
        assertEquals(Stage.BLOOM, caught.stage(START + 500, GROWTH));
        assertEquals(Stage.DEEP, caught.stage(START + 2000, GROWTH));
    }

    /** A tincture holds it and does not cure; a second one begins the time again instead of adding to it. */
    @Test
    void aTinctureStopsTheGrowth() {
        Infection calm = Infection.NONE.caught(START, 0).calmed(START + 50, 1000);
        assertTrue(calm.calm(START + 1049) && !calm.calm(START + 1050));
        assertEquals(50, calm.growth(START + 700));
        assertEquals(60, calm.growth(START + 1060));
        Infection again = calm.calmed(START + 550, 1000);
        assertFalse(again.calm(START + 1550));
        assertEquals(50, again.growth(START + 1550));
        assertEquals(51, again.growth(START + 1551));
    }

    @Test
    void anImplantFights() {
        Infection fight = Infection.NONE.resisted(START);
        assertTrue(fight.fighting() && !fight.infected() && !fight.noticed());
        assertTrue(fight.noticed(START + 10).noticed());
        assertFalse(fight.noticed(START + 10).cleaned().fighting());
        assertTrue(fight.noticed(START + 10).caught(START + 10, 100).infected());
        assertFalse(fight.noticed(START + 10).caught(START + 10, 100).fighting());
    }

    @Test
    void itSurvivesARestart() throws Exception {
        Infection before = Infection.NONE.caught(START, 0).calmed(START + 50, 1000).withTold(Stage.BLOOM).withSpread(3);
        YamlConfiguration yaml = new YamlConfiguration();
        before.write(yaml, "a.mycelium");
        YamlConfiguration read = new YamlConfiguration();
        read.loadFromString(yaml.saveToString());
        assertEquals(before, Infection.read(read.getConfigurationSection("a.mycelium")));
        assertEquals(Infection.NONE, Infection.read(null));
    }
}
