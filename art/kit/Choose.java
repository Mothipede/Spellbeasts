package kit;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pictures to choose skins from, without the game: {@code Main choose [out=folder] [names...]}. Each beast stands on the ground of its
 * own biome, skins A and B and both rare ones, at rest and at the end of a wind-up. Nothing in the mod's own files is touched.
 */
public final class Choose {
    /** Under water. */
    private static final Render.Place DEPTHS = new Render.Place(0xFF27597E, 0xFF5F7F86, 0xFF54747C, 0xFF496870, 0.95);
    private static final Render.Place SAND = new Render.Place(0xFFB9D3EC, 0xFFE3D6A6, 0xFFDBCD9A, 0xFFD1C28D, 1),
        FOREST = new Render.Place(0xFF9DB8C4, 0xFF5F7F3C, 0xFF527235, 0xFF48652E, 1), JUNGLE = new Render.Place(0xFF9CC4B4, 0xFF5AA33A, 0xFF4B9130, 0xFF3F7F29, 1),
        STONE = new Render.Place(0xFFC4D6E6, 0xFF93958F, 0xFF858781, 0xFF777973, 1), SEA = new Render.Place(0xFF8FB4D6, 0xFFB9AE8A, 0xFFA99F7D, 0xFF998F70, 1),
        SWAMP = new Render.Place(0xFF93A08E, 0xFF5E6A3E, 0xFF525D36, 0xFF46502E, 1), SNOW = new Render.Place(0xFFA9C6E4, 0xFFEFF5F8, 0xFFE4EDF2, 0xFFD8E4EC, 1),
        CAVE = new Render.Place(0xFF2C2C32, 0xFF7E7E82, 0xFF707074, 0xFF626266, 0.82), DEEP = new Render.Place(0xFF1E1E26, 0xFF55555E, 0xFF4A4A53, 0xFF3F3F48, 0.82),
        NETHER = new Render.Place(0xFF3A1210, 0xFF7E3533, 0xFF6E2C2B, 0xFF5E2423, 0.9);

    /**
     * One beast in the pictures.
     *
     * @param looks  names of the four looks: A, B, rare A, rare B
     * @param strike the attack of an ordinary and of a rare one that is shown
     * @param lit    what is added to the name of a look while it strikes
     * @param size   how much larger the rare one is
     */
    private record Beast(String painter, Render.Place place, String looks, String strike, String rare, String lit, double size) { }

    private static final List<Beast> BEASTS = List.of(
        new Beast("Razorback", Render.MEADOW, "razorback|b|rare|rare_b", "charge", "rampage", "", 1.15),
        new Beast("Rattlequill", Render.MEADOW, "rattlequill|b|rare|rare_b", "volley", "lances", "", 1.3),
        new Beast("MendingStag", FOREST, "stag|b|rare|rare b", "antler_toss", "whirl", "", 1.3),
        new Beast("Owl", FOREST, "owl|b|rare|rare b", "talons", "stare", " flare", 1.35),
        new Beast("Mockmonkey", JUNGLE, "mockmonkey|B|rare|B rare", "pounce", "frenzy", " copying", 1.4),
        new Beast("Switchtail", JUNGLE, "usual|b|rare|rare_b", "snare", "lash", " 3", 1.4),
        new Beast("Dartfrog", JUNGLE, "usual|B|rare|B rare", "darts", "spines", " swollen", 1.4),
        new Beast("Goldwing", STONE, "goldwing|b|rare|rare_b", "feathers", "storm", "_lit", 1.5),
        new Beast("Kitefox", STONE, "usual|b|rare|rare_b", "gust", "downburst", "_charged", 1.3),
        new Beast("Anvilback", SAND, "anvilback|B|rare|rare B", "stamp", "quake", ", hot", 1.15),
        new Beast("Scorpion", SAND, "usual|B|rare|rare B", "sting", "twin_sting", ", venom", 1.25),
        new Beast("Riptail", SEA, "riptail|riptail_b|riptail_rare|riptail_rare_b", "bite", "maelstrom", "_saw", 1.4),
        new Beast("Stormheron", SEA, "stormheron|b|rare|rare_b", "call", "call_cage", "_calling", 1.35),
        new Beast("Squid", DEPTHS, "squid|squid_b|squid_rare|squid_rare_b", "dart", "dart", "_hood", 1.3),
        new Beast("Gravemare", SWAMP, "usual|b|rare|rare_b", "rear", "grave_fire", "_flare", 1.1),
        new Beast("Newt", SWAMP, "usual|b|rare|rare_b", "snap", "flail", "_mend", 1.25),
        new Beast("Rimehare", SNOW, "rimehare|b|rare|rare b", "kick", "thorns", "", 1.45),
        new Beast("IceBear", SNOW, "coat|b|rare|rare b", "paw", "slam", "", 1.3),
        new Beast("Penguin", SNOW, "penguin|b|rare|rare b", "jabs", "rift", "", 1.2),
        new Beast("Hushmoth", CAVE, "usual|b|rare|rare_b", "dust_kiss", "gale", "_flare", 1.35),
        new Beast("Quarrymole", CAVE, "usual|b|rare|rare_b", "rake", "rake", "_flare", 1.25),
        new Beast("Leadtoad", DEEP, "leadtoad|B|rare|rare, B", "heavy", "lash", ", hot", 1.25),
        new Beast("WebSpider", DEEP, "web_spider|B|rare|rare, B", "bite", "flurry", ", silk", 1.2),
        new Beast("RockBeetle", DEEP, "rock_beetle|B|rare|rare, B", "bite", "shatter", ", full", 1.3),
        new Beast("Bat", DEEP, "usual|b|rare|rare_b", "shriek", "echo", "", 1.3),
        new Beast("Emberwolf", NETHER, "packmate|packmate, second skin|rare|rare, second skin", "howl", "harry", "", 1.2),
        new Beast("LavaLizard", NETHER, "usual|usual, second skin|rare|rare, second skin", "furnace", "eruption", "", 1.35));

