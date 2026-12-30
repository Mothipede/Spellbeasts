package kit;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Runs the kit from the project folder. See art/README.md.
 * {@code Main <beast>} paints, writes the Java and draws the preview sheets;
 * {@code Main items} makes the item icons; {@code Main all} does everything and the contact sheet;
 * {@code Main voices} makes the sounds, which take a minute and so are not part of "all".
 */
public final class Main {
    private static final Path PREVIEW = Path.of("build/art"), ASSETS = Path.of("src/main/resources/assets/spellbeasts/textures"),
        JOURNAL = ASSETS.resolve(Journal.FOLDER);

    /** Where the camera of the frame strips stands, see {@link Render.Camera}. */
    private static double yaw = 62;

    /** A creature with its canvases, ready to draw: one list of glow frames for each look. */
    private record Ready(Creature creature, Model model, Map<Creature.Look, List<Tex>> looks) {
        Tex tex(int look) { return looks.get(creature.looks().get(look)).getFirst(); }
        List<String> hidden(int look) { return creature.hidden(creature.looks().get(look)); }
        /** Number of the look that makes a movement: the first one, unless the model file names another. */
        int look(Anim a) { return a.look == null ? 0 : creature.looks().stream().map(Creature.Look::name).toList().indexOf(a.look); }
        /** The standing pose of a look: its own first animation, or idle. */
        Anim idle(int look) { return model.anims.values().stream().filter(a -> a.look != null && look(a) == look).findFirst().orElse(model.anims.get("idle")); }
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        if (args[0].equals("all")) {
            List<BufferedImage> day = new ArrayList<>(), night = new ArrayList<>();
            List<String> names = new ArrayList<>();
            for (String name : beasts.All.NAMES) {
                Ready r = make(name);
                sheets(r, List.of());
                day.add(portrait(r, 0, 35, 14, false, 330, 300, 62));
                night.add(portrait(r, 0, 35, 14, true, 330, 300, 62));
                names.add(r.model.id);
            }
            List<BufferedImage> tiles = new ArrayList<>(day);
            List<String> captions = new ArrayList<>(names);
            int columns = 4;
            while (tiles.size() % columns != 0) { tiles.add(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB)); captions.add(""); }
            tiles.addAll(night);
            for (String n : names) captions.add(n + ", night");
            save(Render.grid(columns, tiles, captions), Path.of("art/contact_sheet.png"));
            items();
        } else if (args[0].equals("items")) {
            items();
        } else if (args[0].equals("choose")) {
            Choose.main(java.util.Arrays.copyOfRange(args, 1, args.length));
        } else if (args[0].equals("voices")) {
            voices.Main.main(java.util.Arrays.copyOfRange(args, 1, args.length));
        } else {
            List<String> rest = new ArrayList<>(List.of(args).subList(1, args.length));
            Ready r = make(args[0]);
            String from = rest.stream().filter(w -> w.startsWith("from=")).findFirst().orElse("from=62");
            rest.remove(from);
            yaw = Double.parseDouble(from.substring(5));
            sheets(r, rest);
        }
    }

    private static void items() throws IOException {
        save(Journal.book(false), JOURNAL.resolve("book.png"));
        save(Journal.book(true), JOURNAL.resolve("book_gold.png"));
        for (String file : new String[] {"items", "mod", "curse"}) save(Icons.make(Path.of("art/" + file + ".icons"), ASSETS), PREVIEW.resolve(file + ".png"));
    }

    /** Loads, checks, paints and saves one creature. */
    private static Ready make(String name) throws Exception {
        Creature c = (Creature) Class.forName("beasts." + name).getDeclaredConstructor().newInstance();
        Model m = Model.load(Path.of("art/models/" + c.id() + ".model"));
        c.looks().stream().flatMap(look -> Check.flicker(m, c.hidden(look)).stream()).distinct().forEach(s -> System.out.println("FLICKER " + s));
        Map<Creature.Look, List<Tex>> looks = new java.util.LinkedHashMap<>();
        Path dir = ASSETS.resolve("entity/" + c.folder());
        for (Creature.Look look : c.looks()) {
            List<Tex> frames = new ArrayList<>();
            for (int i = 0; i < look.frames(); i++) {
                Tex t = new Tex(m);
                c.paint(t, look, i);
                t.finish();
                frames.add(t);
                if (look.glow() != null) save(t.image(t.glow), dir.resolve(look.glow() + (look.frames() > 1 ? "_" + i : "") + ".png"));
                else if (t.glows()) throw new IllegalStateException(look.name() + " glows but has no glow file");
            }
            save(frames.getFirst().image(frames.getFirst().base), dir.resolve(look.base() + ".png"));
            looks.put(look, frames);
        }
        BufferedImage head = Journal.head(c, looks.get(c.looks().getFirst()).getFirst());
        if (head != null && c.folder().equals(c.id())) save(head, JOURNAL.resolve(c.id() + ".png"));
        Path java = Path.of("src/client/java").resolve(m.pkg.replace('.', '/'));
        Files.createDirectories(java);
        if (!m.borrowed) Files.writeString(java.resolve(m.className + "Shape.java"), JavaGen.shape(m));
        Files.writeString(java.resolve(m.className + "Animations.java"), JavaGen.animations(m));
        return new Ready(c, m, looks);
    }

    /** Draws the view sheet, and the frame strips of all animations, or larger ones of the named animations. */
    private static void sheets(Ready r, List<String> only) throws IOException {
        List<BufferedImage> tiles = new ArrayList<>();
        List<String> captions = new ArrayList<>();
        double[][] views = {{0, 6}, {90, 6}, {180, 10}, {35, 16}, {-40, 8}, {145, 25}};
        String[] names = {"front", "left side", "back", "three-quarter", "low, from its right", "from behind"};
        for (int i = 0; i < views.length; i++) {
            tiles.add(portrait(r, 0, views[i][0], views[i][1], false, 480, 400, 0));
            captions.add(names[i]);
        }
        tiles.add(portrait(r, 0, 30, 8, true, 480, 400, 0));
        captions.add("night");
        for (boolean night : new boolean[] {false, true}) {
            Render far = new Render(160, 133, 1, new Render.Camera(60, 3, 30, 771, new double[] {0, 0.9, 0}), night, 0.8);
            far.model(r.tex(0), r.idle(0).at(0), r.hidden(0));
            far.player(0.6, 2.6);
            tiles.add(far.image(3));
            captions.add("30 blocks away" + (night ? ", night" : ""));
        }
        for (int i = 1; i < r.creature.looks().size(); i++) {
            tiles.add(portrait(r, i, 40, 12, false, 480, 400, 0));
            captions.add(r.creature.looks().get(i).name());
        }
        save(Render.grid(3, tiles, captions), PREVIEW.resolve(r.model.id + "_views.png"));
        save(textures(r), PREVIEW.resolve(r.model.id + "_textures.png"));

        tiles.clear();
        captions.clear();
        for (Anim a : r.model.anims.values()) {
            // "smash" shows all of it, "smash:20-34" a closer look at some ticks.
            String word = only.stream().filter(w -> w.split(":")[0].equals(a.name)).findFirst().orElse(null);
            if (only.isEmpty() ? a.borrowed : word == null) continue;
            String[] range = word == null || !word.contains(":") ? new String[] {"0", Double.toString(a.length)} : word.split(":")[1].split("-");
            double from = Double.parseDouble(range[0]), to = Double.parseDouble(range[1]);
            for (int i = 0; i < 8; i++) {
                double t = from + (to - from) * i / (a.loop ? 8 : 7);
                tiles.add(pose(r, a, t, only.isEmpty() ? 1 : 2));
                String phase = a.marks.length < 3 ? "" : t < a.marks[0] ? " wind-up" : t <= a.marks[0] + a.marks[1] ? " ACTIVE" : " recovery";
                captions.add(a.name + " " + Math.round(t) + phase);
            }
        }
        save(Render.grid(only.isEmpty() ? 8 : 4, tiles, captions), PREVIEW.resolve(r.model.id + "_anims.png"));
        save(warnings(r), PREVIEW.resolve(r.model.id + "_warnings.png"));
    }

    /** What a player 10 blocks away sees when each wind-up ends, next to the creature at rest and open: black shape, night, and night from the side. */
    private static BufferedImage warnings(Ready r) {
        List<BufferedImage> tiles = new ArrayList<>();
        List<String> captions = new ArrayList<>();
        Tex black = new Tex(r.model);
        for (int i = 0; i < black.base.length; i++) if ((r.tex(0).base[i] | r.tex(0).glow[i]) >>> 24 != 0) black.base[i] = 0xFF000000;
        for (Anim a : r.model.anims.values()) {
            if ((a.marks.length < 3 || a.borrowed) && !a.name.equals("idle") && !a.name.equals("open")) continue;
            double t = a.marks.length < 3 ? 0 : a.marks[0] - 1;
            for (int i = 0; i < 3; i++) {
                Render v = new Render(240, 250, 1, new Render.Camera(i == 2 ? 60 : 8, 3, 10, 771, new double[] {0, 1.4, 0}), i > 0, 0.8);
                v.model(i == 0 ? black : r.tex(r.look(a)), a.at(t), r.hidden(r.look(a)));
                tiles.add(v.image(1));
                captions.add(a.name + " " + Math.round(t));
            }
        }
        return Render.grid(6, tiles, captions);
    }

    /** One small picture of a moment in an animation, or one twice as large. */
    private static BufferedImage pose(Ready r, Anim a, double t, int zoom) {
        double[] box = bounds(r.model);
        double size = Math.max(box[1] * 1.25, Math.max(box[2], box[0] * 0.8));
        Render v = new Render(196 * zoom, 170 * zoom, 2, new Render.Camera(yaw, 10, 5.6 * size, 900 * zoom, new double[] {0, box[1] * 0.52, 0}), false, box[0] * 0.6);
        int look = r.look(a);
        List<Tex> frames = r.looks.get(r.creature.looks().get(look));
        Map<String, double[]> pose = a.at(t);
        if (a.over != null) r.model.anims.get(a.over).at(t).forEach((part, add) -> pose.merge(part, add, (x, y) -> {
            for (int i = 0; i < 9; i++) x[i] += y[i];
            return x;
        }));
        v.model(frames.get((int) (t / 3) % frames.size()), pose, r.hidden(look));
        return v.image(1);
    }

    /** One look in its idle pose, filling the picture, or at a fixed scale (pixels to a block). Straight and fixed views show the player beside it. */
    private static BufferedImage portrait(Ready r, int look, double yaw, double pitch, boolean night, int w, int h, double scale) {
        double[] box = bounds(r.model);
        double size = Math.max(box[1] * 1.15, Math.max(box[2] * 0.85, box[0] * 0.7)), focal = 900;
        double distance = scale > 0 ? focal / scale : focal * size / (h * 0.8);
        Render v = new Render(w, h, 2, new Render.Camera(yaw, pitch, distance, focal, new double[] {0, scale > 0 ? 1.4 : box[1] * 0.5, 0}), night, box[0] * 0.6);
        v.model(r.looks.get(r.creature.looks().get(look)).getFirst(), r.idle(look).at(0), r.hidden(look));
        double rad = Math.toRadians(yaw), beside = box[0] * 0.5 + 0.7 + box[2] * 0.42 * Math.abs(Math.sin(rad));
        if (scale > 0 || Math.abs(yaw) % 90 == 0) v.player(Math.cos(rad) * beside, -Math.sin(rad) * beside);
        return v.image(1);
    }

    /** Width, height and length in blocks at rest. Upright flat boxes are left out, wings count. */
    static double[] bounds(Model m) {
        double[] lo = {9, 9, 9}, hi = {-9, -9, -9};
        Map<Model.Part, Xf> at = m.transforms(Map.of());
        for (Model.Box b : m.boxes.values()) if (!b.plane() || b.h == 0) for (Model.Face f : Model.Face.values()) for (double[] c : Model.corners(b, f)) {
            double[] p = at.get(b.part).point(c);
            for (int i = 0; i < 3; i++) { lo[i] = Math.min(lo[i], p[i]); hi[i] = Math.max(hi[i], p[i]); }
        }
        return new double[] {hi[0] - lo[0], hi[1], hi[2] - lo[2]};
    }

    /** Base and glow textures of the first look, enlarged on a checkerboard. */
    private static BufferedImage textures(Ready r) {
        Tex t = r.tex(0);
        int z = Math.max(2, 1000 / t.w);
        return Render.canvas(t.w * z, (t.h * 2 + 2) * z, g -> {
            for (int y = 0; y < t.h * 2 + 2; y += 4) for (int x = 0; x < t.w; x += 4) {
                g.setColor(new java.awt.Color((x + y) / 4 % 2 == 0 ? 0x5A5F68 : 0x666B75));
                g.fillRect(x * z, y * z, 4 * z, 4 * z);
            }
            g.drawImage(t.image(t.base), 0, 0, t.w * z, t.h * z, null);
            g.drawImage(t.image(t.glow), 0, (t.h + 2) * z, t.w * z, t.h * z, null);
        });
    }

    /** Saves a picture, making its folder first. */
    static void save(BufferedImage img, Path file) {
        try {
            Files.createDirectories(file.getParent());
            ImageIO.write(img, "png", file.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
