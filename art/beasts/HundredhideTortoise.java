package beasts;

import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Hundredhide in the shape of an Anvilback. The shell is a book: covers outside, and pages inside when the plates swing open. */
public final class HundredhideTortoise extends Hundredhide {
    public HundredhideTortoise() { super("hundredhide_tortoise"); }

    /** What only a rare Anvilback has is never seen on it. */
    @Override public java.util.List<String> hidden(Look look) { return Anvilback.RARE; }

    @Override void shape(Tex t) {
        // Covers: every plate is one hide with a line of thread along its edges.
        cover(t, "scute_1_l", BOAR);
        cover(t, "scute_2_l", SHELL);
        cover(t, "scute_3_l", STAG);
        cover(t, "scute_4_l", WOLF);
        cover(t, "scute_5", MOTH);
        cover(t, "scute_6", MOLE);
        cover(t, "crown", INK);
        // Under the covers the edges of many pages.
        t.fill("skirt_*,rim", p -> PAPER.at(p.tone() - 0.2 + (p.side() && p.fy % 2 == 1 ? -0.3 : 0.05)));
        t.fill("neck", p -> hair(p, MOLE));
        sew(t, "skull,brow", INK, STAG, 0.55);
        sew(t, "arm_l", STORM, INK, 0.5);
        sew(t, "haunch_l", INK, BOAR, 0.5);
        t.fill("core", p -> page(p.fx, p.fy, p.fw, 0.95 - 0.4 * p.shade));
        // The inner side of each plate is the inside of a cover.
        t.fill("scute_1_l:right,scute_2_l:right,scute_3_l:back,scute_4_l:front,scute_5:back,scute_6:front", p -> page(p.fx, p.fy, p.fw, 0.7));
        // Its weak place, so it stands out: bare paper, sewn up the middle.
        t.fill("belly,belly_front", p -> Math.abs(p.fx - p.fw / 2) < 1 && p.fy % 3 != 2 ? GOLD : page(p.fx % (p.fw / 2), p.fy, p.fw / 2, 0.85 - 0.3 * p.shade));
        t.fill("horn*:sides", p -> INK.at(p.fy == 0 ? 1 : 0.3 * p.tone()));
        t.fill("claws_l,nails_l", p -> p.face != Face.LEFT && p.face != Face.RIGHT && p.fx % 2 == 1 ? 0 : PAPER.at(p.up > 0.5 ? 0.9 : 0.6));
        t.fill("beak,hook", p -> INK.at(p.tone() + 0.25));
        t.fill("jaw:left+right+front", p -> p.fy == 0 ? INK.at(0) : Tex.KEEP);
        hang(t, "wattle:left");
    }

    /** A plate of the shell, painted like the cover of a book: scaly hide, single stitches one pixel inside its edges, a rim of ink. */
    private static void cover(Tex t, String box, Ramp hide) {
        t.fill(box, p -> {
            int edge = Math.min(Math.min(p.fx, p.fw - 1 - p.fx), Math.min(p.fy, p.fh - 1 - p.fy));
            if (edge == 0) return INK.at(p.tone() + 0.1);
            if (edge == 1 && p.fh > 3) return (p.fx + p.fy) % 3 == 0 ? GOLD : hide.at(p.tone() - 0.3);
            return hide.at(p.tone() - 0.12 + 0.18 * Pattern.scales(p.fx, p.fy, 3, 3));
        });
    }

    @Override void eyes(Tex t) {
        t.flanks("skull", 0, 0, "kkkk", "pgpk", "kkkk");
        t.stamp("skull", Face.FRONT, 0, 0, "kk....kk", "gk....kg", "kk....kk");
    }
}
