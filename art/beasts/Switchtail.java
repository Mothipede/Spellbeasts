package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * Ring-tailed lemur: skin A in violet, skin B in the greys and browns of a real one, with amber eyes. The light is the same on
 * both, because it is that of its rings on the ground. The rings of its tail light up one after the other with each snare.
 */
public final class Switchtail implements Creature {
    /** @param eye the glowing part of the eye and its darker rim */
    private record Skin(Ramp fur, Ramp pale, String eye, String rim) { }

    private static final Ramp LILAC = Ramp.blend(4, "#6E6186", "#8F80AB", "#BCAED2");
    private static final Ramp SHADE = Ramp.blend(4, "#2A2138", "#46385C", "#665484");
    private static final Skin A = new Skin(Ramp.blend(6, "#2C2142", "#54407A", "#8668B0"), LILAC, "#CB94F2", "#A65FD6");
    private static final Skin A_RARE = new Skin(Ramp.blend(6, "#08060C", "#15101F", "#2C2240"), SHADE, "#EBD2FF", "#CB94F2");
    private static final Skin B = new Skin(Ramp.blend(6, "#3C3648", "#6A6180", "#9D92B4"), LILAC, "#CB94F2", "#A65FD6");
    private static final Skin B_RARE = new Skin(Ramp.blend(6, "#14071C", "#2A0F3A", "#4C1F66"), SHADE, "#EBD2FF", "#CB94F2");
    private static final Ramp LIGHT = Ramp.of("#6A34A0", "#A65FD6", "#CB94F2", "#EBD2FF");
    private static final Ramp BONE = Ramp.of("#7C6F66", "#A89A88", "#D2C6B0", "#EFE6D2");
    private static final int DARK = Ramp.hex("#1D181F");
    /** The links of the tail in the order in which they light up. The tip always glows. */
    private static final List<String> LINKS = List.of("tail_b", "tail_c", "tail_d");

    @Override public String id() { return "switchtail"; }

    @Override public List<Look> looks() {
        List<Look> looks = new ArrayList<>();
        for (String skin : new String[] {"", "_rare", "_b", "_rare_b"}) {
            for (int lit = 0; lit <= LINKS.size(); lit++) {
                // Never "_rare_glow": the shared renderer would then always use that one.
                String glow = "switchtail" + skin.replace("_rare", "_wild") + (lit == 0 ? "" : "_lit" + lit) + "_glow";
                looks.add(new Look((skin.isEmpty() ? "usual" : skin.substring(1)) + (lit == 0 ? "" : " " + lit), "switchtail" + skin, glow, 1));
            }
        }
        return looks;
    }

    private static boolean isRare(Look look) { return look.name().startsWith("rare"); }

