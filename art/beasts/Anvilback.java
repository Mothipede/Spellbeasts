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

    @Override public String id() { return "anvilback"; }

    @Override public List<Look> looks() { return List.of(new Look("anvilback", "anvilback", "anvilback_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> p.box.plane() ? 0 : SKIN.at(p.tone() + 0.1 * Pattern.scales(p.u, p.v, 3, 3)));
        shell(t);
        moss(t);
        t.fill("belly,belly_front", p -> BELLY.at(p.tone() + 0.32 + (p.up < -0.5 ? 0.15 : 0) + 0.5 * (plate(p.fx, p.fy, p.fw / 2, 8) - 0.45)));
        head(t);
        // Heavy scales in front of the legs, blunt claws below.
        t.fill("arm_l:front+left,fore_l:front+left,shank_l:left+back,haunch_l:left+back", p -> SKIN.at(p.tone() + 0.1 + 0.2 * Pattern.scales(p.fx, p.fy, 4, 3)));
        t.fill("foot_l,heel_l", p -> SKIN.at(p.tone() - 0.12 + 0.12 * Pattern.scales(p.u, p.v, 4, 2)));
        t.fill("claws_l,nails_l", p -> p.face != Face.LEFT && p.face != Face.RIGHT && p.fx % 2 == 1 ? 0 : HORN.at(p.up > 0.5 ? 0.9 : 0.6));
    }

    /** Iron scutes with growth rings, bright metal on the crown and horn. */
    private static void shell(Tex t) {
        t.fill("rim,core", p -> IRON.at(0.1 + 0.3 * p.tone()));
        t.fill("scute_*,skirt_*", p -> {
            // The two wide pieces at the front and back are drawn as several plates side by side.
            int wide = p.fw > 13 ? p.fw / (p.fw > 14 ? 3 : 2) : p.fw;
            return IRON.at(0.14 + 0.3 * p.tone() + 0.6 * plate(p.fx, p.fy, wide, p.fh) + 0.1 * Pattern.hash((int) (p.x + 40) / 6, (int) (p.z + 40) / 9, 7));
        });
        t.fill("crown,horn*", p -> {
            if (p.up > 0.5) {
                boolean edge = p.box.name.equals("crown") && (p.fx == 0 || p.fx == p.fw - 1 || p.fy == p.fh - 1);
                return WORN.at(edge ? 0.95 : 0.55 + 0.17 * Pattern.patches(p.x, 0, p.z, 3.2, 21));
            }
            return p.fy == 0 && p.side() ? WORN.at(0.55) : IRON.at(0.25 + 0.4 * p.tone() + 0.1 * Pattern.patches(p.x, p.y * 2, p.z, 3, 22));
        });
    }

    /** One plate of a shell, from 0 to 1: a dark seam below and behind it, a rubbed edge above, rings that step up to a pale middle. */
    private static double plate(int across, int down, int wide, int tall) {
        int x = Math.floorMod(across, wide), y = Math.floorMod(down, tall);
        int ring = Math.min(Math.min(x, wide - 1 - x), Math.min(y, tall - 1 - y)), middle = (Math.min(wide, tall) - 1) / 2;
        if (x == wide - 1 || y == tall - 1) return 0;
        if (ring == 0) return y == 0 ? 0.85 : 0.6;
        return ring >= middle ? 0.8 : ring % 2 == 1 ? 0.35 : 0.55;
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
