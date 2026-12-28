package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Tex;

/** A quill of Hundredhide's crest, in the same paper, ink and gold. The glowing point says that it draws lightning. */
public final class Quill implements Creature {
    @Override public String id() { return "quill"; }

    @Override public List<Look> looks() { return List.of(new Look("quill", "quill", "quill_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("shaft", p -> p.back < 5 ? Hundredhide.INK.at(0.2 + 0.1 * p.back) : Hundredhide.PAPER.at(p.back % 4 == 3 ? 0.4 : 0.85));
        t.fill("knob", p -> Hundredhide.GOLD);
        t.light("knob", p -> Hundredhide.POINT);
        t.pens("p", "#F4F0E4", "d", "#CBC3AF", "s", "#B3AB96", "k", "#292833");
        // The feather, cut like a flag, with inked ends.
        t.stamp("vane_l", Face.LEFT, 0, 0, "____ppk__", "__ppdppkk", "pppdpppdk");
    }
}