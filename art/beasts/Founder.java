package beasts;

import java.util.List;
import kit.Auras;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The Founder, the shapeshifter that turns into bosses: a white robe like those of the others, with gold where they have the colour of
 * their lands, and an empty hood. What it has of each boss wears the colours of that boss. Each of the six tablets behind it has the
 * light of one of the lands in Lands.java.
 */
public final class Founder extends Shapeshifter {
    private static final Ramp GOLD = Ramp.of("#5A3E10", "#8E651C", "#C08A28", "#E5AE3E", "#FFDF8A", "#FFF6D0");
    private static final Ramp STONE = Ramp.of("#1E1A22", "#2C2731", "#3C3642", "#504957", "#696172");
    private static final Ramp BONE = Ramp.of("#6E6252", "#948671", "#B9AB94", "#DACFBA", "#F2EBDD");
    // Of the bosses: shell and moss, steel and copper, feathers, carapace and crystal, moth, and soot.
    private static final Ramp SHELL = Ramp.of("#1B232A", "#28333B", "#37454E", "#4A5B64", "#647781"), MOSS = Ramp.of("#3A4A22", "#56692F", "#76893F");
    private static final Ramp STEEL = Ramp.of("#4B5058", "#717883", "#9BA3AD", "#C6CDD4", "#F0F4F7"), COPPER = Ramp.of("#5A2C18", "#8A4524", "#B8693A", "#DC8F58");
    private static final Ramp FEATHER = Ramp.of("#141C28", "#1F2C3D", "#2F4158", "#455D78");
    private static final Ramp CARAPACE = Ramp.of("#1A1018", "#3A1A1E", "#5E2A28", "#854037"), CRYSTAL = Ramp.of("#2A1A78", "#4A2FA8", "#7A55E0", "#A77BFF", "#E6DAFF");
    private static final Ramp MOTH = Ramp.of("#15111F", "#241D33", "#362D4B", "#4D4267", "#6A5D86");
    /** The colours of the lands, in their order. Its aura has them too. */
    public static final String[] LANDS = {"#F0403A", "#F5CF4A", "#45B4E8", "#9A78FF", "#F2F2FF", "#FF7A1C"};

    /** The first rune that the tablet of each of these lands has in gate.py. */
    public static final int[] RUNES = {0, 3, 4, 2, 7, 1};

    @Override public String folder() { return "founder"; }

    @Override public List<Look> looks() { return List.of(new Look("usual", "founder", "founder_glow", 1), new Look("waits", "founder", "founder_glow", 1)); }

    /** While it waits it has nothing of the bosses on it. */
    @Override public List<String> hidden(Look look) {
        return look.name().equals("usual") ? List.of() : BOSSES;
    }

    @Override public void paint(Tex t, Look look, int frame) {
        shapeshifter(t, GOLD, "#FFC94A", "#7A3A10");
        bosses(t);
        for (int i = 0; i < LANDS.length; i++) tablet(t, "shard_" + (i + 1), LANDS[i], Auras.rune(RUNES[i])[0]);
        t.fill("shard_tip_1", p -> STONE.at(p.tone() + 0.1));
        Tex.Paint ring = p -> Ramp.hex(p.side() && p.fx % 4 == 1 ? "#FFE28A" : "#F0AE2C");
        t.fill("arc_1", ring);
        t.light("arc_1", ring);
    }

