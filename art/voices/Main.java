package voices;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.imageio.ImageIO;
import kit.Render;

/** Makes the creatures' sounds, see art/README.md. Every file comes out the same on each run, so git shows only what was changed. */
public final class Main {
    private static final Path SOUNDS = Path.of("src/main/resources/assets/spellbeasts/sounds"), PREVIEW = Path.of("build/art/voices");
    /** See {@link Vorbis#encode}. At 8 the coding noise lies 19 decibels below the sound at the bottom and 11 at the top. */
    private static final double QUALITY = 8;

    /** A creature's pictures, and its first take of each sound for the comparison. */
    private static final Map<String, List<BufferedImage>> TILES = new LinkedHashMap<>();
    private static final Map<String, List<String>> CAPTIONS = new LinkedHashMap<>();
    private static final Map<String, double[]> SHAPES = new LinkedHashMap<>();
    private static String only;
    private static long bytes;

    /** @param args a part of a name, to make only those */
    public static void main(String[] args) throws IOException {
        only = args.length == 0 ? "" : args[0];
        System.out.println("sound                                    seconds  peak   loud  level  pitch   bytes");
        Recipes.all();
        // Their beasts are built on other branches. Asked for by name, so that no file lies in the mod that nothing plays.
        if (!only.isEmpty()) Recipes.waiting();
        for (String creature : TILES.keySet()) {
            Files.createDirectories(PREVIEW);
            ImageIO.write(Render.grid(6, TILES.get(creature), CAPTIONS.get(creature)), "png", PREVIEW.resolve(creature + ".png").toFile());
        }
        closest();
        System.out.println(bytes / 1024 + " KB in all");
    }

    /**
     * Makes all takes of one sound.
     *
     * @param name creature and sound, such as {@code "emberwolf/howl"}: folder and file name in the mod
     * @param loudness see {@link Measure#loudness}. See {@link Recipes} for the usual ones.
     */
    static void make(String name, int takes, double loudness, Function<Take, Sound> recipe) {
        if (!name.contains(only)) return;
        String creature = name.substring(0, name.indexOf('/'));
        for (int i = 0; i < takes; i++) {
            float[] sound = recipe.apply(new Take(name, i)).finish(loudness);
            byte[] file = Vorbis.encode(sound, Sound.RATE, QUALITY);
            Path path = SOUNDS.resolve(name + (takes > 1 ? i + 1 : "") + ".ogg");
            try {
                Files.createDirectories(path.getParent());
                Files.write(path, file);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            bytes += file.length;
            System.out.printf(java.util.Locale.ROOT, "%-40s %6.2f  %5.2f  %5.1f  %5.1f  %5d  %6d%n", name + " " + (i + 1), sound.length / (double) Sound.RATE,
                Measure.peak(sound), Measure.loudness(sound), Measure.level(sound), Measure.pitch(sound), file.length);
            TILES.computeIfAbsent(creature, c -> new ArrayList<>()).add(Measure.picture(sound));
            CAPTIONS.computeIfAbsent(creature, c -> new ArrayList<>()).add(name.substring(creature.length() + 1) + " " + (i + 1));
            if (i == 0) SHAPES.put(name, Measure.shape(sound));
        }
    }

    /** Names the sounds of two creatures that are most alike: a player should know who it is without looking. */
    private static void closest() {
        record Pair(String a, String b, double distance) {}
        List<Pair> pairs = new ArrayList<>();
        List<String> names = new ArrayList<>(SHAPES.keySet());
        for (String a : names) for (String b : names.subList(0, names.indexOf(a))) {
            if (!a.split("/")[0].equals(b.split("/")[0])) pairs.add(new Pair(a, b, Measure.distance(SHAPES.get(a), SHAPES.get(b))));
        }
        pairs.sort((a, b) -> Double.compare(a.distance, b.distance));
        for (Pair p : pairs.subList(0, Math.min(10, pairs.size()))) System.out.printf(java.util.Locale.ROOT, "alike: %4.1f dB  %s  %s%n", p.distance, p.a, p.b);
    }

    private Main() {}
}