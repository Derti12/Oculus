package derti.oculus.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.Held;
import derti.oculus.applications.npc.Npc;
import derti.oculus.applications.npc.NpcCard;
import derti.oculus.applications.npc.Stance;
import derti.oculus.applications.npc.TalkStyle;
import derti.oculus.applications.npc.Terms;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NpcStorageTest {

    @TempDir
    Path folder;

    private List<Npc> load() {
        try (AsyncFileWriter writer = new AsyncFileWriter(Logger.getAnonymousLogger())) {
            return List.copyOf(new NpcStorage(folder, writer, Logger.getAnonymousLogger()).load().keySet());
        }
    }

    /** Files from before there were ids. */
    @Test
    void everyoneGetsAnIdThatStays() throws Exception {
        Files.writeString(folder.resolve("npcs.yml"), """
                npcs:
                - world: world
                  x: -90.46
                  y: 66.0
                  z: 2.31
                  yaw: 53.0
                - id: smith
                  world: world
                  x: 1.0
                  y: 2.0
                  z: 3.0
                  yaw: 0.0
                - id: smith
                  world: world
                  x: 4.0
                  y: 5.0
                  z: 6.0
                  yaw: 0.0
                """);
        List<Npc> first = load();
        assertEquals(3, first.size());
        assertEquals(new Npc(first.getFirst().id(), "world", -90.46, 66, 2.31, 53), first.getFirst());
        assertTrue(first.getFirst().id().startsWith("mechanic-"));
        assertEquals("smith", first.get(1).id());
        assertNotEquals("smith", first.get(2).id());
        assertEquals(first, load());
    }

    /** Dialogue, emotions, route and skin are there again after a restart. */
    @Test
    void whatWasSetUpIsKept() {
        NpcCard.Line line = new NpcCard.Line("Привет: <player> [nod]", "shrug", 150, false);
        NpcCard.Answer answer = new NpcCard.Answer("Кто ты?", List.of(line, NpcCard.Line.of("Да так.").withPlayer(true),
                NpcCard.Line.of("").withPlate(new NpcCard.Plate("ЗАДАНИЕ: 1", "Найди <player>\nи вернись", 20, "task")),
                NpcCard.Line.of(NpcCard.Step.walk(new NpcCard.Point(1.5, 64, -3.25, 90, 0), 3.5)),
                NpcCard.Line.of(NpcCard.Step.pause(4)).withEmotion("think")
                        .withWhen(List.of(new Terms.Condition(Terms.Kind.MET, true, "", 0)))), "О работе. 2", "cure")
                .withTerms(Terms.NONE.withTakes(new Terms.Goods("YWJj", 5, 0)).withMemory(Terms.ONCE, "взял", ""));
        NpcCard card = new NpcCard(false, "Борис", new NpcCard.Look("nick", "dGV4", "sig", true), 80,
                new NpcCard.Route(List.of(new NpcCard.Point(1.5, 64, -2.25, 90, 5), new NpcCard.Point(3, 64, 0, 0, 0)), true, true, 3.1),
                Map.of(NpcCard.START, new NpcCard.Topic(List.of(line), List.of(answer)), "О работе. 2", new NpcCard.Topic(List.of(), List.of())), TalkStyle.PAPER,
                new Stance.Manner(Stance.EDGE, Stance.Temper.NERVOUS, -15, 5, new Held(Held.Kind.BOOK, "YWJj")));
        Npc npc = new Npc("npc-1", "world", 1, 2, 3, 4);
        Npc plain = new Npc("mechanic-1", "world", 5, 2, 3, 4);
        Map<Npc, NpcCard> all = new LinkedHashMap<>();
        all.put(npc, card);
        all.put(plain, NpcCard.read(Map.of()));
        try (AsyncFileWriter writer = new AsyncFileWriter(Logger.getAnonymousLogger())) {
            new NpcStorage(folder, writer, Logger.getAnonymousLogger()).save(all);
        }
        try (AsyncFileWriter writer = new AsyncFileWriter(Logger.getAnonymousLogger())) {
            Map<Npc, NpcCard> loaded = new NpcStorage(folder, writer, Logger.getAnonymousLogger()).load();
            assertEquals(all, loaded);
            assertTrue(loaded.get(plain).mechanic());
        }
    }
}