    /** Those whose rare ones have a shape of their own, with the painter of that and how large the game draws it. */
    private static final Map<String, Map.Entry<String, Double>> OTHER_SHAPE = Map.of("Stormheron", Map.entry("StormheronRare", 0.7));

    /** How far above the ground some of them hang, in pixels. */
    private static final Map<String, Double> HANG = Map.of("Squid", 9.0, "Hushmoth", 5.0);

    private static final int WIDE = 520, HIGH = 440;

    public static void main(String[] args) throws Exception {
        List<String> only = new ArrayList<>(List.of(args));
        String out = only.stream().filter(a -> a.startsWith("out=")).findFirst().orElse("out=build/art/choose");
        only.remove(out);
        if (!only.isEmpty() && only.getFirst().equals("film")) {
            film(only.subList(1, only.size()), Path.of(out.substring(4)));
            return;
        }
        for (Beast b : BEASTS) {
            if (!only.isEmpty() && !only.contains(b.painter)) continue;
            Map.Entry<String, Double> other = OTHER_SHAPE.getOrDefault(b.painter, Map.entry(b.painter, 1.0));
            Creature usual = creature(b.painter), rare = creature(other.getKey());
            Model usualModel = model(usual), rareModel = model(rare);
            double rareSize = b.size * other.getValue();
            String[] looks = b.looks.split("\\|");
            BufferedImage sheet = new BufferedImage(WIDE * 4, HIGH * 2, BufferedImage.TYPE_INT_RGB);
            StringBuilder said = new StringBuilder(String.format("%-12s", b.painter));
            Creature.Look[] looksOf = new Creature.Look[8];
            List<Map<String, double[]>> poses = new ArrayList<>();
            // What flies or swims hangs above the ground.
            double[] room = new double[4], tall = new double[4], middle[] = new double[8][];
            for (int i = 0; i < 8; i++) {
                String name = looks[i % 4];
                Creature c = i % 4 > 1 ? rare : usual;
                Model m = i % 4 > 1 ? rareModel : usualModel;
                looksOf[i] = look(c, name, i < 4 ? "" : b.lit);
                Anim idle = m.anims.values().stream().filter(a -> name.equals(a.look)).findFirst().orElse(m.anims.get("idle")), strike = m.anims.get(i % 4 > 1 ? b.rare : b.strike);
                if (b.painter.equals("Squid")) idle = m.anims.get("swim");
                if (idle.marks.length > 0) idle = m.anims.get("idle");
                Map<String, double[]> pose = i < 4 ? idle.at(0) : strike.at(Math.max(0, strike.marks[0] - 1));
                if (HANG.containsKey(b.painter)) pose.computeIfAbsent("whole", n -> new double[9])[4] += HANG.get(b.painter);
                // What sticks in its back doesn't grow with it.
                if (b.painter.equals("Razorback") && i % 4 > 1) for (int n = 1; n < 10; n++) for (int k = 6; k < 9; k++) pose.computeIfAbsent("rare_" + n, x -> new double[9])[k] += 1 / b.size - 1;
                poses.add(pose);
                double[] reach = reach(m, c.hidden(looksOf[i]), pose, i % 4 > 1 ? rareSize : 1);
                // The Leadtoad swings its ball so far that the two ordinary ones would be dots beside it.
                int row = b.painter.equals("Leadtoad") && i > 5 ? 2 : i / 4;
                middle[i] = reach;
                tall[row] = Math.max(tall[row], reach[1]);
                room[row] = Math.max(room[row], Math.max(reach[1] * 0.95, reach[0] * 1.3));
            }
            for (int i = 0; i < 8; i++) {
                Creature c = i % 4 > 1 ? rare : usual;
                Model m = i % 4 > 1 ? rareModel : usualModel;
                int row = b.painter.equals("Leadtoad") && i > 5 ? 2 : i / 4;
                double yaw = i > 3 ? 62 : b.painter.equals("Hushmoth") ? 155 : b.painter.equals("Scorpion") ? 14 : 40;
                sheet.getGraphics().drawImage(picture(c, m, b.place, looksOf[i], poses.get(i), yaw, i % 4 > 1 ? rareSize : 1, room[row], tall[row], middle[i]), WIDE * (i % 4), HIGH * (i / 4), null);
                if (i < 4) said.append(String.format("  %s", audit(m, c, looksOf[i])));
            }
            System.out.println(said);
            Main.save(sheet, Path.of(out.substring(4)).resolve(usual.id() + ".png"));
        }
    }

