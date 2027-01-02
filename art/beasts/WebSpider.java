package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * A hard shell, banded legs and a mark on the back that warns, as such spiders really have. Eyes and fangs shine with its venom.
 * The mark is dull until there is silk behind it.
 */
public final class WebSpider implements Creature {
    private static final Ramp SILK = Ramp.of("#8E9A94", "#B4BFB6", "#D3DBD0", "#EDF2E6");

    /**
     * The colours of a skin: its shell, the bands on its legs, and its venom from dark to bright, which is also the colour of the
     * mark.
     */
    private record Colours(Ramp shell, Ramp band, Ramp venom) { }

    /** Black as wet slate, bone and green. */
    private static final Colours SLATE = new Colours(Ramp.blend(6, "#121318", "#2B2D35", "#565A66"), Ramp.blend(5, "#2E3038", "#555964", "#7C818E"), Ramp.of("#2E5A18", "#4E9A26", "#9BEF4A", "#E9FFC2"));
    /** Brown like a tarantula, rust and amber. */
    private static final Colours EARTH = new Colours(Ramp.blend(6, "#1B120D", "#40302A", "#745C4C"), Ramp.blend(5, "#3E2D24", "#6C5342", "#94765E"), Ramp.of("#2E5A18", "#4E9A26", "#9BEF4A", "#E9FFC2"));
    /** Old and chalky, with dark joints. */
    private static final Colours CHALK = new Colours(Ramp.blend(6, "#050507", "#0F1014", "#25272F"), Ramp.blend(5, "#0C0D10", "#1A1C22", "#30333C"), Ramp.of("#2E5A18", "#4E9A26", "#9BEF4A", "#E9FFC2"));
    /** Nearly black, with pale scars, bands of old ivory and a cold blue. */
    private static final Colours PITCH = new Colours(Ramp.blend(6, "#060D08", "#13241A", "#2C4A36"), Ramp.blend(5, "#0C1810", "#1C3224", "#345440"), Ramp.of("#2E5A18", "#4E9A26", "#9BEF4A", "#E9FFC2"));

    @Override public String id() { return "web_spider"; }

