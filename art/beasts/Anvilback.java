package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Tortoise with plates of dull iron, polished where the weather and other shells have rubbed them, and moss where nothing has. */
public final class Anvilback implements Creature {
    private static final Ramp IRON = Ramp.of("#26292C", "#33383B", "#3E4347", "#4A5054", "#575E62", "#656D72", "#737C80", "#8E979B");
    private static final Ramp WORN = Ramp.of("#575E62", "#737C80", "#8E979B", "#A9B1B4", "#C3C9CB");
    private static final Ramp MOSS = Ramp.of("#4C5A3E", "#65744F", "#7C8A65", "#8E9A78", "#A6B08D");
    private static final Ramp SKIN = Ramp.of("#38372A", "#4A4937", "#5B5A43", "#6B6A4F", "#7E7C5E", "#949171");
    private static final Ramp BELLY = Ramp.of("#8F7445", "#B4945C", "#D0B077", "#E8C98F", "#F5DEB0");
    private static final Ramp HORN = Ramp.of("#2B2822", "#453F34", "#635A48", "#857A61");

    /** A rare one: iron that has been in the fire too long, and the heat that is still in it. */
    private static final Ramp BURNT = Ramp.of("#0D0C0D", "#171517", "#222022", "#2F2C2D", "#403B3A", "#544D4A");
    private static final Ramp HEAT = Ramp.of("#5E1A0C", "#A8330F", "#E8651A", "#FFA63A", "#FFE08A");
    private static final Ramp ASHEN = Ramp.of("#1B1716", "#2A2422", "#3A322E", "#4B413B", "#5E5249");
    private static final Ramp WOOD = Ramp.of("#2E2015", "#453020", "#5E432C", "#795A3B");

    @Override public String id() { return "anvilback"; }

    @Override public List<Look> looks() { return List.of(new Look("anvilback", "anvilback", "anvilback_glow", 1), new Look("rare", "anvilback_rare", "anvilback_rare_glow", 1)); }

    /** The boxes that only a rare one has. */
    static final List<String> RARE = List.of("spike_*", "point_*", "ram*", "hammer", "shaft", "wrap", "brow_spike_*", "cuff_*", "chain_*");

