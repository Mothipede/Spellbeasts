package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * An old billy goat: coal black with horns of old bone, or white as ash with black horns. The eyes are gold, with the
 * lying pupil that goats have. The front of the horns is worn pale and split from ramming.
 */
public final class GrudgeGoat implements Creature {
    /** The colours of one skin. */
    private record Skin(Ramp coat, Ramp hair, Ramp face, Ramp horn) { }

    private static final Ramp BONE = Ramp.of("#3A2C22", "#5C4837", "#86705A", "#B39C7F", "#DCCBAA");
    private static final Skin COAL = new Skin(Ramp.blend(5, "#100D0E", "#211C1D", "#3B3333"), Ramp.blend(5, "#0B090A", "#1B1617", "#352D2D"),
        Ramp.blend(5, "#1A1516", "#332B2B", "#574A46"), BONE);
    private static final Skin ASH = new Skin(Ramp.blend(5, "#7C736A", "#ADA396", "#DAD2C4"), Ramp.blend(5, "#8C8378", "#C2B8AA", "#EFE8DA"),
        Ramp.blend(5, "#1C1718", "#383030", "#5C504C"), Ramp.of("#120F10", "#231D1D", "#3A3130", "#5A4D49", "#8A7A70"));

    @Override public String id() { return "grudge_goat"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "grudge_goat", "grudge_goat_glow", 1), new Look("b", "grudge_goat_b", "grudge_goat_b_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        Skin skin = look.name().equals("b") ? ASH : COAL;
        coat(t, skin);
        face(t, skin);
        horns(t, skin);
    }

    /** Coarse hair, longest along the spine, under the throat and down the flanks, and bare dark legs with worn hooves. */
    private static void coat(Tex t, Skin skin) {
        t.fill("chest,withers,loin,rump,neck,arm_l,thigh_l,tail", p ->
            skin.coat.at(p.tone() + 0.08 + 0.012 * (p.y - 16) + 0.2 * Pattern.coat(p, 0.6, 5)));
        t.fill("shin_l,shank_l,hock_l", p -> skin.face.at(p.tone() - 0.05 + (Pattern.hash(p.u, p.v / 2, 5) > 0.7 ? 0.2 : 0)));
        t.fill("hoof_l,hoof_back_l", p -> Ramp.hex(p.side() && p.down == p.fh - 1 ? "#9A8A74" : p.face == Face.FRONT && p.fx == p.fw / 2 ? "#0A0808" : "#241D1B"));
        t.fringe("skirt_l:left", skin.hair, true, 0.72);
        t.fringe("brisket:left", skin.hair, true, 0.6);
        t.fringe("mane_throat:left", skin.hair, true, 0.7);
        t.fringe("beard:left", skin.hair, true, 0.85);
        t.fill("knob_a", p -> skin.horn.at(p.tone() + 0.15));
    }

    /** A long bony face with a pale nose, and eyes that shine gold with a bar across them. */
    private static void face(Tex t, Skin skin) {
        t.fill("skull,muzzle,bridge,plate,jaw,ear_l", p -> skin.face.at(p.tone() + 0.05 + 0.14 * Pattern.coat(p, 0.4, 3)));
        t.fill("bridge", p -> skin.face.at(p.tone() + 0.25));
        t.pens("k", "#080606", "g", "#F2B632/#F2B632", "G", "#FFD974/#FFD974", "n", "#0D0A0A");
        // A goat's eyes bulge, with a lying bar for a pupil: one on each side of the head and a third on the forehead.
        Tex.Paint gold = p -> Ramp.hex("#F2B632");
        t.fill("eye_l,third_eye", gold);
        t.light("eye_l,third_eye", gold);
        t.stamp("eye_l", Face.LEFT, 0, 0, "gGg", "kkk", "ggg");
        t.stamp("third_eye", Face.FRONT, 0, 0, "gGg", "kkk", "ggg");
        t.stamp("muzzle", Face.FRONT, 0, 0, ".....", "n...n", "nn.nn", ".nnn.");
        t.fill("ear_l:front", p -> p.fy == 1 && p.fx > 0 && p.fx < p.fw - 1 ? Ramp.hex("#4A2A28") : Tex.KEEP);
        t.fill("jaw:top", p -> Ramp.hex("#3A1A1A"));
    }

    /** A ridge for each year, dark between them, and the front rubbed pale where it hits. */
    private static void horns(Tex t, Skin skin) {
        t.fill("horn_*", p -> {
            boolean groove = p.side() && p.down % 3 == 2;
            double worn = p.face == Face.FRONT ? 0.24 : 0;
            double tip = p.box.name.startsWith("horn_tip") || p.box.name.startsWith("horn_end") ? -0.12 : 0;
            return skin.horn.at(p.tone() + worn + tip - (groove ? 0.38 : 0) + (p.side() && p.down % 3 == 0 ? 0.12 : 0));
        });
    }
}