    private static void bosses(Tex t) {
        // Grand Shell
        t.fill("shell_arm,shell_rim", p -> SHELL.at(p.tone() + 0.5 * Pattern.plate(p.fx, p.fy, 4, 5) - 0.2));
        t.fill("shell_arm,shell_rim", p -> Pattern.patches(p.x, p.y, p.z, 2.4, 8) > 0 && p.up >= 0 ? MOSS.at(p.tone()) : Tex.KEEP);
        t.fill("shell_fist", p -> COPPER.at(p.tone() - 0.35 + 0.1 * Pattern.patches(p.x, p.y, p.z, 2, 4)));
        t.fill("shell_spike_a", p -> SHELL.at(p.tone() + 0.3 - 0.06 * p.down));
        t.pens("o", "#FF7A3C/#FF7A3C");
        for (Face face : new Face[] {Face.FRONT, Face.BACK, Face.LEFT, Face.RIGHT}) t.stamp("shell_arm", face, 0, 0, "", "", "..o....", "..oo...", "...o...", "...oo..", "....o..");
        // Nine Swords
        t.fill("sword_a,sword_b", p -> STEEL.at(p.tone() + 0.15 + (p.fw > 1 && (p.fx == 0 || p.fx == p.fw - 1) ? 0.3 : 0)));
        t.fill("sword_a:left+right", p -> p.fy == p.fh - 1 && p.fx != 1 && p.fx != 2 ? 0 : p.fw > 3 && (p.fx == 1 || p.fx == 2) && p.fy < p.fh - 4 ? STEEL.at(0.2) : Tex.KEEP);
        t.fill("sword_hilt", p -> COPPER.at(p.tone() + 0.1 + (p.side() && p.fx % 2 == 0 ? 0.15 : 0)));
        // Storm Heron
        t.fill("plume_m", p -> p.fy < 3 && p.side() || p.face == Face.TOP ? Ramp.hex("#7FD8FF") : FEATHER.at(p.tone() + 0.2));
        t.light("plume_m", p -> p.fy < 3 && p.side() || p.face == Face.TOP ? Ramp.hex("#7FD8FF") : 0);
        // Crystal Jaw
        t.fill("tail_1,tail_2,tail_3,leg_a_l", p -> CARAPACE.at(p.tone() + 0.1 + (p.side() && p.fy % 3 == 2 ? -0.3 : 0)));
        t.fill("tail_shard_*,tail_spike", p -> CRYSTAL.at(p.tone() + 0.15 + (p.fx % 2 == 0 ? 0.2 : 0)));
        t.light("tail_shard_*,tail_spike", p -> p.fx % 2 == 0 ? CRYSTAL.step(2) : 0);
        // Quiet One
        t.fill("wing_l", p -> wing(p.fx, p.fy, p.fw, p.fh));
        t.light("wing_l", p -> eye(p.fx, p.fy) > 2.2 && eye(p.fx, p.fy) < 4 ? Ramp.hex("#FF8A94") : 0);
        // Old Cinder
        Tex.Paint fire = p -> {
            int height = 3 + (int) (Pattern.hash(p.fx, 3, 5) * (p.fh - 2)), up = p.fh - 1 - p.fy;
            return up >= height ? 0 : Ramp.hex(up < height * 0.3 ? "#FFE08A" : up < height * 0.65 ? "#FF8A1C" : "#D8330E");
        };
        t.fill("flame_back,flame_l", fire);
        t.light("flame_back,flame_l", fire);
    }

    /** How far this place on a wing is from the middle of its eye spot. */
    private static double eye(int x, int y) { return Math.hypot(x - 10.5, (y - 9) * 0.85); }

    private static int wing(int x, int y, int w, int h) {
        // The fore edge rises to the tip, and the hem hangs in rags.
        double top = 8 - x * 0.38, bottom = h - Math.abs(x - 8) * 0.6 - Pattern.hash(x, 1, 4) * 4;
        if (y < top || y > bottom) return 0;
        double far = eye(x, y);
        if (far < 2.2) return Ramp.hex("#0C0812");
        if (far < 4) return Ramp.hex("#FF8A94");
        if (far < 5.2) return Ramp.hex("#F6EEDC");
        return y < top + 1 ? BONE.at(0.5) : MOTH.at(0.55 + (x % 4 == 0 ? 0.25 : 0) - 0.02 * y);
    }

    /** Dark stone with a light rim and the rune that the tablet of these lands has on the altar. */
    private static void tablet(Tex t, String box, String colour, String[] rune) {
        t.fill(box, p -> STONE.at(p.tone() + (p.side() ? 0.1 : p.fx == 0 || p.fy == 0 || p.fx == p.fw - 1 ? 0.35 : 0)));
        t.pens("c", colour + "/" + colour);
        // Upright when it hangs at the top of the ring.
        String[] turned = List.of(rune).reversed().stream().map(row -> new StringBuilder(row).reverse().toString()).toArray(String[]::new);
        t.stamp(box, Face.TOP, 0, 1, turned);
        t.stamp(box, Face.BOTTOM, 0, 1, turned);
    }
}
