package beasts;

import java.util.List;
import kit.Creature;
import kit.Tex;

/** The newt's tail on its own, after it was struck off or thrown. */
public final class NewtTail implements Creature {
    @Override public String id() { return "newt_tail"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "newt_tail", "newt_tail_glow", 1), new Look("b", "newt_tail_b", "newt_tail_b_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        Newt.tail(t, look.name().equals("b") ? Newt.MARBLED : Newt.CRESTED, Newt.Mood.USUAL, "");
    }
}
