package beasts;

import java.util.List;
import kit.Creature;
import kit.Tex;

/** A crystal off the back of the Thousandshard, in the colours of whoever it fell from. */
public final class StandingShard implements Creature {
    @Override public String id() { return "standing_shard"; }

    @Override public List<Look> looks() {
        return List.of(new Look("standing_shard", "standing_shard", "standing_shard_glow", 1), new Look("b", "standing_shard_b", "standing_shard_b_glow", 1),
            new Look("rare", "standing_shard_rare", "standing_shard_rare_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) { Thousandshard.crystals(t, Thousandshard.colours(look.name()), "*"); }
}
