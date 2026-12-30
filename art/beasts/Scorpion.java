package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Scorpion that shines as real ones do under the moon: in the eyes, the seams and the venom. The first skin is burnt umber with ochre
 * legs and shines blue-green, the second straw yellow with a black end to its tail, like the deadliest of the desert, and shines amber.
 * The glow file is what always shines, the file ending in {@code _venom} what fills its tail and leaves it with a stab.
 */
public final class Scorpion implements Creature {
    /**
     * What tells the skins apart.
     *
     * @param shell the back, the tail and the fingers
     * @param end   the last two joints of the tail
     * @param limb  legs and pincers
     * @param seam  the light of the seams: weak, so that at night they draw its outline and by day hardly show
     */
    private record Skin(Ramp shell, Ramp end, Ramp limb, Ramp venom, String eye, String dimEye, int seam) { }

    private static final Ramp UMBER = Ramp.of("#1B1210", "#2B1C17", "#3E2920", "#56392A", "#744E36", "#966A47", "#B98C61");
    private static final Ramp BLACK = Ramp.of("#0B0A0E", "#14131A", "#1F1D27", "#2D2A36", "#413D4B", "#605A69", "#8D8690");
    private static final Ramp TEAL = Ramp.of("#0F4A43", "#1A7365", "#2BA58C", "#4FD9B4", "#A6F7DC");
    private static final Ramp AMBER = Ramp.of("#5A3208", "#8F560C", "#CC8416", "#F2B436", "#FFE79A");

    private static final Skin USUAL = new Skin(UMBER, UMBER,
        Ramp.of("#4A2C16", "#6E431E", "#955F29", "#BA8138", "#D9A652", "#EFCB80"), TEAL, "#7BF0CF", "#2FA88D", Ramp.hex("#0F4A40"));
    /** The rare one is old: black, with the pale wear of a hundred moults on its edges. */
    private static final Skin RARE = new Skin(BLACK, BLACK,
        Ramp.of("#1E1518", "#33211F", "#4D2F28", "#6B4234", "#8C5B45", "#B08565"), TEAL, "#7BF0CF", "#2FA88D", Ramp.hex("#1F8A74"));
    private static final Skin USUAL_B = new Skin(Ramp.of("#4A3A1E", "#6B552B", "#8D723B", "#AE9150", "#CBB06C", "#E2CB8E", "#F3E4B4"),
        Ramp.of("#15110E", "#231C16", "#342A20", "#4A3C2C", "#64523C", "#806B50", "#A08A6A"),
        Ramp.of("#6E5A32", "#8F7743", "#B09558", "#CDB374", "#E4CF97", "#F5E8BE"), AMBER, "#FFD873", "#C08A24", Ramp.hex("#5A3A0C"));
    /** The rare one with the red of the badlands. */
    private static final Skin RARE_B = new Skin(Ramp.of("#1E0B08", "#36130D", "#521D13", "#722B1B", "#944027", "#B65E3A", "#D98B5C"),
        Ramp.of("#0D0A0A", "#171212", "#241B1A", "#362826", "#4C3936", "#6A524D", "#93766E"),
        Ramp.of("#14100F", "#241B19", "#382A26", "#503C36", "#6E554C", "#94776A"), AMBER, "#FFD873", "#C08A24", Ramp.hex("#A8650F"));

    private static final Ramp TIPS = Ramp.of("#120C0C", "#1F1515", "#33211E", "#4E332B", "#6E4C3E");
    private static final Ramp IRON = Ramp.of("#3B3432", "#5A5350", "#7C7672", "#A19B96", "#C6C1BB");
    private static final int RUST = Ramp.hex("#7A4526"), HOLE = Ramp.hex("#0D0B0C");

    @Override public String id() { return "scorpion"; }

