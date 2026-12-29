package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Black as wet slate, with banded legs and a skull of bone-coloured hair on its back. Eyes, fangs and the eyes of the skull are green as venom; those of a rare one are red. */
public final class WebSpider implements Creature {
    private static final Ramp SHELL = Ramp.of("#131419", "#1D1F27", "#2A2D38", "#3A3E4B", "#4F5463", "#6B7080");
    private static final Ramp BONE = Ramp.of("#6A6156", "#8F8474", "#B5A994", "#D3C9B2", "#EAE3D0");
    private static final Ramp SILK = Ramp.of("#8E9A94", "#B4BFB6", "#D3DBD0", "#EDF2E6");
    private static final Ramp IRON = Ramp.of("#3B2A22", "#5C4033", "#7C6455", "#8E8A86", "#B4B6B8");
    private static final Ramp LEATHER = Ramp.of("#2A1B12", "#3F2A1C", "#5A3D28");

    @Override public String id() { return "web_spider"; }

    @Override public List<Look> looks() {
        return List.of(new Look("web_spider", "web_spider", "web_spider_glow", 1), new Look("rare", "web_spider_rare", "web_spider_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().equals("rare") ? List.of()
            : List.of("skull_*", "silk_*", "blade", "guard", "grip", "pommel", "bundle*", "arm", "hand", "thorn_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().equals("rare");
        // The old one is scarred: pale scratches across the shell.
        t.fill("*", p -> SHELL.at(p.tone() - 0.02 + 0.13 * Pattern.coat(p, 0.6, 7) + (rare && scar(p) ? 0.55 : 0)));
        t.fill("carapace,crest,thorax:sides", p -> SHELL.at(p.tone() + (p.side() && p.fy == 0 ? 0.24 : 0.04) + 0.1 * Pattern.patches(p.x, p.y, p.z, 2.5, 3)));
        legs(t);
        t.fringe("bristle_*", SHELL, false, 0.8);
        t.fill("bristle_*", p -> p.fy < (p.fx % 3 == 1 ? 0 : p.fx % 3 == 2 ? 1 : 2) ? 0 : SHELL.at(0.85 - 0.2 * p.fy));
        t.fill("spinner,spigot_l", p -> BONE.at(p.tone() - 0.1));
        skullMark(t, rare);
        face(t, rare);
        trophies(t);
    }

    private static boolean scar(Tex.Px p) {
        return Math.floorMod(p.fx + 2 * p.fy, 17) == 0 && Pattern.hash(p.fx / 5, p.fy / 4, 12) > 0.6;
    }

    /** Pale rings at the joints, and toes like needles. */
    private static void legs(Tex t) {
        t.fill("thigh_*,shin_*", p -> p.back < 2 || p.back % 6 == 5 ? BONE.at(p.tone() - 0.12) : SHELL.at(p.tone() + 0.05 + 0.15 * Pattern.bristle(p.back, p.fy, 5)));
        t.fill("knee_a_l", p -> SHELL.at(p.tone() + 0.22));
        t.fill("toe_a_l", p -> p.back < 2 ? BONE.at(0.95) : SHELL.at(p.tone() + 0.1));
    }

    /** The skull on its back looks at whoever is behind or above it: brow at the front, teeth at the end. */
    private static void skullMark(Tex t, boolean rare) {
        String glow = rare ? "#FF4A2E/#E83A20" : "#9BEF4A/#7FD63A";
        t.pens("b", "#D3C9B2", "l", "#EAE3D0", "d", "#8F8474", "k", "#0E0F13", "g", glow);
        t.stamp("hump", Face.TOP, 0, 0,
            ".bllllllb.",
            "bllllllllb",
            "blkkllkklb",
            "blkgllgklb",
            "blkkllkklb",
            "dbllkkllbd",
            ".dblkklbd.",
            "..bkbbkb..",
            "..dkddkd..");
        t.stamp("tail", Face.BACK, 0, 1, "..b.bb.b.", "..d.dd.d.", "...d..d..");
        // Ribs down its flanks.
        t.fill("abdomen:left+right", p -> p.fy < 8 - Math.abs(p.back - 6) / 2 && (p.back + p.fy / 3) % 4 == 1 ? BONE.at(p.tone() - 0.08) : Tex.KEEP);
    }

    /** Two big eyes that slant down towards the middle and six small ones, and fangs that drip. */
    private static void face(Tex t, boolean rare) {
        String bright = rare ? "#FFD2A0/#FFD2A0" : "#E9FFC2/#E9FFC2", mid = rare ? "#FF4A2E/#FF4A2E" : "#9BEF4A/#9BEF4A", deep = rare ? "#A81E12/#A81E12" : "#4E9A26/#4E9A26";
        t.pens("w", bright, "m", mid, "d", deep, "k", "#0E0F13");
        t.stamp("eye_l", Face.FRONT, 0, 0, "kkm", "mwm", "dmd");
        t.fill("eye_l:left+right+top+bottom", p -> SHELL.at(0.2));
        t.stamp("brow", Face.FRONT, 0, 0, "m.......m", ".w.m.m.w.");
        t.flanks("brow", 1, 0, "m..", "..d");
        t.fill("jaw_l", p -> SHELL.at(p.tone() + 0.18 + 0.15 * Pattern.bristle(p.fx, p.fy, 9)));
        t.fill("fang_l", p -> p.side() && p.fy >= 3 || p.face == Face.BOTTOM ? Ramp.hex(rare ? "#FF4A2E" : "#9BEF4A") : BONE.at(0.9 - 0.2 * p.fy));
        t.light("fang_l", p -> p.side() && p.fy >= 3 || p.face == Face.BOTTOM ? Ramp.hex(rare ? "#C93420" : "#6FBF33") : 0);
    }

    private static void trophies(Tex t) {
        t.fill("skull_1", p -> BONE.at(p.tone() + 0.12 + 0.1 * Pattern.patches(p.x, p.y, p.z, 2, 21)));
        t.pens("k", "#17130F", "d", "#8F8474");
        t.stamp("skull_1", Face.FRONT, 0, 0, "......", ".kk.kk", ".kk.kk", "...k..", "dkdkdk");
        t.fill("silk_1,bundle,bundle_end", p -> SILK.at(p.tone() - 0.05 + ((p.fx + 2 * p.fy) % 5 == 0 ? -0.35 : (p.fx + 2 * p.fy) % 5 == 1 ? 0.18 : 0)));
        t.fill("arm,hand", p -> BONE.at(p.tone() + 0.1));
        t.fill("blade", p -> IRON.at(0.75 + 0.35 * Pattern.patches(p.fx, p.fy, 0, 2, 30) - (p.fy > 5 ? 0.3 : 0)));
        t.fill("guard,pommel", p -> IRON.at(p.tone()));
        t.fill("grip", p -> LEATHER.at(p.fy % 2 == 0 ? 0.8 : 0.3));
        t.fill("thorn_*", p -> p.side() ? BONE.at(0.95 - 0.16 * p.fy) : BONE.at(0.9));
    }
}
