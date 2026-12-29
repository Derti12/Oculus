package derti.oculus.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

class PackHostTest {

    /** Skins are added, a file of the same name is replaced, and the hash is the same after every start. */
    @Test
    void filesAreAddedToThePack() throws Exception {
        ByteArrayOutputStream zip = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(zip)) {
            for (String name : new String[] {"pack.mcmeta", "assets/a.json"}) {
                out.putNextEntry(new ZipEntry(name));
                out.write("old".getBytes());
            }
        }
        Map<String, byte[]> extras = Map.of("assets/a.json", "new".getBytes(), "assets/b.json", "b".getBytes());
        byte[] merged = PackHost.merged(zip.toByteArray(), extras);
        Map<String, String> found = new TreeMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(merged))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                assertEquals(null, found.put(entry.getName(), new String(in.readAllBytes())));
            }
        }
        assertEquals(Map.of("pack.mcmeta", "old", "assets/a.json", "new", "assets/b.json", "b"), found);
        assertArrayEquals(merged, PackHost.merged(zip.toByteArray(), new TreeMap<>(extras)));
    }
}
