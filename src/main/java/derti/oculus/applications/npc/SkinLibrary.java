package derti.oculus.applications.npc;

import derti.oculus.api.NpcSkin;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.hud.PackHost;
import derti.oculus.hud.ResourcePackTracker;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Skins for bodies of NPCs. A skin is downloaded once and kept in {@code plugins/Oculus/skins}; its colors go to the
 * client with the items the body is made of, see {@link SkinCanvas}, so nobody has to load the pack again. Only a
 * texture of another pack, whose pixels the server does not know, is added to the pack that {@link PackHost} gives out.
 */
public final class SkinLibrary {

    /** Folders of item models that are in the bundled pack. */
    static final String MECHANIC = "npc/";
    static final String USUAL = "npc/alex/";
    static final String MERCHANT = "npc/merchant/";
    static final String STUMP = "npc/stump/";
    static final String AMELIE = "npc/amelie/";
    static final String BROKER = "npc/broker/";

    private static final String OWN = "skin/";

    private static final Pattern URL = Pattern.compile("\"url\"\\s*:\\s*\"https?://textures\\.minecraft\\.net/texture/([0-9a-fA-F]{16,64})\"");
    private static final Pattern KEY = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+");
    private static final Pattern NAME = Pattern.compile("[0-9a-f]{16}");
    private static final int KEEP_DAYS = 30;
    /** A skin has at most 16 KB; whatever is much bigger is something else. */
    private static final int MAX_BYTES = 128 * 1024;
    /** Several skins that come one after another are one new pack. */
    private static final long GATHER_TICKS = 40;

    private final JavaPlugin plugin;
    private final PackHost host;
    private final Path folder;
    /** Picture by its name, sorted: the pack must be the same after every start. */
    private final Map<String, byte[]> pictures = new TreeMap<>();
    /** Textures of other packs by the name of the skin. */
    private final Map<String, String> foreign = new TreeMap<>();
    private final Set<String> asked = new HashSet<>();
    /** Unpacked ones; as few as there are NPCs. */
    private final Map<String, BufferedImage> unpacked = new HashMap<>();
    private @Nullable SkinCanvas canvas;
    private @Nullable HttpClient http;
    private boolean waiting;

    public SkinLibrary(JavaPlugin plugin, PackHost host) {
        this.plugin = plugin;
        this.host = host;
        folder = plugin.getDataPath().resolve("skins");
    }

