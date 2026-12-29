package beasts;

import kit.Model.Face;
import kit.Tex;

/** Hundredhide in the shape of Old Cinder. Strips of paper stand up where the wolf has fire, and pages show between the ribs. */
public final class HundredhideWolf extends Hundredhide {
    public HundredhideWolf() { super("hundredhide_wolf"); }

    @Override public String head() { return "head"; }

    /** Seen more from the side in the journal, so that the paper teeth and the seams of the snout show. */
    @Override public double[] headTurn() { return new double[] {-60, 8}; }

    @Override void shape(Tex t) {
        sew(t, "chest", STORM, BOAR, 0.45);
        sew(t, "rump", INK, WOLF, 0.5);
        sew(t, "blade_l", STAG, INK, 0.5);
        sew(t, "neck", MOTH, INK, 0.4);
        sew(t, "skull", INK, EAGLE, 0.6);
        sew(t, "snout", BOAR, INK, 0.55);
        sew(t, "thigh_l", WOLF, STAG, 0.5);
        sew(t, "arm_l,tail_tip", MOLE, INK, 0.5);
        t.fill("furnace", p -> page(p.fx, p.fy, p.fw, 0.35 + 0.4 * p.tone()));
        t.fill("rib_*", p -> INK.at(p.tone() + 0.2));
        t.fill("slag_*,nose", p -> INK.at(p.tone()));
        t.fill("claw_l_1,fang_l", p -> PAPER.at(p.tone() + 0.3 - (p.side() ? 0.12 * p.fy : 0)));
        t.fill("teeth", p -> p.side() && p.fx % 2 == 0 ? PAPER.at(0.9) : 0);
        // The mouth: a line of ink outside, and paper inside.
        t.fill("snout:left+right+front,jaw:left+right+front", p -> p.fy == (p.box.name.equals("jaw") ? 0 : p.fh - 1) ? INK.at(0) : Tex.KEEP);
        t.fill("snout:bottom,jaw:top", p -> PAPER.at(0.3));
        t.fill("mane_mid:left,mane_l:left,tail_flame_l:left,spine_flame:left", p -> strips(p.back - (p.fh - 1 - p.fy) / 2, p.fh - 1 - p.fy, p.fh, p.box.name.length()));
        t.fill("mane_cross:front", p -> strips(p.fx, p.fh - 1 - p.fy, p.fh, 3));
        hang(t, "ruff_fringe:front,ruff_low:front,belly:left,beard:left");
        t.fill("ruff_side_l:left,cheek_l:left,elbow_l:left,thigh_fur_l:left", p -> strips(p.fy, p.back, p.fw, 2));
        t.fill("ear_rag_r:front", p -> p.fy > p.fx % 3 ? PAPER.at(0.6) : 0);
    }

    @Override void eyes(Tex t) {
        t.stamp("skull", Face.FRONT, 0, 1, "kkkk...kkkk", "kpgk...kgpk", "kkkk...kkkk");
        t.stamp("skull", Face.LEFT, 0, 1, "kkkk", "pgpk", "kkkk");
        t.stamp("skull", Face.RIGHT, 5, 1, "kkkk", "kpgp", "kkkk");
    }
}
