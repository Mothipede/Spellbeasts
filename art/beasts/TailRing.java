package beasts;

import java.util.List;
import kit.Creature;
import kit.Ramp;
import kit.Tex;

/** The Switchtail's ring on the ground: banded like its tail, dull while it closes, and shining in the light of the tip once it catches. */
public final class TailRing implements Creature {
    private static final Ramp DULL = Ramp.of("#2C2438", "#43375A", "#5F4F7C", "#776696");
    private static final Ramp PALE = Ramp.of("#8D819F", "#B1A5C6", "#D9CFE8");
    private static final Ramp LIGHT = Ramp.of("#6A34A0", "#A65FD6", "#CB94F2", "#EBD2FF");

    private static final int GLIMMER = Ramp.hex("#4A2A70");

    @Override public String id() { return "tail_ring"; }

    @Override public List<Look> looks() { return List.of(new Look("dull", "tail_ring", "tail_ring_glow", 1), new Look("lit", "tail_ring", "tail_ring_lit_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> isPale(p) ? PALE.at(p.tone()) : DULL.at(p.tone()));
        if (look.name().equals("lit")) {
            t.light("*", p -> LIGHT.at(isPale(p) ? 0.95 : 0.35));
        } else {
            // Just enough to be seen in the dark: it is the warning.
            t.light("*", p -> isPale(p) ? GLIMMER : 0);
        }
    }

    /** Bands of four pixels across the ring. The pieces share one texture, so they go on from one to the next. */
    private static boolean isPale(Tex.Px p) {
        return Math.floorMod((int) Math.floor(p.x), 8) < 4;
    }
}
