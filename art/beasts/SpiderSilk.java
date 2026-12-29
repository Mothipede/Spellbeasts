package beasts;

import java.util.List;
import kit.Creature;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Silk: pale strands, nearly white, drawn a little brighter than the cave around them so that nobody steps into a web unseen. */
public final class SpiderSilk implements Creature {
    private static final Ramp SILK = Ramp.of("#8E9A94", "#B4BFB6", "#D3DBD0", "#EDF2E6");
    /** Threads that run out from the middle. */
    private static final int SPOKES = 12;

    @Override public String id() { return "spider_silk"; }

    @Override public List<Look> looks() { return List.of(new Look("silk", "spider_silk", null, 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        // Wound round and round.
        t.fill("strand,knot,wrap,clump_*", p -> SILK.at(p.tone() + ((p.fx + p.fy) % 3 == 0 ? -0.25 : 0.15)));
        t.fill("web:top", p -> thread(p) ? SILK.at(0.55 + 0.45 * Pattern.hash(p.fx / 3, p.fy / 3, 4)) : 0);
    }

    /** Spokes, and rings that sag between them. Some pieces are torn out, more of them towards the edge. */
    private static boolean thread(Tex.Px p) {
        double out = Math.hypot(p.x, p.z), turn = Math.atan2(p.z, p.x) / (2 * Math.PI) * SPOKES;
        double toSpoke = Math.abs(turn - Math.round(turn)), side = toSpoke * out * 2 * Math.PI / SPOKES;
        int spoke = Math.floorMod((int) Math.round(turn), SPOKES);
        if (side < 0.75) return out < 18 + 6 * Pattern.hash(spoke, 1, 2);
        double ring = (out + 3 * toSpoke) / 4.4;
        int piece = Math.floorMod((int) Math.floor(turn), SPOKES);
        return out < 21 && ring % 1 < 0.27 && Pattern.hash(piece, (int) ring, 8) > out / 45;
    }
}
