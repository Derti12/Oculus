package derti.oculus.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** The bundled numbers must give the heat that was asked for. */
class HeatSettingsTest {

    private static HeatSettings bundled() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(new InputStreamReader(HeatSettingsTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        ConfigReader reader = new ConfigReader(yaml, Logger.getAnonymousLogger());
        HeatSettings settings = HeatSettings.parse(reader);
        assertEquals(0, reader.warnings());
        return settings;
    }

    @Test
    void heatGrowsInSteps() throws Exception {
        HeatSettings heat = bundled();
        int[][] expected = {{0, 0}, {59, 0}, {60, 20}, {79, 20}, {80, 30}, {100, 40}, {119, 40}, {120, 50}, {200, 90}, {220, 100}, {9999, 100}};
        for (int[] pair : expected) {
            assertEquals(pair[1], heat.percent(pair[0]), pair[0] + " s");
        }
        assertEquals(220, heat.maxExposure());
    }

    @Test
    void nextStepIsCountedDown() throws Exception {
        HeatSettings heat = bundled();
        assertEquals(60, heat.untilNextStep(0));
        assertEquals(1, heat.untilNextStep(59));
        assertEquals(20, heat.untilNextStep(60));
        assertEquals(5, heat.untilNextStep(75));
        assertEquals(0, heat.untilNextStep(220));
    }

    @Test
    void coolingIsGradual() throws Exception {
        HeatSettings heat = bundled();
        double exposure = heat.maxExposure();
        int seconds = 0;
        while (heat.percent(exposure) > 0) {
            int before = heat.percent(exposure);
            exposure = heat.cooled(exposure, 1);
            seconds++;
            assertTrue(before - heat.percent(exposure) <= 20);
        }
        assertEquals(81, seconds);
        assertEquals(0, heat.cooled(5, 60));
    }

    @Test
    void damageGrowsWithTheHeat() throws Exception {
        HeatSettings heat = bundled();
        assertEquals(50, heat.burn().fromPercent());
        assertEquals(100, heat.burn().constantPercent());
        assertEquals(1, heat.burn().damageAt(50));
        assertEquals(2, heat.burn().damageAt(75));
        assertEquals(3, heat.burn().damageAt(100));
        assertEquals(8000, heat.sweat().pauseMillis(0));
        assertEquals(0, heat.sweat().pauseMillis(100));
        assertFalse(heat.thoughts().warm().isEmpty() || heat.thoughts().burning().isEmpty() || heat.thoughts().cooled().isEmpty());
    }
}