    @Override public List<String> hidden(Look look) { return look.name().equals("rare") ? List.of() : RARE; }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> p.box.plane() ? 0 : SKIN.at(p.tone() + 0.1 * Pattern.scales(p.u, p.v, 3, 3)));
        shell(t);
        moss(t);
        t.fill("belly,belly_front", p -> BELLY.at(p.tone() + 0.32 + (p.up < -0.5 ? 0.15 : 0) + 0.5 * (Pattern.plate(p.fx, p.fy, p.fw / 2, 8) - 0.45)));
        head(t);
        // Heavy scales in front of the legs, blunt claws below.
        t.fill("arm_l:front+left,fore_l:front+left,shank_l:left+back,haunch_l:left+back", p -> SKIN.at(p.tone() + 0.1 + 0.2 * Pattern.scales(p.fx, p.fy, 4, 3)));
        t.fill("foot_l,heel_l", p -> SKIN.at(p.tone() - 0.12 + 0.12 * Pattern.scales(p.u, p.v, 4, 2)));
        t.fill("claws_l,nails_l", p -> p.face != Face.LEFT && p.face != Face.RIGHT && p.fx % 2 == 1 ? 0 : HORN.at(p.up > 0.5 ? 0.9 : 0.6));
        if (look.name().equals("rare")) forge(t);
    }

    /** Black iron without any moss, with a fire inside that shows between the plates, on the worn crown and in its eyes. */
    private static void forge(Tex t) {
        t.fill("arm_l,fore_l,foot_l,haunch_l,shank_l,heel_l,neck,skull,brow,jaw,tail*", p -> ASHEN.at(p.tone() + 0.05 + 0.25 * Pattern.scales(p.fx, p.fy, 4, 3)));
        t.fringe("wattle:left", ASHEN, true, 0.5);
        t.fill("beak,hook", p -> HORN.at(p.tone() + 0.1));
        t.fill("rim,core", p -> BURNT.at(0.4 * p.tone()));
        t.fill("scute_*,skirt_*", p -> {
            int wide = p.fw > 13 ? p.fw / (p.fw > 14 ? 3 : 2) : p.fw;
            return BURNT.at(0.1 + 0.3 * p.tone() + 0.55 * Pattern.plate(p.fx, p.fy, wide, p.fh));
        });
        t.fill("spike_*,point_*,ram*,brow_spike_*,hammer,cuff_l", p -> BURNT.at(p.tone() + 0.15 + (p.side() && p.fy == 0 ? 0.3 : 0)));
        t.fill("shaft,wrap", p -> p.box.name.equals("wrap") ? ASHEN.at(p.fy % 2 == 0 ? 0.9 : 0.3) : WOOD.at(p.tone() + 0.2));
        t.fill("chain_l:left+right", p -> p.fy % 3 == 1 ? (p.fx == 1 ? BURNT.at(0.9) : 0) : p.fx == 1 && p.fy % 3 == 2 ? 0 : BURNT.at(0.75));
        t.fill("belly,belly_front", p -> ASHEN.at(p.tone() + 0.3 + 0.4 * (Pattern.plate(p.fx, p.fy, p.fw / 2, 8) - 0.45)));
        // Hottest where the metal is thinnest or has just been struck.
        t.fill("*", p -> heat(p) > 0 ? HEAT.at(heat(p)) : Tex.KEEP);
        t.light("*", p -> heat(p) > 0 ? HEAT.at(heat(p) - 0.12) : 0);
        t.pens("k", "#120E0C", "e", "#FFD070/#FFD070", "n", "#0A0808");
        t.flanks("skull", 0, 1, "kkk", "eek", "kk");
        t.stamp("skull", Face.FRONT, 0, 1, "k......k", "e......e", "k......k");
        t.stamp("beak", Face.FRONT, 0, 1, ".n.n.");
    }

    /** How hot the shell is here, 0 for cold. */
    private static double heat(Tex.Px p) {
        String box = p.box.name;
        if (box.equals("crown") && p.up > 0.5) {
            // Round the hammer the crown still glows as if it lay on the forge.
            double far = Math.hypot(p.x - 2.5, p.z - 4) / 9;
            return Pattern.patches(p.x, 0, p.z, 2.4, 41) + 0.25 > far ? 0.95 - 0.75 * far : 0;
        }
        if (box.startsWith("scute") || box.startsWith("belly")) {
            // Cracks, thin and broken.
            double crack = Math.abs(Pattern.field(p.x / 4.5, p.y / 4.5, p.z / 4.5, 52) - 0.5);
            return crack < 0.035 ? 0.75 : crack < 0.06 && Pattern.hash(p.u, p.v, 8) > 0.5 ? 0.35 : 0;
        }
        if (box.equals("rim") || box.equals("core")) return Pattern.patches(p.x, p.y, p.z, 2.5, 17) > 0.5 ? 0.4 : 0;
        if (box.startsWith("point") || box.equals("ram_tip")) return 0.3 + 0.25 * Pattern.hash(p.u, p.v, 5);
        return 0;
    }

    /** Iron scutes with growth rings, bright metal on the crown and horn. */
    private static void shell(Tex t) {
        t.fill("rim,core", p -> IRON.at(0.1 + 0.3 * p.tone()));
        t.fill("scute_*,skirt_*", p -> {
            // The two wide pieces at the front and back are drawn as several plates side by side.
            int wide = p.fw > 13 ? p.fw / (p.fw > 14 ? 3 : 2) : p.fw;
            return IRON.at(0.14 + 0.3 * p.tone() + 0.6 * Pattern.plate(p.fx, p.fy, wide, p.fh) + 0.1 * Pattern.hash((int) (p.x + 40) / 6, (int) (p.z + 40) / 9, 7));
        });
        t.fill("crown,horn*", p -> {
            if (p.up > 0.5) {
                boolean edge = p.box.name.equals("crown") && (p.fx == 0 || p.fx == p.fw - 1 || p.fy == p.fh - 1);
                return WORN.at(edge ? 0.95 : 0.55 + 0.17 * Pattern.patches(p.x, 0, p.z, 3.2, 21));
            }
            return p.fy == 0 && p.side() ? WORN.at(0.55) : IRON.at(0.25 + 0.4 * p.tone() + 0.1 * Pattern.patches(p.x, p.y * 2, p.z, 3, 22));
        });
    }

    /** Moss lies in cushions on the plates and runs down from their upper edge, but never on the crown. */
    private static void moss(Tex t) {
        t.fill("scute_*,skirt_*,rim", p -> {
            double grown = Pattern.field(p.x / 6.5, p.y / 9, p.z / 6.5, 31) + 0.08 - 0.03 * p.fy;
            return p.up < -0.5 || grown < 0.58 ? Tex.KEEP : MOSS.at(grown < 0.62 ? 0.2 : 0.5 + (p.up > 0.5 ? 0.15 : 0) + 0.2 * Pattern.scales(p.u, p.v, 3, 2));
        });
    }

    /** Amber eyes under a heavy brow, and a horny beak with a hook. */
    private static void head(Tex t) {
        t.fill("neck", p -> SKIN.at(p.tone() - 0.1 + (p.face == Face.FRONT || p.back % 2 == 0 ? -0.12 : 0.1)));
        t.fringe("wattle:left", SKIN, true, 0.5);
        t.fill("brow", p -> SKIN.at(p.tone() + 0.18 + 0.25 * Pattern.scales(p.fx, p.fy, 3, 3)));
        t.fill("beak,hook", p -> p.y > 9 ? SKIN.at(p.tone() + 0.15) : HORN.at(p.tone() + 0.3 - (p.side() && p.fy == p.fh - 1 ? 0.3 : 0)));
        t.fill("jaw", p -> p.side() && p.fy == 0 ? Ramp.hex("#26241B") : SKIN.at(p.tone() - 0.02));
        t.pens("k", "#1C1B14", "e", "#F2B84B/#F2B84B", "n", "#15130F");
        t.flanks("skull", 0, 1, "kkk", "ek", "kk");
        t.stamp("skull", Face.FRONT, 0, 1, "k......k", "e......e", "k......k");
        t.stamp("beak", Face.FRONT, 0, 1, ".n.n.");
    }
}