    @Override public String head() { return "body"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "scorpion", "scorpion_glow", 1), new Look("rare", "scorpion_rare", "scorpion_rare_glow", 1),
            new Look("B", "scorpion_b", "scorpion_b_glow", 1), new Look("rare B", "scorpion_rare_b", "scorpion_rare_b_glow", 1),
            new Look("usual, venom", "scorpion", "scorpion_venom", 1), new Look("rare, venom", "scorpion_rare", "scorpion_rare_venom", 1),
            new Look("B, venom", "scorpion_b", "scorpion_b_venom", 1), new Look("rare B, venom", "scorpion_rare_b", "scorpion_rare_b_venom", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of() : List.of("fork_*", "helm", "spines_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare");
        Skin skin = look.name().contains("B") ? rare ? RARE_B : USUAL_B : rare ? RARE : USUAL;
        Ramp shell = skin.shell, limb = skin.limb;
        int seam = skin.seam;
        t.fill("carapace,crest,plate_*", p -> shell.at(p.tone() + 0.03 + grain(p)));
        // The kit thinks of the tail as it curls at rest, where it shades itself. Painted like that, it would be black inside.
        t.fill("tail_*", p -> tail(skin, p).at(p.tone() + 0.05 + 0.4 * p.shade + grain(p)));
        t.fill("belly", p -> limb.at(p.tone() + 0.05 + (p.back % 4 == 0 ? -0.25 : 0)));
        // Each plate ends in a pale rim, and what lies under the next one is dark.
        t.fill("plate_*:top+left+right", p -> p.back == 3 ? shell.at(p.tone() + 0.3) : p.back == 0 ? shell.at(p.tone() - 0.22) : Tex.KEEP);
        t.fill("carapace:top+left+right", p -> p.back == 0 || p.side() && p.fy == p.fh - 1 ? shell.at(p.tone() + 0.26) : Tex.KEEP);
        // Two rows of beads along every joint of the tail, a dark joint at both ends.
        t.fill("tail_*", p -> p.face == Face.FRONT || p.face == Face.BACK ? tail(skin, p).at(0.1)
            : p.back == 0 || p.back == p.fw - 1 && p.side() || p.back == p.fh - 1 && !p.side() ? tail(skin, p).at(p.tone() - 0.2)
            : (across(p) == 0 || across(p) == last(p)) && p.back % 2 == 1 ? tail(skin, p).at(p.tone() + 0.34) : Tex.KEEP);
        pincers(t, shell, limb);
        t.fill("thigh_1_l,shin_1_l,toe_1_l", p -> limb.at(p.tone() + 0.12 - 0.014 * (p.box.name.startsWith("toe") ? 14 : 0) + (p.fx % 5 == 4 && p.side() ? -0.2 : 0)));
        t.fill("toe_1_l", p -> p.face == Face.LEFT || p.face != Face.RIGHT && p.fx >= 4 ? TIPS.at(p.tone()) : Tex.KEEP);
        t.fill("jaw_l", p -> p.face == Face.FRONT ? TIPS.at(0.3) : limb.at(p.tone() + (p.back == 0 ? -0.4 : 0.1)));
        stinger(t, skin);
        eyes(t, skin);
        // The seams of the plates and the beads of the tail shine.
        t.light("plate_*:top+left+right", p -> p.back == 3 && (rare || p.side() || p.fx % 3 != 1) ? seam : 0);
        t.light("carapace:left+right", p -> p.fy == p.fh - 1 ? seam : 0);
        t.light("tail_*:left+right+top+bottom", p -> (across(p) == 0 || across(p) == last(p)) && p.back % 5 == 3 && p.back < 9 ? seam : 0);
        t.light("finger_l:top,thumb_l:top", p -> p.fx == 1 && p.back % 3 == 1 ? seam : 0);
        t.light("thigh_1_l:top,shin_1_l:top", p -> p.fx % 5 == 3 ? seam : 0);
        relics(t, shell);
        if (look.name().endsWith("venom")) venom(t, skin);
    }

    /** The last two joints of the tail may have a colour of their own. */
    private static Ramp tail(Skin skin, Tex.Px p) { return p.box.name.equals("tail_4") || p.box.name.equals("tail_5") ? skin.end : skin.shell; }

    /** Only the venom: a vein along the tail that swells towards the end, the bulb and the point, brightly lit. */
    private static void venom(Tex t, Skin skin) {
        t.light("*", p -> 0);
        t.light("tail_*:left+right+top+bottom", p -> {
            boolean isVein = across(p) == 0 || across(p) == last(p);
            return isVein && Pattern.hash(p.back, p.box.name.hashCode(), 6) > 0.2 ? skin.venom.at(0.15 + 0.13 * (p.box.name.charAt(5) - '0')) : 0;
        });
        t.light("bulb", p -> vein(p) ? 0 : skin.venom.at(0.75 + 0.3 * Pattern.patches(p.x, p.y, p.z, 2.5, 12)));
        t.light("barb_tip", p -> skin.venom.at(1));
        t.light("barb", p -> p.fx == 0 && p.side() ? skin.venom.at(0.8) : 0);
    }

    /** A worn hide with small bumps. */
    private static double grain(Tex.Px p) {
        return 0.09 * Pattern.patches(p.x, p.y, p.z, 3.4, 41) + (Pattern.hash(p.u, p.v, 5) > 0.93 ? 0.16 : 0);
    }