    private static Creature creature(String painter) throws ReflectiveOperationException {
        return (Creature) Class.forName("beasts." + painter).getDeclaredConstructor().newInstance();
    }

    /** Its model, checked for planes that flicker. */
    private static Model model(Creature c) throws java.io.IOException {
        Model m = Model.load(Path.of("art/models/" + c.id() + ".model"));
        Check.flicker(m, List.of()).forEach(s -> System.out.println("FLICKER " + s));
        return m;
    }

    /** One animation as pictures, one for every two ticks, with the player beside it: film Painter anim look size. Names after that are boxes to leave out. */
    private static void film(List<String> what, Path out) throws Exception {
        Beast b = BEASTS.stream().filter(k -> k.painter.equals(what.getFirst())).findFirst()
            .orElse(new Beast(what.getFirst(), SEA, "", "", "", "", 1));
        Creature c = creature(b.painter);
        Model m = model(c);
        Creature.Look look = look(c, what.get(2), "");
        double size = Double.parseDouble(what.get(3));
        List<String> hidden = new ArrayList<>(c.hidden(look));
        hidden.addAll(what.subList(4, what.size()));
        List<Tex> glows = new ArrayList<>();
        for (int i = 0; i < look.frames(); i++) {
            Tex t = new Tex(m);
            c.paint(t, look, i);
            t.finish();
            glows.add(t);
        }
        Anim a = m.anims.get(what.get(1));
        Render.place = b.place;
        for (int i = 0; i * 2 < a.length; i++) {
            Render v = new Render(640, 480, 2, new Render.Camera(40, 8, 12, 900, new double[] {0.5, 2, 0}), false, Main.bounds(m)[0] * 0.6 * size);
            v.size = size;
            v.player(2.7, -0.4);
            v.model(glows.get(i * 2 / 3 % glows.size()), a.at(i * 2), hidden);
            Main.save(v.image(1), out.resolve(String.format("%s_%s_%03d.png", c.id(), a.name, i)));
        }
    }

    /** The look of this name that lights up while it strikes, or the usual one when it has none. */
    private static Creature.Look look(Creature c, String name, String lit) {
        return c.looks().stream().filter(l -> l.name().equals(name + lit)).findFirst()
            .orElseGet(() -> c.looks().stream().filter(l -> l.name().equals(alone(name, lit))).findFirst()
                .orElseGet(() -> c.looks().stream().filter(l -> l.name().equals(name)).findFirst().orElseThrow()));
    }

    /** Some name the light of their first skin without the skin: "flare", not "usual_flare". */
    private static String alone(String name, String lit) {
        return List.of("usual", "owl", "goldwing", "stormheron", "mockmonkey", "rock_beetle", "web_spider").contains(name) ? lit.replaceFirst("^[ _,]+", "") : "";
    }

