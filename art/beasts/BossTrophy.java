package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;
/** The trophy of a super rare spell boss: polished blackstone and gold, and the small scenes round the beasts. */
public final class BossTrophy implements Creature {
    private static final Ramp STONE = Ramp.of("#08080C", "#121218", "#1C1D26", "#292A36", "#3A3C4A", "#525566");
    private static final Ramp GOLD = Ramp.of("#5E3A0E", "#8E5F18", "#C28F2A", "#E9BF4A", "#FBE58C", "#FFFAD6");
    private static final Ramp CLOUD = Ramp.of("#1B2030", "#2A3146", "#3E4863", "#5B6787", "#8390AF");
    private static final Ramp STEEL = Ramp.of("#6E4A12", "#B0812A", "#E9BF4A", "#FFE88E", "#FFFFFF");
    private static final Ramp WHITE = Ramp.of("#8F8A88", "#B4AEAB", "#CCC7C3", "#DFDBD7", "#ECE9E5", "#F6F4F1");

    @Override public String id() { return "boss_trophy"; }
    @Override public List<Look> looks() { return List.of(new Look("boss_trophy", "boss_trophy", "boss_trophy_glow", 1)); }
    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> STONE.at(p.tone() * 0.8 + 0.1 + 0.14 * Pattern.patches(p.x, p.y, p.z, 3, 4)));
        t.fill("foot,cap", p -> p.up < 0.5 && p.fy == 1 ? GOLD.at(0.35 + 0.4 * p.tone() + (p.fx % 3 == 0 ? 0.25 : 0)) : p.up > 0.5 && (p.fx == 1 || p.fy == 1 || p.fx == p.fw - 2 || p.fy == p.fh - 2) ? GOLD.at(0.7) : Tex.KEEP);
        t.fill("corner_*", p -> GOLD.at(0.2 + 0.6 * p.tone() + (p.fx == 1 ? 0.15 : 0) - (p.fy % 4 == 3 ? 0.3 : 0)));
        // The game writes on it who won, and on which day.
        t.fill("plaque", p -> p.face != Face.FRONT ? GOLD.at(0.4) : p.fx == 0 || p.fy == 0 || p.fx == p.fw - 1 || p.fy == p.fh - 1 ? GOLD.at(0.55) : 0xFF16121A);
        t.fill("cloud_*", p -> CLOUD.at(0.15 + 0.7 * p.tone() + (p.up > 0.5 ? 0.15 : 0) + 0.25 * Pattern.patches(p.x, p.y, p.z, 4, 7)));
        t.fill("bolt,rain_*", p -> 0);
        t.light("bolt:left+right", p -> {
            int f = p.box.name.equals("bolt") ? p.back : 0;
            int[] way = {5, 5, 6, 7, 7, 6, 5, 4, 3, 3, 4, 5, 6, 7, 8, 8, 7, 6, 5, 4, 4, 3, 2, 2, 3, 4, 5, 5, 4, 3, 3, 4, 5, 5, 5, 5};
            int off = Math.abs(f - way[p.fy]);
            return off == 0 ? 0xFFFFFFFF : off == 1 ? 0xFFFFE88E : 0;
        });
        t.fill("rain_*", p -> (p.fx * 7 + (p.box.name.equals("rain_a") ? 0 : 3)) % 5 == 0 && (p.fy + p.fx * 5) % 9 < 3 ? 0xFF8FA6CC : 0);
        t.fill("blade_*", p -> STEEL.at(0.45 + 0.5 * p.tone() + (p.fx == 1 ? -0.2 : 0.1)));
        t.fill("guard_*,knob_*", p -> GOLD.at(0.3 + 0.5 * p.tone()));
        t.fill("grip_*", p -> 0xFF15131A);
        crystalsAndFire(t);
        mothsAndMoss(t);
    }

    private static void crystalsAndFire(Tex t) {
        t.fill("shard*", p -> GOLD.at(p.fx == 0 ? 1 : 0.3 + 0.45 * p.tone() + (p.fy % 5 == 4 ? 0.2 : 0)));
        t.light("shardtip_*", p -> GOLD.at(0.95));
        // Two flames in one another, the inner one pale.
        t.fill("fire_*", p -> 0);
        t.light("fire_*", p -> {
            int w = Math.max(p.box.w, p.box.d), h = p.box.h;
            int across = p.fx;
            double up = (h - 1 - p.fy) / (double) h, half = (w / 2.0) * (1 - up * up) - 0.7 * Pattern.hash(across, p.fy, p.box.w + h);
            double off = Math.abs(across + 0.5 - w / 2.0 + 0.8 * Math.sin(p.fy * 1.3 + h));
            return off > half ? 0 : off < half - 1.4 ? 0xFFFFFDF2 : off < half - 0.7 ? 0xFFFFE28A : 0xFFF0AE2C;
        });
        t.fill("chain", p -> p.fy % 4 == 3 ? (p.fx == 1 ? STONE.at(1) : 0) : p.fy % 4 == 1 && p.fx == 1 ? 0 : STONE.at(0.75 + 0.2 * (p.fx == 0 ? 1 : 0)));
        t.fill("chain_top,chain_end", p -> STONE.at(0.5 + 0.5 * p.tone()));
    }

    private static void mothsAndMoss(Tex t) {
        t.fill("moth_*", p -> 0xFFECE9E5);
        t.fill("mothwing_l_*", p -> 0);
        t.light("mothwing_l_*:top+bottom", p -> {
            int out = p.fx, along = p.fy;
            return out + (along > 2 ? 2 * (along - 2) : 2 - along) > 4 ? 0 : out == 1 && along == 1 ? 0xFFF0AE2C : out == 3 ? 0xFFFFE28A : 0xFFFFFDF2;
        });
        t.fill("moss_*", p -> GOLD.at(0.25 + 0.35 * p.tone() + 0.25 * Pattern.scales(p.u, p.v, 3, 2)));
        t.fill("hang_*", p -> p.fy > 1 + 4.5 * Pattern.hash(p.fx / 2, 3, 5) ? 0 : GOLD.at(0.6 - 0.09 * p.fy + (p.fx % 2 == 0 ? 0.15 : 0)));
        t.fill("stone_*", p -> WHITE.at(0.25 + 0.5 * p.tone() + 0.25 * Pattern.patches(p.x, p.y, p.z, 3, 9)));
        t.fill("book_*", p -> p.up == 0 && p.fx % 5 != 0 && p.fy == 1 ? 0xFFF6F4F1 : p.box.name.equals("book_0") ? GOLD.at(0.3 + 0.4 * p.tone()) : STONE.at(0.4 + 0.5 * p.tone()));
    }
}
