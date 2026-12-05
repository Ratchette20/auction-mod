package net.ahmod.auctionhouse.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import net.ahmod.auctionhouse.AuctionHouseMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * User-importable interface styles ("theme packs"), shared by every screen of the mod.
 *
 * Folder: config/auctionhouse/themes/
 *   <name>/theme.json      colors (all optional, see KEYS)
 *   <name>/background.png  optional image drawn behind every window (stretched to the window)
 *   <name>/head.png        optional fallback head texture
 *   <name>.zip             a zipped pack; it is extracted automatically
 *   selected.txt           name of the active pack (written by /ahtheme use)
 *
 * Priority for a color: theme pack > config/auctionhouse-theme.toml > built-in default.
 */
public final class ThemeManager {

    public static final String[] KEYS = {
            "background", "panel", "panelLight", "border", "itemBorder", "itemBorderSelected",
            "offerBorder", "offerBorderReady", "accent", "accentBright", "positive",
            "text", "textDim", "textMuted"
    };

    private static final long MAX_FILE_BYTES = 4L * 1024 * 1024;
    private static final int MAX_IMAGE_SIDE = 4096;

    private static final Map<String, String> colors = new HashMap<>();
    private static String active = "";
    private static boolean loaded = false;

    private static ResourceLocation bgTexture, headTexture;
    private static int bgW, bgH;

    private ThemeManager() {}

    // ------------------------------------------------------------------ paths
    public static Path themesDir() {
        Path p = FMLPaths.CONFIGDIR.get().resolve("auctionhouse").resolve("themes");
        try { Files.createDirectories(p); } catch (IOException ignored) {}
        return p;
    }

    private static boolean validName(String n) {
        return n != null && n.matches("[A-Za-z0-9_\\-]{1,40}");
    }

    public static String activeName() { ensureLoaded(); return active; }

    // ------------------------------------------------------------------ API used by Theme
    /** @return hex string from the active pack for this key, or null. */
    public static String color(String key) {
        ensureLoaded();
        return colors.get(key);
    }

    public static ResourceLocation backgroundTexture() { ensureLoaded(); return bgTexture; }
    public static int backgroundWidth() { return bgW; }
    public static int backgroundHeight() { return bgH; }
    public static ResourceLocation headTexture() { ensureLoaded(); return headTexture; }

    private static void ensureLoaded() {
        if (!loaded) reload();
    }

    // ------------------------------------------------------------------ list / select
    public static List<String> list() {
        extractZips();
        List<String> names = new ArrayList<>();
        try (Stream<Path> s = Files.list(themesDir())) {
            s.filter(Files::isDirectory).forEach(p -> {
                if (validName(p.getFileName().toString())) names.add(p.getFileName().toString());
            });
        } catch (IOException ignored) {}
        Collections.sort(names);
        return names;
    }

    /** @return null if OK, else an error message. */
    public static String use(String name) {
        extractZips();
        if (!validName(name) || !Files.isDirectory(themesDir().resolve(name))) return "Style introuvable : " + name;
        writeSelected(name);
        reload();
        return null;
    }

    public static void reset() {
        writeSelected("");
        reload();
    }

    private static void writeSelected(String name) {
        try {
            Files.writeString(themesDir().resolve("selected.txt"), name, StandardCharsets.UTF_8);
        } catch (IOException e) {
            AuctionHouseMod.LOGGER.warn("Cannot write selected theme", e);
        }
    }