    /** Place across the tail, whichever long side of it this is. */
    private static int across(Tex.Px p) { return p.side() ? p.fy : p.fx; }

    private static int last(Tex.Px p) { return p.side() ? p.fh - 1 : p.fw - 1; }

    /** Swollen hands, nearly black at the fingers, with pale teeth on the inner edges. */
    private static void pincers(Tex t, Ramp shell, Ramp limb) {
        t.fill("arm_l,fore_l", p -> limb.at(p.tone() + grain(p) + (p.back == 0 ? -0.2 : 0)));
        t.fill("palm_l", p -> {
            // Redder and darker towards the fingers.
            double tone = p.tone() + 0.06 + grain(p) + (p.side() && p.fy == 0 ? 0.2 : 0);
            return p.face != Face.FRONT && p.back < 3 - Pattern.hash(p.fy, p.fx / 2, 3) * 2 ? shell.at(tone) : limb.at(tone - 0.12);
        });
        t.fill("finger_l,thumb_l", p -> shell.at(p.tone() + 0.05 + (p.side() && p.fy == 0 ? 0.25 : 0)));
        t.fill("finger_tip_l,thumb_tip_l", p -> TIPS.at(p.tone() + (p.side() && p.fy == 0 ? 0.2 : 0)));
        t.fill("finger_l:right,thumb_l:left", p -> p.fy == 2 && p.back % 2 == 0 ? Ramp.hex("#D9C6A0") : Tex.KEEP);
    }

    /** A bulb one can look into, with a last glimmer in it when it is empty, and a black thorn. */
    private static void stinger(Tex t, Skin skin) {
        Ramp shell = skin.end;
        t.fill("bulb", p -> vein(p) ? shell.at(p.tone()) : skin.venom.at(p.tone() + 0.3 * p.shade + 0.2 + 0.2 * Pattern.patches(p.x, p.y, p.z, 2.5, 12)));
        t.light("bulb", p -> vein(p) ? 0 : skin.venom.at(p.tone() + 0.3 * p.shade - 0.25 + 0.25 * Pattern.patches(p.x, p.y, p.z, 2.5, 12)));
        t.fill("barb,barb_tip", p -> TIPS.at(p.tone() + 0.1));
        t.fill("barb_tip:front+back", p -> skin.venom.at(0.9));
    }

    /** The shell reaches over the bulb in ribs. */
    private static boolean vein(Tex.Px p) {
        return p.face == Face.FRONT || p.side() && p.face != Face.BACK && (p.back == 0 || p.fy == 0 || p.fy == p.fh - 1 && p.back < 3)
            || !p.side() && (p.back < 2 || p.fx == 0 || p.fx == p.fw - 1);
    }

    /** Two on top in the middle and three small ones at each corner, as scorpions have them. */
    private static void eyes(Tex t, Skin skin) {
        t.pens("k", "#0C0909", "e", skin.eye + "/" + skin.eye, "d", skin.dimEye + "/" + skin.dimEye);
        t.stamp("crest", Face.FRONT, 0, 0, ".ek..ke.");
        t.stamp("carapace", Face.FRONT, 0, 0, "ke........ek", "ed.kkkkkk.de", "kk........kk");
        t.flanks("carapace", 0, 0, "ekd", "k");
    }

    /** What only the rare one has: spines, and the helmet it ran through. */
    private static void relics(Tex t, Ramp shell) {
        t.fill("spines_*", p -> p.fy < 5 - spine(p.back) ? 0 : p.fy == 5 - spine(p.back) ? Ramp.hex("#B9AFA6") : shell.at(0.75 - 0.1 * p.fy));
        t.fill("helm", p -> {
            boolean rust = Pattern.field(p.x / 3, p.y / 3, p.z / 3, 77) > 0.6;
            return p.face == Face.FRONT && p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 ? HOLE : rust ? RUST : IRON.at(p.tone() + 0.1);
        });
        // The slit for the eyes, and the torn hole the tail came through.
        t.fill("helm:top", p -> (p.fy == 5 && p.fx > 0 && p.fx < p.fw - 1) || p.fx == p.fw / 2 && p.fy > 4 ? HOLE : Tex.KEEP);
        t.fill("helm:back", p -> Math.hypot(p.fx - 4, p.fy - 4) < 3.4 + Pattern.hash(p.fx, p.fy, 9) ? HOLE : Tex.KEEP);
    }

    /** How high the row of spines is at this place: a tooth every four pixels. */
    private static int spine(int along) { return new int[] {2, 5, 3, 1}[along % 4]; }
}