    public void start() {
        try {
            canvas = canvas(PackHost.bundled());
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Could not read the map of skins in the resource pack: NPCs keep the usual skins", e);
        }
        if (Files.isDirectory(folder)) {
            try (Stream<Path> files = Files.list(folder)) {
                for (Path file : files.filter(path -> path.getFileName().toString().matches("[0-9a-f]{16}\\.png")).toList()) {
                    if (Files.getLastModifiedTime(file).toInstant().isBefore(Instant.now().minus(Duration.ofDays(KEEP_DAYS)))) {
                        Files.delete(file); // nobody wears it any more
                    } else {
                        pictures.put(file.getFileName().toString().substring(0, 16), Files.readAllBytes(file));
                    }
                }
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING, "Could not read the skins of NPCs in " + folder, e);
            }
        }
    }

    /** From the bundled pack, because it belongs to the models there. @return null when there is none */
    static @Nullable SkinCanvas canvas(byte @Nullable [] pack) throws IOException {
        if (pack == null) {
            return null;
        }
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(pack))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                if (entry.getName().equals("assets/oculus/skin_map.json")) {
                    return new SkinCanvas(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
        }
        return null;
    }

    // ── clothes ──────────────────────────────────────────────────

    /** What a part of a body with these models is made of. */
    ItemStack item(String models, Part part) {
        BufferedImage skin = canvas == null ? null : picture(models);
        if (skin == null) {
            return item(models + part.model());
        }
        String limb = (part.name().endsWith("ARM") && !models.endsWith("_slim/") ? "wide/" : "") + part.model();
        SkinCanvas.Paint paint = canvas.paint(skin, limb);
        CustomModelData.Builder data = CustomModelData.customModelData();
        for (int color : paint.colors()) {
            data.addColor(Color.fromRGB(color));
        }
        for (boolean flag : paint.flags()) {
            data.addFlag(flag);
        }
        ItemStack item = item(SkinCanvas.FOLDER + limb);
        item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, data.build());
        return item;
    }

    static ItemStack item(String model) {
        ItemStack item = new ItemStack(Material.PAPER);
        item.setData(DataComponentTypes.ITEM_MODEL, Key.key("oculus", model));
        return item;
    }

    /** @return null when it is no skin of ours or is still on its way */
    private @Nullable BufferedImage picture(String models) {
        if (!models.startsWith(OWN)) {
            return null;
        }
        String name = models.substring(OWN.length(), models.lastIndexOf('_'));
        byte[] png = pictures.get(name);
        return png == null ? null : unpacked.computeIfAbsent(name, key -> {
            try {
                return ImageIO.read(new ByteArrayInputStream(png));
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING, "The skin " + key + " of an NPC is damaged", e);
                return null;
            }
        });
    }

    /** Whether {@link #item} gives the clothes themselves already, not only a place for them. */
    boolean ready(String models) {
        return !models.startsWith(OWN) || canvas != null && picture(models) != null;
    }

    /** @return folder of the item models for {@link #item}; {@link #seenBy} tells who can see them */
    String wear(NpcSkin skin) {
        if (skin.pack() != null) {
            String key = skin.pack().contains(":") ? skin.pack() : "minecraft:" + skin.pack();
            if (!KEY.matcher(key).matches()) {
                return USUAL;
            }
            String name = PackHost.hex(key.getBytes(StandardCharsets.UTF_8)).substring(0, 16);
            if (foreign.put(name, key) == null) {
                publishSoon();
            }
            return folder(name, skin.slim());
        }
        String hash = skin.texture() == null ? null : hash(skin.texture());
        if (hash == null) {
            return USUAL;
        }
        String name = hash.substring(0, 16);
        if (pictures.containsKey(name)) {
            touch(name);
        } else if (asked.add(name)) {
            download(hash, name);
        }
        return folder(name, skin.slim());
    }

    // ── pictures that are not from Mojang ────────────────────────

    /** Not on the main thread. @return its name; {@link #add} makes it known */
    String keep(byte[] ready) throws IOException {
        String name = PackHost.hex(ready).substring(0, 16);
        write(name, ready);
        return name;
    }

    private void write(String name, byte[] ready) throws IOException {
        Files.createDirectories(folder);
        Files.write(folder.resolve(name + ".png"), ready);
    }

    void add(String name, byte[] ready) {
        pictures.put(name, ready);
    }

    /** @param link where it is found again if somebody has deleted the file */
    String wear(String name, boolean slim, String link) {
        if (pictures.containsKey(name)) {
            touch(name);
        } else if (NAME.matcher(name).matches() && asked.add(name)) {
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
                try {
                    byte[] ready = prepare(SkinLink.download(client(), link));
                    write(name, ready);
                    if (plugin.isEnabled()) {
                        plugin.getServer().getScheduler().runTask(plugin, () -> add(name, ready));
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (IOException | SkinLink.Problem e) {
                    plugin.getLogger().warning("Could not download the skin " + link + " of an NPC again: " + e.getMessage());
                }
            });
        }
        return folder(name, slim);
    }

    synchronized HttpClient client() {
        if (http == null) {
            http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(); // follows no redirects
        }
        return http;
    }

    private static String folder(String name, boolean slim) {
        return OWN + name + (slim ? "_slim/" : "_wide/");
    }

    /** Whether the client of this player can draw a body with these models. */
    boolean seenBy(Player player, String models, ResourcePackTracker packs) {
        return packs.hasOculusPack(player) && (ready(models) || host.carries(player, models));
    }

    /** From the value of a profile property. @return null when there is no skin in it */
    static @Nullable String hash(String texture) {
        try {
            String json = new String(Base64.getDecoder().decode(texture), StandardCharsets.UTF_8);
            int skin = json.indexOf("\"SKIN\"");
            Matcher url = URL.matcher(json);
            return skin >= 0 && url.find(skin) ? url.group(1).toLowerCase(java.util.Locale.ROOT) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void touch(String name) {
        try {
            Files.setLastModifiedTime(folder.resolve(name + ".png"), FileTime.from(Instant.now()));
        } catch (IOException e) {
            plugin.getLogger().log(Level.FINE, "Could not touch the skin " + name, e);
        }
    }

    // ── download ─────────────────────────────────────────────────

    private void download(String hash, String name) {
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://textures.minecraft.net/texture/" + hash))
                .timeout(Duration.ofSeconds(20)).build();
        client().sendAsync(request, HttpResponse.BodyHandlers.ofInputStream()).thenApply(answer -> {
            try (var body = answer.body()) {
                byte[] picture = body.readNBytes(MAX_BYTES + 1);
                if (answer.statusCode() != 200 || picture.length > MAX_BYTES) {
                    throw new IOException("answer " + answer.statusCode() + ", " + picture.length + " bytes");
                }
                byte[] ready = prepare(picture);
                Files.createDirectories(folder);
                Files.write(folder.resolve(name + ".png"), ready);
                return ready;
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }).whenComplete((picture, error) -> {
            if (!plugin.isEnabled()) {
                return;
            }
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (error != null) {
                    asked.remove(name); // the next body asks again
                    plugin.getLogger().log(Level.WARNING, "Could not download the skin " + hash + " of an NPC", error);
                } else {
                    add(name, picture);
                }
            });
        });
    }

    /**
     * As the client does it with skins: old ones have no left arm and leg of their own, and the lower layer has no
     * holes.
     */
    static byte[] prepare(byte[] png) throws IOException {
        if (!small(png)) { // before it is unpacked: a small file may be a huge picture
            throw new IOException("not a skin");
        }
        BufferedImage skin = ImageIO.read(new ByteArrayInputStream(png));
        if (skin == null || skin.getWidth() != 64 || skin.getHeight() != 64 && skin.getHeight() != 32) {
            throw new IOException("not a skin");
        }
        BufferedImage full = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < skin.getHeight(); y++) {
            for (int x = 0; x < 64; x++) {
                full.setRGB(x, y, skin.getRGB(x, y));
            }
        }
        if (skin.getHeight() == 32) {
            mirror(full, 0, 16, 16, 48); // leg
            mirror(full, 40, 16, 32, 48); // arm
            boolean solid = true;
            for (int y = 0; y < 16; y++) {
                for (int x = 32; x < 64; x++) {
                    solid &= full.getRGB(x, y) >>> 24 >= 128;
                }
            }
            if (solid) { // a hat that was only a filled rectangle
                clear(full, 32, 0, 64, 16);
            }
        }
        opaque(full, 0, 0, 32, 16);
        opaque(full, 0, 16, 64, 32);
        opaque(full, 16, 48, 48, 64);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(full, "png", out);
        return out.toByteArray();
    }

    private static boolean small(byte[] picture) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(picture))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return false;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                return reader.getWidth(0) == 64 && reader.getHeight(0) <= 64;
            } finally {
                reader.dispose();
            }
        }
    }

    /** A limb of four faces of four pixels, as in a mirror. */
    private static void mirror(BufferedImage skin, int fromX, int fromY, int toX, int toY) {
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int face = y < 4 ? (x < 4 || x >= 12 ? -1 : x / 4) : new int[] {2, 1, 0, 3}[x / 4]; // sides change places
                if (face >= 0) {
                    skin.setRGB(toX + face * 4 + 3 - x % 4, toY + y, skin.getRGB(fromX + x, fromY + y));
                }
            }
        }
    }

    private static void clear(BufferedImage skin, int x1, int y1, int x2, int y2) {
        for (int y = y1; y < y2; y++) {
            for (int x = x1; x < x2; x++) {
                skin.setRGB(x, y, 0);
            }
        }
    }

    private static void opaque(BufferedImage skin, int x1, int y1, int x2, int y2) {
        for (int y = y1; y < y2; y++) {
            for (int x = x1; x < x2; x++) {
                skin.setRGB(x, y, skin.getRGB(x, y) | 0xFF000000);
            }
        }
    }

    // ── pack ─────────────────────────────────────────────────────

    private void publishSoon() {
        if (!waiting) {
            waiting = true;
            plugin.getServer().getScheduler().runTaskLater(plugin, this::publish, GATHER_TICKS);
        }
    }

    private void publish() {
        waiting = false;
        Map<String, byte[]> files = new HashMap<>();
        Set<String> names = new TreeSet<>();
        foreign.forEach((name, texture) -> models(files, names, name, texture));
        files.put("assets/minecraft/atlases/items.json", atlas(List.copyOf(new TreeSet<>(foreign.values()))));
        host.extend(files, names);
    }

    private static void models(Map<String, byte[]> files, Set<String> names, String name, String texture) {
        for (boolean slim : new boolean[] {true, false}) {
            String folder = folder(name, slim);
            names.add(folder);
            for (Part part : Part.USUAL) {
                boolean broad = !slim && part.name().endsWith("ARM");
                files.put("assets/oculus/items/" + folder + part.model() + ".json", bytes(
                        "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"oculus:item/" + folder + part.model() + "\"}}"));
                files.put("assets/oculus/models/item/" + folder + part.model() + ".json", bytes(
                        "{\"parent\":\"oculus:item/npc/" + (broad ? "wide/" : "") + part.model() + "\",\"textures\":{\"skin\":\""
                                + texture + "\",\"particle\":\"" + texture + "\"}}"));
            }
        }
    }

    /** Takes the place of the one in the bundled pack, so its texture is in it too. */
    private static byte[] atlas(List<String> textures) {
        StringBuilder json = new StringBuilder("{\"sources\":[{\"type\":\"minecraft:single\",\"resource\":\"minecraft:entity/player/slim/alex\"}");
        textures.forEach(texture -> json.append(",{\"type\":\"minecraft:single\",\"resource\":\"").append(texture).append("\"}"));
        return bytes(json.append("]}").toString());
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