    @Override public List<Look> looks() {
        return List.of(new Look("web_spider", "web_spider", "web_spider_glow", 1), new Look("rare", "web_spider_rare", "web_spider_rare_glow", 1),
            new Look("B", "web_spider_b", "web_spider_b_glow", 1), new Look("rare, B", "web_spider_rare_b", "web_spider_rare_b_glow", 1),
            new Look("silk", "web_spider", "web_spider_glow_silk", 1), new Look("rare, silk", "web_spider_rare", "web_spider_rare_glow_silk", 1),
            new Look("B, silk", "web_spider_b", "web_spider_b_glow_silk", 1), new Look("rare, B, silk", "web_spider_rare_b", "web_spider_rare_b_glow_silk", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().startsWith("rare") ? List.of() : List.of("finger_*", "egg_*", "hook_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare"), second = look.name().contains("B"), silk = look.name().endsWith("silk");
        Colours c = rare ? second ? PITCH : CHALK : second ? EARTH : SLATE;
        // The old one is scarred: scratches across the shell.
        double scar = 0.25;
        t.fill("*", p -> c.shell.at(p.tone() - 0.02 + 0.07 * Pattern.coat(p, 0.6, 7) + (rare && isScar(p) ? scar : 0)));
        t.fill("carapace,crest,thorax:sides", p -> c.shell.at(p.tone() + (p.side() && p.fy == 0 ? 0.24 : 0.04) + 0.1 * Pattern.patches(p.x, p.y, p.z, 2.5, 3)));
        legs(t, c);
        t.fringe("bristle_*", c.shell, false, 0.8);
        t.fill("bristle_*", p -> p.fy < (p.fx % 3 == 1 ? 0 : p.fx % 3 == 2 ? 1 : 2) ? 0 : c.shell.at(0.85 - 0.2 * p.fy));
        t.fill("spinner,spigot_l,finger_*", p -> c.band.at(p.tone() + (p.back % 2 == 0 ? 0.05 : -0.15)));
        mark(t, c, silk || rare);
        face(t, c);
        if (rare) {
            // Venom in every joint, so full of it is she.
            t.light("thigh_*,shin_*", p -> p.back < 1 ? c.venom.at(silk ? 0.7 : 0.45) : 0);
            t.fill("thigh_*,shin_*", p -> p.back < 1 ? c.venom.at(0.45) : Tex.KEEP);
            Rare.tips(t, "bristle_*", 1, c.venom.step(2));
        }
        // Her eggs: something moves in them.
        t.fill("egg_*", p -> isYolk(p) ? c.venom.at(0.35) : SILK.at(p.tone() - 0.25 + ((p.fx + p.fy) % 3 == 0 ? -0.2 : 0)));
        t.light("egg_*", p -> isYolk(p) ? c.venom.at(silk ? 0.6 : 0.3) : 0);
    }

    private static boolean isYolk(Tex.Px p) { return p.side() && p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 && p.fy < p.fh - 1; }

    private static boolean isScar(Tex.Px p) {
        return Math.floorMod(p.fx + 2 * p.fy, 17) == 0 && Pattern.hash(p.fx / 5, p.fy / 4, 12) > 0.6;
    }

    /** Pale rings at the joints, toes like needles, and hooks that are worn sharp along the lower edge. */
    private static void legs(Tex t, Colours c) {
        t.fill("thigh_*,shin_*", p -> p.back < 2 || p.back % 6 == 5 ? c.band.at(p.tone() - 0.12) : c.shell.at(p.tone() + 0.05 + 0.15 * Pattern.bristle(p.back, p.fy, 5)));
        t.fill("knee_a_l", p -> c.shell.at(p.tone() + 0.22));
        t.fill("toe_a_l", p -> p.back < 2 ? c.band.at(0.95) : c.shell.at(p.tone() + 0.1));
        // Scythes: black at the back, ground white along the edge.
        t.fill("hook_*", p -> p.side() && p.face != Face.FRONT && p.face != Face.BACK
            ? p.fy == 0 ? Ramp.hex("#F2EEDF") : p.fy == 1 ? Ramp.hex("#B9B3A2") : p.fy == 2 ? Ramp.hex("#5C584F") : Ramp.hex("#24231F") : Ramp.hex(p.up < -0.5 ? "#24231F" : "#CFC9B8"));
    }

    /** Three arrows and an hourglass down its back, pointing at the spinnerets. Full of silk, all of it is lit. */
    private static void mark(Tex t, Colours c, boolean silk) {
        String[] rows = {
            "....mm....",
            "...mmmm...",
            "..mm..mm..",
            "....mm....",
            "..mmmmmm..",
            ".mm.mm.mm.",
            "...mmmm...",
            "..mmmmmm..",
            ".mm....mm."};
        t.fill("hump:top", p -> p.fy < rows.length && rows[p.fy].charAt(p.fx) == 'm' ? c.venom.at(p.fx == 4 || p.fx == 5 ? 0.45 : 0.3) : Tex.KEEP);
        String[] end = {"...mmm...", "..mmmmm..", ".mm...mm.", "........."};
        t.fill("tail:back", p -> p.fy < end.length && end[p.fy].charAt(p.fx) == 'm' ? c.venom.at(0.3) : Tex.KEEP);
        // Slanting stripes on its flanks, where the glands are.
        t.fill("abdomen:left+right", p -> isStripe(p) ? c.venom.at(0.1) : Tex.KEEP);
        if (silk) {
            t.light("hump:top", p -> p.fy < rows.length && rows[p.fy].charAt(p.fx) == 'm' ? c.venom.at(p.fx == 4 || p.fx == 5 ? 0.9 : 0.6) : 0);
            t.light("tail:back", p -> p.fy < end.length && end[p.fy].charAt(p.fx) == 'm' ? c.venom.at(0.6) : 0);
            t.light("abdomen:left+right", p -> isStripe(p) ? c.venom.at(0.4) : 0);
        }
    }

    private static boolean isStripe(Tex.Px p) { return p.fy < 8 - Math.abs(p.back - 6) / 2 && (p.back + p.fy / 2) % 4 == 1; }

    /** Two big eyes that slant down towards the middle and six small ones, and fangs that drip. */
    private static void face(Tex t, Colours c) {
        String bright = hex(c.venom.at(0.9)), mid = hex(c.venom.at(0.6)), deep = hex(c.venom.at(0.3));
        t.pens("w", bright + "/" + bright, "m", mid + "/" + mid, "d", deep + "/" + deep, "k", "#0E0F13");
        t.stamp("eye_l", Face.FRONT, 0, 0, "kkm", "mwm", "dmd");
        t.fill("eye_l:left+right+top+bottom", p -> c.shell.at(0.2));
        t.stamp("brow", Face.FRONT, 0, 0, "m.......m", ".w.m.m.w.");
        t.flanks("brow", 1, 0, "m..", "..d");
        t.fill("jaw_l", p -> c.shell.at(p.tone() + 0.18 + 0.15 * Pattern.bristle(p.fx, p.fy, 9)));
        t.fill("fang_l", p -> drips(p) ? c.venom.at(0.6) : Ramp.hex(p.fy < 2 ? "#D8D0BE" : "#A89F8C"));
        t.light("fang_l", p -> drips(p) ? c.venom.at(0.4) : 0);
    }

    private static boolean drips(Tex.Px p) { return p.side() && p.fy >= 3 || p.face == Face.BOTTOM; }

    private static String hex(int colour) { return String.format("#%06X", colour & 0xFFFFFF); }
}