    // ------------------------------------------------------------------ load
    public static void reload() {
        loaded = true;
        extractZips();
        colors.clear();
        releaseTextures();
        active = "";

        Path dir = themesDir();
        try {
            Path sel = dir.resolve("selected.txt");
            if (Files.exists(sel)) active = Files.readString(sel, StandardCharsets.UTF_8).trim();
        } catch (IOException ignored) {}
        if (!validName(active) || !Files.isDirectory(dir.resolve(active))) {
            active = "";
            return;
        }

        Path pack = dir.resolve(active);
        Path json = pack.resolve("theme.json");
        if (Files.isRegularFile(json)) {
            try (Reader r = Files.newBufferedReader(json, StandardCharsets.UTF_8)) {
                JsonElement root = JsonParser.parseReader(r);
                if (root.isJsonObject()) {
                    JsonObject o = root.getAsJsonObject();
                    for (String k : KEYS) {
                        if (o.has(k) && o.get(k).isJsonPrimitive()) colors.put(k, o.get(k).getAsString());
                    }
                }
            } catch (Exception e) {
                AuctionHouseMod.LOGGER.warn("Invalid theme.json in pack {}", active, e);
            }
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        int[] size = new int[2];
        bgTexture = loadTexture(pack.resolve("background.png"), "auctionhouse_theme_bg", size);
        bgW = size[0];
        bgH = size[1];
        headTexture = loadTexture(pack.resolve("head.png"), "auctionhouse_theme_head", new int[2]);
    }

    private static ResourceLocation loadTexture(Path file, String name, int[] sizeOut) {
        try {
            if (!Files.isRegularFile(file) || Files.size(file) > MAX_FILE_BYTES) return null;
            try (InputStream in = Files.newInputStream(file)) {
                NativeImage img = NativeImage.read(in);
                if (img.getWidth() > MAX_IMAGE_SIDE || img.getHeight() > MAX_IMAGE_SIDE) {
                    img.close();
                    return null;
                }
                sizeOut[0] = img.getWidth();
                sizeOut[1] = img.getHeight();
                return Minecraft.getInstance().getTextureManager().register(name, new DynamicTexture(img));
            }
        } catch (Exception e) {
            AuctionHouseMod.LOGGER.warn("Cannot load theme image {}", file, e);
            return null;
        }
    }

    private static void releaseTextures() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            if (bgTexture != null) mc.getTextureManager().release(bgTexture);
            if (headTexture != null) mc.getTextureManager().release(headTexture);
        }
        bgTexture = null;
        headTexture = null;
        bgW = bgH = 0;
    }

    // ------------------------------------------------------------------ export template
    /** Writes themes/<name>/theme.json filled with the colors currently in use, to be edited. */
    public static String export(String name) {
        if (!validName(name)) return "Nom invalide (lettres, chiffres, - et _ uniquement).";
        Path pack = themesDir().resolve(name);
        if (Files.exists(pack.resolve("theme.json"))) return "Ce style existe déjà : " + name;
        try {
            Files.createDirectories(pack);
            StringBuilder sb = new StringBuilder("{\n");
            for (int i = 0; i < KEYS.length; i++) {
                int argb = Theme.byKey(KEYS[i]);
                sb.append(String.format("  \"%s\": \"#%08X\"%s\n", KEYS[i], argb, i < KEYS.length - 1 ? "," : ""));
            }
            sb.append("}\n");
            Files.writeString(pack.resolve("theme.json"), sb.toString(), StandardCharsets.UTF_8);
            Files.writeString(pack.resolve("LISEZMOI.txt"),
                    "Modifiez theme.json (couleurs #RRGGBB ou #AARRGGBB).\n"
                            + "Optionnel : ajoutez background.png (fond des fenêtres) et head.png (tête par défaut).\n"
                            + "Puis en jeu : /ahtheme use " + name + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "Erreur d'écriture : " + e.getMessage();
        }
        return null;
    }

    // ------------------------------------------------------------------ zip import
    /** Extracts themes/*.zip into themes/<zipname>/ (only theme.json, background.png, head.png). */
    private static void extractZips() {
        Path dir = themesDir();
        try (Stream<Path> s = Files.list(dir)) {
            for (Path zip : (Iterable<Path>) s.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip"))::iterator) {
                String fn = zip.getFileName().toString();
                String name = fn.substring(0, fn.length() - 4);
                if (!validName(name)) continue;
                Path target = dir.resolve(name);
                if (Files.exists(target)) continue;
                extractZip(zip, target);
            }
        } catch (IOException ignored) {}
    }

    private static void extractZip(Path zip, Path target) {
        Set<String> allowed = Set.of("theme.json", "background.png", "head.png");
        long total = 0;
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            Files.createDirectories(target);
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String entry = e.getName().replace('\\', '/');
                String base = entry.substring(entry.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
                if (!allowed.contains(base)) continue; // ignore anything else (also prevents zip-slip)
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > 3 * MAX_FILE_BYTES) throw new IOException("Pack trop gros");
                    bos.write(buf, 0, n);
                }
                Files.write(target.resolve(base), bos.toByteArray());
            }
        } catch (IOException ex) {
            AuctionHouseMod.LOGGER.warn("Cannot import theme zip {}", zip, ex);
        }
    }
}