    private static Tex paint(Creature c, Model m, Creature.Look look) {
        Tex t = new Tex(m);
        c.paint(t, look, 0);
        t.finish();
        return t;
    }

    /** All four are seen from the same distance, so that one can compare their sizes. */
    private static BufferedImage picture(Creature c, Model m, Render.Place place, Creature.Look look, Map<String, double[]> pose, double yaw, double size, double room, double tall, double[] middle) {
        Render.place = place;
        double focal = 900;
        Render v = new Render(WIDE, HIGH, 2, new Render.Camera(yaw, 12, focal * room / (HIGH * 0.72), focal, new double[] {middle[2], Math.min(room * 0.55, tall * 0.42), middle[3]}), false, Main.bounds(m)[0] * 0.6 * size);
        v.size = size;
        v.model(paint(c, m, look), pose, c.hidden(look));
        return v.image(1);
    }

    /** How far it reaches from its middle to any side, how high it is, and where its middle is (x and z), in blocks. */
    private static double[] reach(Model m, List<String> hidden, Map<String, double[]> pose, double size) {
        Map<Model.Part, Xf> at = m.transforms(pose);
        List<double[]> corners = new ArrayList<>();
        for (Model.Box b : m.boxes.values()) if (!Creature.hides(hidden, b)) for (Model.Face f : Model.Face.values()) for (double[] corner : Model.corners(b, f)) corners.add(at.get(b.part).point(corner));
        double[] out = new double[4];
        for (int k = 0; k < 3; k += 2) {
            int axis = k;
            out[2 + k / 2] = size * (corners.stream().mapToDouble(p -> p[axis]).min().orElse(0) + corners.stream().mapToDouble(p -> p[axis]).max().orElse(0)) / 2;
        }
        for (double[] p : corners) {
            out[0] = Math.max(out[0], Math.hypot(size * p[0] - out[2], size * p[2] - out[3]));
            out[1] = Math.max(out[1], size * p[1]);
        }
        return out;
    }

    /**
     * How restless a skin is: the share of neighbouring pixels on one face that differ a lot, in percent; how many families of colour cover more
     * than 3 % of it; its mean brightness; and the share of it that glows.
     */
    private static String audit(Model m, Creature c, Creature.Look look) {
        Tex t = paint(c, m, look);
        int pairs = 0, jumps = 0, all = 0, glows = 0;
        double bright = 0;
        int[] hues = new int[13];
        for (Model.Box b : m.boxes.values()) {
            if (b.shares != null || b.plane() || Creature.hides(c.hidden(look), b)) continue;
            for (Model.Face f : Model.Face.values()) {
                int[] r = b.faceRect(f);
                for (int y = 0; y < r[3]; y++) for (int x = 0; x < r[2]; x++) {
                    int at = (r[1] + y) * t.w + r[0] + x, col = t.base[at];
                    if (col >>> 24 == 0) continue;
                    all++;
                    if (t.glow[at] >>> 24 != 0) glows++;
                    bright += light(col);
                    float[] hsb = java.awt.Color.RGBtoHSB(col >> 16 & 255, col >> 8 & 255, col & 255, null);
                    hues[hsb[1] < 0.18 || hsb[2] < 0.13 ? 12 : (int) (hsb[0] * 12 + 0.5) % 12]++;
                    if (x + 1 < r[2] && t.base[at + 1] >>> 24 != 0) { pairs++; if (far(col, t.base[at + 1])) jumps++; }
                    if (y + 1 < r[3] && t.base[at + t.w] >>> 24 != 0) { pairs++; if (far(col, t.base[at + t.w])) jumps++; }
                }
            }
        }
        int families = 0;
        for (int h : hues) if (h > all * 0.03) families++;
        return String.format("busy %4.1f hues %d light %3.0f glow %4.1f |", 100.0 * jumps / pairs, families, bright / all, 100.0 * glows / all);
    }

    private static double light(int c) { return 0.3 * (c >> 16 & 255) + 0.59 * (c >> 8 & 255) + 0.11 * (c & 255); }

    private static boolean far(int a, int b) {
        int r = (a >> 16 & 255) - (b >> 16 & 255), g = (a >> 8 & 255) - (b >> 8 & 255), l = (a & 255) - (b & 255);
        return Math.sqrt(r * r * 0.3 + g * g * 0.59 + l * l * 0.11) > 26;
    }
}