    @Override public List<String> hidden(Look look) { return isRare(look) ? List.of() : List.of("rare_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean isSecond = look.name().startsWith("b") || look.name().startsWith("rare_b");
        Skin skin = isRare(look) ? isSecond ? B_RARE : A_RARE : isSecond ? B : A;
        char last = look.name().charAt(look.name().length() - 1);
        coat(t, skin);
        face(t, skin);
        tail(t, skin, Character.isDigit(last) ? last - '0' : 0);
        if (isRare(look)) wild(t, skin);
    }

    /** Woolly back, pale front, and dark gloves and socks with claws. */
    private static void coat(Tex t, Skin skin) {
        t.fill("chest,waist,rump,neck,skull,brow_l,arm_l,shin_l,thigh_l,shank_l,hock_l", p ->
            skin.fur.at(p.tone() + 0.06 + 0.16 * Pattern.coat(p, 0.5, 6)));
        t.fill("bib", p -> skin.pale.at(p.tone() + 0.2 - 0.12 * (p.fy % 2)));
        t.fill("chest:left+right,waist:left+right,rump:left+right", p -> p.fy >= p.fh - 1 - p.fx % 2 ? skin.pale.at(0.3) : Tex.KEEP);
        t.fill("chest:bottom,waist:bottom", p -> skin.pale.at(0.3));
        t.fill("hand_l,foot_l", p -> p.face == Face.FRONT && p.fx % 2 == 1 ? DARK : skin.fur.at(p.tone() - 0.25));
        t.fill("claws_l", p -> p.fx % 2 == 0 ? BONE.at(p.fy == 0 ? 0.95 : 0.5) : 0);
    }

    /** A pale mask with black round the eyes that runs down to the mouth, and a dark pointed snout. */
    private static void face(Tex t, Skin skin) {
        t.pens("w", hex(skin.pale, 0.95), "l", hex(skin.pale, 0.7), "m", hex(skin.pale, 0.4), "k", "#1D181F", "f", hex(skin.fur, 0.3), "p", "#6E5560");
        t.stamp("skull", Face.FRONT, 0, 0, "ffffff", "kkffkk", "kkwwkk", "kkwwkk", "wkkkkw");
        t.flanks("skull", 0, 0, "f", "wf", "kwl", "kwl", "lwm");
        t.fill("brow_l", p -> skin.fur.at(p.tone() - 0.12));
        t.fill("snout", p -> p.face == Face.TOP ? skin.fur.at(0.35) : p.fy == p.fh - 1 ? DARK : skin.pale.at(p.tone() + 0.05));
        t.fill("jaw", p -> p.face == Face.TOP ? Ramp.hex("#5A2430") : skin.pale.at(p.tone() - 0.1));
        t.fill("nose", p -> DARK);
        t.fill("ear_l", p -> skin.fur.at(p.tone()));
        t.stamp("ear_l", Face.FRONT, 0, 0, "lll", "ppl", "ppl");
        t.fill("ear_tuft_l:front", p -> p.fy == 0 && p.fx != 1 ? 0 : skin.pale.at(0.85));
        t.fringe("ruff_l:left", skin.pale, true, 0.85);
        t.fill("eye_l", p -> DARK);
        t.pens("e", skin.eye + "/" + skin.eye, "v", skin.rim + "/" + skin.rim, "k", "#1D181F");
        t.stamp("eye_l", Face.FRONT, 0, 0, "kk", "ve");
    }

    private static String hex(Ramp ramp, double tone) {
        return String.format("#%06X", ramp.at(tone) & 0xFFFFFF);
    }

    /** Rings of two pixels, counted along the whole tail, and a tip that shines more towards the end. */
    private static void tail(Tex t, Skin skin, int lit) {
        t.fill("tail,tail_b,tail_c,tail_d", p -> along(p) / 2 % 2 == 0 ? skin.fur.at(p.tone() - 0.2) : skin.pale.at(p.tone() + 0.15));
        t.fill("tail_e", p -> LIGHT.at(p.face == Face.BACK ? 1 : 0.1 + 0.28 * p.back));
        t.light("tail_e", p -> LIGHT.at(p.face == Face.BACK ? 1 : 0.1 + 0.28 * p.back));
        for (int i = 0; i < lit; i++) {
            t.light(LINKS.get(i), p -> along(p) / 2 % 2 == 1 ? LIGHT.at(0.75) : 0);
        }
    }

    /** What only a rare one has, all of it for its attacks: a crest of stiff hair, barbs and a sting. */
    private static void wild(Tex t, Skin skin) {
        // The rings smoulder all the time, and so do its claws.
        for (String link : LINKS) {
            t.fill(link, p -> along(p) / 2 % 2 == 1 ? LIGHT.at(0.3) : Tex.KEEP);
            t.light(link, p -> along(p) / 2 % 2 == 1 && t.glow[p.v * t.w + p.u] >>> 24 == 0 ? LIGHT.at(0.3) : Tex.KEEP);
        }
        t.fill("claws_l", p -> p.fx % 2 == 0 ? LIGHT.at(0.8) : 0);
        t.light("claws_l", p -> p.fx % 2 == 0 ? LIGHT.at(0.6) : 0);
        t.fill("rare_sting_a", p -> BONE.at(p.tone() + 0.15));
        // Stiff locks, every third one to its full length.
        t.fill("rare_crest_*", p -> p.fy < new int[] {2, 0, 1}[p.back % 3] ? 0 : p.fy < 2 ? skin.pale.at(0.35) : skin.fur.at(1.1 - 0.2 * p.fy));
        // Each barb is a thorn that points to the tip of the tail.
        t.fill("rare_barb_*", p -> p.back >= p.fy && p.back <= p.fy + 1 ? BONE.at(0.9 - 0.25 * p.fy) : 0);
        t.fill("rare_sting_b", p -> LIGHT.at(1));
        t.light("rare_sting_b", p -> LIGHT.at(1));
    }

    private static int along(Tex.Px p) {
        return switch (p.face) { case FRONT -> 0; case BACK -> 3; default -> p.back; };
    }
}
