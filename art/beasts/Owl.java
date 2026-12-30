package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * An eagle owl in bark brown, with a pale face and eyes like lamps. A rare one is a very old bird with a large eye painted on each wing,
 * as some moths and pygmy owls have them on their backs: it shows them when it spreads its wings, and they light up before it blinds you.
 */
public final class Owl implements Creature {
    /** The colours of one skin. */
    private record Skin(Ramp dark, Ramp pale, Ramp face, String eye, String heart) { }

    private static final Ramp HORN = Ramp.of("#0C0B0C", "#1D1B1D", "#37333A", "#5F5A62", "#8D8791");

    private static final Skin BARK = new Skin(Ramp.blend(6, "#24180F", "#4E3826", "#7C5E40"), Ramp.blend(5, "#4A3827", "#6E563E", "#957A5A"), Ramp.blend(5, "#6A543C", "#A38764", "#CDB48E"), "#FF9A1F", "#FFE07A");
    /** B: the grey of birch and lichen, with yellow eyes. */
    private static final Skin BIRCH = new Skin(Ramp.blend(6, "#211D19", "#453E36", "#71675A"), Ramp.blend(5, "#403930", "#655B4E", "#8D8170"), Ramp.blend(5, "#5E5548", "#968A78", "#C3B8A3"), "#FF9A1F", "#FFE07A");
    /** The rare one: as dark as the inside of a hollow tree, with gold in it. */
    private static final Skin SOOT = new Skin(Ramp.blend(6, "#080707", "#141112", "#2A2424"), Ramp.blend(5, "#120F0F", "#201B1B", "#352D2C"), Ramp.blend(5, "#0E0B0B", "#1C1615", "#2C2220"), "#FF9A1F", "#FFF0A8");
    /** Its B: as white as a pale oak, with orange eyes like resin. */
    private static final Skin PALE = new Skin(Ramp.blend(6, "#120B08", "#24170F", "#42301F"), Ramp.blend(5, "#1C120C", "#33231A", "#4E3928"), Ramp.blend(5, "#8A8070", "#C9BFAB", "#F4EEDF"), "#FF8A14", "#FFE9A0");

    @Override public String id() { return "owl"; }

