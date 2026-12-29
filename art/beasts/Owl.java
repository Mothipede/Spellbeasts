package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * An eagle owl in bark brown, with a face as pale as a skull and eyes that burn in it. The rare one is almost black, looks out
 * red, and wears what is left of a knight.
 */
public final class Owl implements Creature {
    private static final Ramp BARK = Ramp.of("#1C1410", "#2F2119", "#463224", "#5F4530", "#7A5B3E", "#987650");
    private static final Ramp ASH = Ramp.of("#4B4238", "#6E6253", "#948671", "#B7AA92", "#D3C9B4");
    private static final Ramp SOOT = Ramp.of("#0B0A0C", "#141216", "#1F1C22", "#2C2830", "#3B3640", "#4E4852");
    private static final Ramp DUST = Ramp.of("#2B2629", "#443C3F", "#625759", "#83767A", "#A5989A");
    private static final Ramp BONE = Ramp.of("#6A5E50", "#A1937D", "#CBBFA6", "#E6DDC8", "#F4EEDF");
    private static final Ramp HORN = Ramp.of("#0C0B0C", "#1D1B1D", "#37333A", "#5F5A62");
    private static final Ramp IRON = Ramp.of("#23262A", "#3A3F45", "#575E66", "#7B838B", "#A5ADB3");
    private static final Ramp RUST = Ramp.of("#3A1E14", "#5E3220", "#8A4B2A");
    private static final Ramp WOOD = Ramp.of("#3A2817", "#5E4326", "#836238");

    @Override public String id() { return "owl"; }

    @Override public List<Look> looks() {
        return List.of(new Look("owl", "owl", "owl_glow", 1), new Look("rare", "owl_rare", "owl_rare_glow", 1),
            new Look("stare", "owl_rare", "owl_stare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().equals("owl") ? List.of("plate", "pauldron_*", "spike_l", "spear", "arrow_*", "fletch_*", "helm", "nasal", "cheek") : List.of();
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = !look.name().equals("owl");
        Ramp dark = rare ? SOOT : BARK, pale = rare ? DUST : ASH;
        // Feathers in rows on the back; pale below, with the dark drops that every eagle owl has.
        t.fill("*", p -> p.box.plane() ? 0 : dark.at(p.tone() + 0.02 + 0.16 * Pattern.scales(p.u, p.v, 4, 3)));
        t.fill("mantle:top,torso:top,rump:top", p -> Pattern.scales(p.fx, p.back, 4, 3) > 0.8 && Pattern.hash(p.fx / 4, p.back / 3, 5) > 0.4 ? pale.at(0.35) : Tex.KEEP);
        t.fill("breast,torso:bottom,torso:front", p -> drops(p, dark, pale));
        t.fill("torso:left+right", p -> p.down > 4 ? drops(p, dark, pale) : Tex.KEEP);
        t.fill("thigh_l", p -> pale.at(p.tone() + 0.05 + 0.3 * Pattern.bristle(p.fx, p.fy, 3) * 0.5));
        t.fringe("skirt:left", pale, true, 0.75);
        wings(t, dark, pale);
        face(t, rare, look.name().equals("stare"), dark, pale);
        t.fill("shin_l,sole_l,toe_*", p -> pale.at(p.tone() - 0.18 + (p.fy % 2 == 0 ? 0.12 : 0)));
        t.fill("claw_*", p -> HORN.at(p.up > 0.5 ? 0.8 : 0.2));
        knight(t);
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
    private static void face(Tex t, boolean rare, boolean stare, Ramp dark, Ramp pale) {
        t.fill("disc_l", p -> {
            if (p.face != Face.FRONT) return dark.at(0.1);
            boolean rim = p.fx == p.fw - 1 || p.fy == p.fh - 1 && p.fx > 1 || p.fy == 0;
            return rim ? dark.at(0.05) : BONE.at((rare ? 0.55 : 0.72) - 0.04 * p.fy + (p.fx + p.fy) % 3 * -0.07);
        });
        String eye = rare ? "#FF3B22" : "#FF9A1F", heart = rare ? "#FFB08A" : "#FFE07A", o = "#0A0808";
        String e = eye + "/" + eye, h = heart + "/" + heart;
        t.pens("k", o, "e", e, "h", h, "s", "#7A6B58");
        t.stamp("disc_l", Face.FRONT, 0, 1, ".kkkk.", "kehhek", "kekkek", ".keek.", "..ss..");
        // Wide open for the stare: the light drowns the pupil.
        if (stare) t.light("disc_l:front", p -> {
            boolean corner = (p.fx == 0 || p.fx == 5) && (p.fy == 1 || p.fy == 5);
            return p.fy < 1 || p.fy > 5 || corner ? 0 : Ramp.hex(p.fx > 0 && p.fx < 5 && p.fy > 1 && p.fy < 5 ? heart : eye);
        });
        t.fill("brow_l", p -> dark.at(p.up > 0.5 ? 0.75 : p.face == Face.FRONT ? 0.35 - 0.1 * p.fy : 0.2));
        t.fill("horn_l,horn_tip_l", p -> dark.at(0.15 + 0.3 * Pattern.bristle(p.fx, p.fy, 9) + (p.fx == 0 ? 0.2 : 0)));
        t.fill("chin", p -> pale.at(p.tone() + 0.25));
        t.fill("beak,beak_tip,jaw", p -> HORN.at(p.tone() + 0.05));
    }

    /** Dented iron with rust in the corners, a spear without its end, and arrows. */
    private static void knight(Tex t) {
        t.fill("plate,pauldron_*,helm,nasal,cheek,spike_l", p -> {
            boolean edge = p.fx == 0 || p.fy == 0 || p.fx == p.fw - 1 || p.fy == p.fh - 1;
            if (Pattern.field(p.x / 3, p.y / 3, p.z / 3, 4) > 0.62) return RUST.at(p.tone() + 0.1);
            // Three claw marks across the breast.
            if (p.box.name.equals("plate") && p.face == Face.BOTTOM && p.fy > 0 && p.fy < 7 && Math.floorMod(p.fx + p.fy / 2, 3) == 0 && p.fx > 3) return IRON.step(0);
            return IRON.at(p.tone() + (edge ? 0.2 : 0) + 0.04);
        });
        t.fill("spear,arrow_*", p -> WOOD.at(p.tone() + 0.2 * (p.back % 3 == 0 ? -1 : 0) + 0.1));
        t.fill("fletch_*:top", p -> p.fx == 1 ? WOOD.at(0.5) : (p.fy + p.fx) % 3 == 0 ? 0 : Ramp.hex("#9C2F27"));
    }
}
