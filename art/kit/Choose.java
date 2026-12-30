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
     */
    private record Beast(String painter, Render.Place place, String looks, String strike, String rare, String lit) { }

    private static final List<Beast> BEASTS = List.of(
        new Beast("Razorback", Render.MEADOW, "razorback|b|rare|rare_b", "charge", "rampage", ""),
        new Beast("Rattlequill", Render.MEADOW, "rattlequill|b|rare|rare_b", "volley", "lances", ""),
        new Beast("MendingStag", FOREST, "stag|b|rare|rare b", "antler_toss", "whirl", ""),
        new Beast("Owl", FOREST, "owl|b|rare|rare b", "talons", "stare", " flare"),
        new Beast("Mockmonkey", JUNGLE, "mockmonkey|B|rare|B rare", "pounce", "frenzy", " copying"),
        new Beast("Switchtail", JUNGLE, "usual|b|rare|rare_b", "snare", "lash", " 3"),
        new Beast("Dartfrog", JUNGLE, "usual|B|rare|B rare", "darts", "spines", " swollen"),
        new Beast("Goldwing", STONE, "goldwing|b|rare|rare_b", "feathers", "storm", "_lit"),
        new Beast("Kitefox", STONE, "usual|b|rare|rare_b", "gust", "downburst", "_charged"),
        new Beast("Anvilback", SAND, "anvilback|B|rare|rare B", "stamp", "quake", ", hot"),
        new Beast("Scorpion", SAND, "usual|B|rare|rare B", "sting", "twin_sting", ", venom"),
        new Beast("Riptail", SEA, "riptail|riptail_b|riptail_rare|riptail_rare_b", "bite", "maelstrom", "_saw"),
        new Beast("Stormheron", SEA, "stormheron|b|rare|rare b", "call", "call_cage", " calling"),
        new Beast("Squid", SEA, "squid|squid_b|squid_rare|squid_rare_b", "lash", "crush", "_hood"),
        new Beast("Gravemare", SWAMP, "usual|b|rare|rare_b", "rear", "grave_fire", "_flare"),
        new Beast("Newt", SWAMP, "usual|b|rare|rare_b", "snap", "flail", "_mend"),
        new Beast("Rimehare", SNOW, "rimehare|b|rare|rare b", "kick", "thorns", ""),
        new Beast("IceBear", SNOW, "coat|b|rare|rare b", "paw", "slam", ""),
        new Beast("Penguin", SNOW, "penguin|b|rare|rare b", "jabs", "rift", ""),
        new Beast("Hushmoth", CAVE, "usual|b|rare|rare_b", "dust_kiss", "gale", "_flare"),
        new Beast("Quarrymole", CAVE, "usual|b|rare|rare_b", "rake", "rake", "_flare"),
        new Beast("Leadtoad", DEEP, "leadtoad|B|rare|rare, B", "heavy", "quake", ", hot"),
        new Beast("WebSpider", DEEP, "web_spider|B|rare|rare, B", "bite", "flurry", ", silk"),
        new Beast("RockBeetle", DEEP, "rock_beetle|B|rare|rare, B", "bite", "shatter", ", full"),
        new Beast("Bat", DEEP, "usual|b|rare|rare_b", "shriek", "echo", ""),
        new Beast("Emberwolf", NETHER, "packmate|packmate, second skin|rare|rare, second skin", "howl", "harry", ""),
        new Beast("LavaLizard", NETHER, "usual|usual, second skin|rare|rare, second skin", "furnace", "eruption", ""));

    private static final int WIDE = 520, HIGH = 440;

    public static void main(String[] args) throws Exception {
        List<String> only = new ArrayList<>(List.of(args));
        String out = only.stream().filter(a -> a.startsWith("out=")).findFirst().orElse("out=build/art/choose");
        only.remove(out);
        for (Beast b : BEASTS) {
            if (!only.isEmpty() && !only.contains(b.painter)) continue;
            Creature c = (Creature) Class.forName("beasts." + b.painter).getDeclaredConstructor().newInstance();
            Model m = Model.load(Path.of("art/models/" + c.id() + ".model"));
            Check.flicker(m, List.of()).forEach(s -> System.out.println("FLICKER " + s));
            String[] looks = b.looks.split("\\|");
            BufferedImage sheet = new BufferedImage(WIDE * 4, HIGH * 2, BufferedImage.TYPE_INT_RGB);
            StringBuilder said = new StringBuilder(String.format("%-12s", b.painter));
            for (int i = 0; i < 4; i++) {
                Creature.Look calm = look(c, looks[i], ""), lit = look(c, looks[i], b.lit);
                Anim idle = m.anims.values().stream().filter(a -> calm.name().equals(a.look)).findFirst().orElse(m.anims.get("idle")), strike = m.anims.get(i > 1 ? b.rare : b.strike);
                if (idle.marks.length > 0) idle = m.anims.get("idle");
                sheet.getGraphics().drawImage(picture(c, m, b.place, calm, idle.at(0), 40, i), WIDE * i, 0, null);
                sheet.getGraphics().drawImage(picture(c, m, b.place, lit, strike.at(Math.max(0, strike.marks[0] - 1)), 62, i), WIDE * i, HIGH, null);
                said.append(String.format("  %s", audit(m, c, calm)));
            }
            System.out.println(said);
            Main.save(sheet, Path.of(out.substring(4)).resolve(c.id() + ".png"));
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

    private static BufferedImage picture(Creature c, Model m, Render.Place place, Creature.Look look, Map<String, double[]> pose, double yaw, int i) {
        Render.place = place;
        double[] box = Main.bounds(m);
        double size = Math.max(box[1] * 1.2, Math.max(box[2] * 0.8, box[0] * 0.75)), focal = 900;
        Render v = new Render(WIDE, HIGH, 2, new Render.Camera(yaw, 12, focal * size / (HIGH * 0.72), focal, new double[] {0, box[1] * 0.55, 0}), false, box[0] * 0.6);
        v.model(paint(c, m, look), pose, c.hidden(look));
        return v.image(1);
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