    /** "spots" is for the wings alone, while the stare is coming; "flare" is for the eyes, wide open. The game lays both over the usual glow. */
    @Override public List<Look> looks() {
        return List.of(new Look("owl", "owl", "owl_glow", 1), new Look("flare", "owl", "owl_flare_glow", 1),
            new Look("b", "owl_b", "owl_b_glow", 1), new Look("b flare", "owl_b", "owl_b_flare_glow", 1),
            new Look("rare", "owl_rare", "owl_rare_glow", 1), new Look("rare spots", "owl_rare", "owl_rare_spots_glow", 1),
            new Look("rare_flare", "owl_rare", "owl_rare_flare_glow", 1), new Look("rare b", "owl_rare_b", "owl_rare_b_glow", 1),
            new Look("rare b spots", "owl_rare_b", "owl_rare_b_spots_glow", 1), new Look("rare b flare", "owl_rare_b", "owl_rare_b_flare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of() : List.of("ruff_*", "horn_long_*", "horn_end_*", "hook_*", "wing_eye_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare");
        List<String> words = List.of(look.name().split("[ _]"));
        Skin skin = words.contains("b") ? rare ? PALE : BIRCH : rare ? SOOT : BARK;
        Ramp dark = skin.dark, pale = skin.pale;
        // Feathers in rows on the back; pale below, with the dark drops that every eagle owl has.
        t.fill("*", p -> p.box.plane() ? 0 : dark.at(p.tone() + 0.02 + 0.16 * Pattern.scales(p.u, p.v, 4, 3)));
        t.fill("mantle:top,torso:top,rump:top", p -> Pattern.scales(p.fx, p.back, 4, 3) > 0.8 && Pattern.hash(p.fx / 4, p.back / 3, 5) > 0.4 ? pale.at(0.35) : Tex.KEEP);
        t.fill("breast,torso:bottom,torso:front", p -> drops(p, dark, pale));
        t.fill("torso:left+right", p -> p.down > 4 ? drops(p, dark, pale) : Tex.KEEP);
        t.fill("thigh_l", p -> pale.at(p.tone() + 0.05 + 0.3 * Pattern.bristle(p.fx, p.fy, 3) * 0.5));
        t.fringe("skirt:left", pale, true, 0.75);
        wings(t, dark, pale);
        if (rare) {
            ruff(t, skin);
            wingEyes(t, skin, words.contains("spots") || words.contains("flare"));
        }
        face(t, skin, words.contains("flare"));
        if (rare) {
            int light = Ramp.hex(skin.eye);
            Rare.tips(t, "horn_end_*,horn_long_l", 3, light);
            // The rim of its eyes burns, and what it kills with is lit from below.
            t.light("disc_l:front", p -> (p.fx == p.fw - 1 || p.fy == 0) ? Rare.dim(light, 0.55) : Tex.KEEP);
            t.light("hook_*", p -> p.side() && p.down == p.fh - 1 || p.up < -0.5 ? Rare.dim(light, 0.8) : 0);
        }
        // The wings have a light of their own, drawn over the one of the eyes.
        if (words.contains("spots")) t.light("disc_l", p -> 0);
        t.fill("shin_l,sole_l,toe_*", p -> pale.at(p.tone() - 0.18 + (p.fy % 2 == 0 ? 0.12 : 0)));
        t.fill("claw_*", p -> HORN.at(p.up > 0.5 ? 0.7 : 0.2));
        // Longer than a knife, and worn bright along the edge.
        t.fill("hook_*", p -> HORN.at(p.up > 0.5 ? 0.5 : p.side() && p.down == p.fh - 1 ? 0.95 : 0.3));
    }

    /** Pointed feathers, dark with a pale edge. */
    private static void ruff(Tex t, Skin skin) {
        t.fill("ruff_l:front", p -> {
            int length = p.fw - (p.fy % 3 == 1 ? 0 : p.fy % 3 == 0 ? 2 : 1) - Math.max(0, p.fy - 7);
            return p.fx >= length ? 0 : p.fx == length - 1 ? skin.pale.at(0.7) : skin.dark.at(p.fy % 3 == 1 ? 0.6 : 0.3);
        });
    }

    /** A big eye on the outer half of each wing, clear of the head: a dark ring, the colour of its own eyes, and a black pupil with a light in it. */
    private static void wingEyes(Tex t, Skin skin, boolean lit) {
        int black = skin.dark.step(0) , eye = Ramp.hex(skin.eye), heart = Ramp.hex(skin.heart);
        String[] rows = {"..kkkkk..", ".kpppppk.", "kpeeeeepk", "kpekkhepk", "kpekkkepk", "kpeeeeepk", ".kpppppk.", "..kkkkk.."};
        // When it is not lit it is only a pattern in the feathers.
        t.fill("wing_eye_l", p -> {
            char c = p.side() ? '.' : at(rows, p.fx, p.fy);
            return switch (c) {
                case 'k' -> black;
                case 'p' -> skin.pale.at(0.75);
                case 'e' -> Ramp.hex(dim(skin.eye));
                case 'h' -> skin.pale.at(0.95);
                default -> 0;
            };
        });
        if (lit) t.light("wing_eye_l:top+bottom", p -> switch (at(rows, p.fx, p.fy)) {
            case 'e' -> eye;
            case 'h' -> heart;
            default -> 0;
        });
    }

    private static char at(String[] rows, int x, int y) {
        return y < 0 || y >= rows.length || x < 0 || x >= rows[y].length() ? '.' : rows[y].charAt(x);
    }

    /** Two thirds as bright. */
    private static String dim(String colour) {
        int c = Ramp.hex(colour);
        return String.format("#%02X%02X%02X", (c >> 16 & 255) * 2 / 3, (c >> 8 & 255) * 2 / 3, (c & 255) * 2 / 3);
    }

    /** Long dark drops on a pale ground, denser towards the throat. */
    private static int drops(Tex.Px p, Ramp dark, Ramp pale) {
        int across = p.side() && p.face != Face.FRONT ? p.down : p.fx, along = p.side() && p.face != Face.FRONT ? p.back : p.fy;
        boolean drop = Math.floorMod(across, 3) == 1 && Math.floorMod(along + across / 3 * 2, 5) < 3;
        return drop ? dark.at(0.3) : pale.at(0.52 + 0.4 * (p.tone() - 0.4) + 0.12 * Pattern.scales(across, along, 3, 5));
    }

    /** Broad flight feathers with bars across, ragged at the ends. */
    private static void wings(Tex t, Ramp dark, Ramp pale) {
        t.fill("wing_cover_l", p -> pale.at(p.tone() - 0.02 + 0.2 * Pattern.scales(p.fx, p.fy, 4, 2)));
        t.fill("wing_feathers_l:top", p -> feather(p.fx, p.back, 9.5 - (p.fx % 3 == 0 ? 1.5 : 0), dark, pale));
        t.fill("primaries_l:top", p -> {
            // Like the fingers of a hand: the outer ones stand apart.
            double length = p.fx < 9 ? 10 : 10.5 - 0.55 * (p.fx - 9);
            if (p.fx > 5 && p.fx % 4 == 3 && p.back > 9 - p.fx * 0.45) return 0;
            return feather(p.fx, p.back, length - (p.fx % 4 == 0 ? 1.5 : 0), dark, pale);
        });
        t.fill("tail_mid,tail_l", p -> p.face == Face.TOP || p.face == Face.BOTTOM ? bar(p.fx, p.back, dark, pale) : dark.at(0.2));
    }

    private static int feather(int across, int along, double length, Ramp dark, Ramp pale) {
        return along > length ? 0 : bar(across, along, dark, pale);
    }

    private static int bar(int across, int along, Ramp dark, Ramp pale) {
        boolean light = Math.floorMod(along + (across % 4 == 0 ? 1 : 0), 4) == 2;
        boolean shaft = Math.floorMod(across, 4) == 1;
        return light ? pale.at(shaft ? 0.55 : 0.32) : dark.at(shaft ? 0.75 : Math.floorMod(across, 4) == 3 ? 0.2 : 0.45);
    }

    /** Two pale hollows with a black rim, eyes deep in them, and a brow that makes it look down on you. */
    private static void face(Tex t, Skin skin, boolean flare) {
        Ramp dark = skin.dark, pale = skin.pale;
        t.fill("disc_l", p -> {
            if (p.face != Face.FRONT) return dark.at(0.1);
            boolean rim = p.fx == p.fw - 1 || p.fy == p.fh - 1 && p.fx > 1 || p.fy == 0;
            return rim ? dark.at(0.05) : skin.face.at(0.72 - 0.04 * p.fy + (p.fx + p.fy) % 3 * -0.07);
        });
        t.pens("k", "#0A0808", "e", skin.eye + "/" + skin.eye, "h", skin.heart + "/" + skin.heart, "s", "#7A6B58");
        t.stamp("disc_l", Face.FRONT, 0, 1, ".kkkk.", "kehhek", "kekkek", ".keek.", "..ss..");
        // Wide open: the light drowns the pupil.
        if (flare) t.light("disc_l:front", p -> {
            boolean corner = (p.fx == 0 || p.fx == 5) && (p.fy == 1 || p.fy == 5);
            return p.fy < 1 || p.fy > 5 || corner ? 0 : Ramp.hex(p.fx > 0 && p.fx < 5 && p.fy > 1 && p.fy < 5 ? skin.heart : skin.eye);
        });
        t.fill("brow_l", p -> dark.at(p.up > 0.5 ? 0.75 : p.face == Face.FRONT ? 0.35 - 0.1 * p.fy : 0.2));
        t.fill("horn_*", p -> dark.at(0.15 + 0.3 * Pattern.bristle(p.fx, p.fy, 9) + (p.fx == 0 ? 0.2 : 0)));
        t.fill("chin", p -> pale.at(p.tone() + 0.25));
        t.fill("beak,beak_tip,jaw", p -> HORN.at(p.tone() + 0.05));
    }
}
