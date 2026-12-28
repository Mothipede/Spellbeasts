package beasts;

import java.util.List;
import kit.Creature;
import kit.Tex;

/** The Riptail's stone on its own, while it skips over the water and lies there to be taken. */
public final class RiptailStone implements Creature {
    @Override public String id() { return "riptail_stone"; }

    @Override public List<Look> looks() { return List.of(new Look("stone", "riptail_stone", null, 1)); }

    @Override public void paint(Tex t, Look look, int frame) { t.fill("*", p -> Stone.colour(p, 0)); }
}
