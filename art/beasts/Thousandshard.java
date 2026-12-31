package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Plates like deepslate with a bright edge, and crystals that have grown through them and light up towards their tips. */
public final class Thousandshard implements Creature {
    /**
     * The colours of one skin.
     *
     * @param light of the crystals, in the dark
     * @param eyes  and what drips from its fangs
     */
    record Colours(Ramp plate, Ramp flesh, Ramp leg, Ramp crystal, Ramp light, Ramp eyes) { }

    static final Colours AMETHYST = new Colours(Ramp.of("#0D0D14", "#171722", "#232433", "#313347", "#42465E", "#5A6079", "#7C849C"),
        Ramp.of("#2A1420", "#47202F", "#6B3040", "#944A52"), Ramp.of("#3A1826", "#62283A", "#8E3E4A", "#B9625C", "#DB9078"),
        Ramp.of("#2B1B6B", "#4A2FA8", "#7A4FE0", "#A77BFF", "#CFB2FF", "#F3E9FF"), Ramp.of("#1C1050", "#3A2390", "#6A45D8", "#A078FF", "#D8C2FF"),
        Ramp.of("#0B3A44", "#12707A", "#1FB5B4", "#6EF0DC", "#E0FFF6"));
    /** From where the lava runs: tuff, black legs, and crystals that are green like glow lichen at the bottom of a pool. */
    static final Colours PRASE = new Colours(Ramp.of("#131512", "#1F231E", "#2D332B", "#3E463B", "#535D4E", "#6D7866", "#929C87"),
        Ramp.of("#231A12", "#3E2D1C", "#5E4529", "#80623A"), Ramp.of("#14110F", "#26201C", "#3B322B", "#54483D", "#716353"),
        Ramp.of("#06403C", "#0B6A5C", "#17A07E", "#46D3A0", "#98F2C8", "#E8FFF2"), Ramp.of("#042E2A", "#085A4C", "#14997A", "#4BDDAA", "#B8FFE0"),
        Ramp.of("#5A1E06", "#A84310", "#F07A1E", "#FFB84E", "#FFF1C2"));
    /** White, with black legs and fangs, and crystals of gold. */
    static final Colours GOLD = new Colours(Ramp.of("#9E9A9C", "#BDB8B7", "#D4D0CD", "#E6E3DF", "#F3F1ED", "#FBFAF7", "#FFFFFF"),
        Ramp.of("#16121A", "#241F29", "#37303D", "#4C4453"), Ramp.of("#0C0B10", "#1A181F", "#2A2731", "#3D3946", "#565060"),
        Ramp.of("#7A4300", "#B87008", "#E8A320", "#FFD25E", "#FFEBA8", "#FFFDF2"), Ramp.of("#5A3000", "#8A5208", "#D08A14", "#FFC83E", "#FFF0B8"),
        Ramp.of("#7A4300", "#B87008", "#F0AE2C", "#FFE28A", "#FFFDF2"));

    /** Set at the start of each painting. */
    private Colours c;

    static Colours colours(String look) { return look.equals("b") ? PRASE : look.equals("rare") ? GOLD : AMETHYST; }

    @Override public String id() { return "thousandshard"; }

    @Override public List<Look> looks() {
        return List.of(new Look("thousandshard", "thousandshard", "thousandshard_glow", 1), new Look("b", "thousandshard_b", "thousandshard_b_glow", 1),
            new Look("rare", "thousandshard_rare", "thousandshard_rare_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        c = colours(look.name());
        t.fill("*", p -> c.plate.at(p.tone() + 0.12 * Pattern.patches(p.x, p.y, p.z, 4, 5)));
        t.fill("plate_*,head,brow", p -> c.plate.at((p.up > 0.5 ? 0.42 + 0.3 * p.back / p.fh : 0.2 + 0.3 * p.tone()) + 0.14 * Pattern.patches(p.x, p.y, p.z, 4, 5)));
        t.fill("rim_*", p -> c.plate.at(0.55 + 0.25 * p.tone() + (p.up > 0.5 && p.fy == p.fh - 1 ? 0.3 : 0) + 0.1 * Pattern.patches(p.x, p.y, p.z, 3, 6)));
        t.fill("under_*,mouth", p -> c.flesh.at(p.tone() + (p.back % 3 == 0 ? -0.2 : 0.1)));
        t.fill("leg_l_*,fang_l,fang_mid_l", p -> c.leg.at(p.tone() + 0.1 - (p.fx % 5 == 0 ? 0.25 : 0)));
        t.fill("shin_l_*,stinger_*,antenna_*", p -> c.leg.at(0.25 + p.tone() * 0.5));
        t.fill("claw_l_*", p -> c.leg.at(0));
        t.fill("fang_tip_l", p -> c.leg.at(p.back < 4 ? 0 : 0.2));
        t.light("fang_tip_l", p -> p.back < 3 ? c.eyes.at(0.55) : 0);
        crystals(t, c, "crystal_*,horncrystal_*,hood_l_*");
        // Veins of the same light between the plates.
        t.light("plate_*:left+right+top", p -> p.back <= 1 && Pattern.hash(p.fx / 2, p.fy / 2, 9) > 0.35 ? c.light.at(0.35) : 0);
        t.fill("eye_l", p -> c.eyes.at(0.6));
        t.light("eye_l", p -> c.eyes.at(p.fx == 1 && p.fy == 0 ? 1 : 0.62));
        String light = String.format("#%06X", c.eyes.at(0.8) & 0xFFFFFF), dim = String.format("#%06X", c.eyes.at(0.5) & 0xFFFFFF);
        t.pens("t", light + "/" + light, "o", dim + "/" + dim, "k", "#0D0D14");
        t.stamp("head", Face.FRONT, 0, 1, "kkkkkkkkkkkkkkkk", "ktt.k......k.ttk", "kotk.to..ot.ktok", ".kk..kk..kk..kk.");
    }

    /** Facets, each side with a tone of its own. The upper pieces, whose names end in b and c, shine brighter. */
    static void crystals(Tex t, Colours c, String boxes) {
        t.fill(boxes, p -> {
            double side = p.up > 0.5 ? 0.9 : p.face == Face.LEFT ? 0.75 : p.face == Face.FRONT ? 0.5 : p.face == Face.BACK ? 0.35 : 0.22;
            return c.crystal.at(side + (p.fx == 0 ? 0.18 : 0) - 0.02 * p.fy + (Math.floorMod(p.fx * 2 + p.fy, 7) == 0 ? 0.12 : 0));
        });
        t.light(boxes, p -> {
            if (p.up < -0.5) return 0;
            boolean edge = p.fx == 0 || p.fx == p.fw - 1;
            return p.box.name.endsWith("_a") || p.box.name.contains("_a_") ? edge ? 0 : c.light.at(0.15 + 0.5 * p.fy / Math.max(1, p.fh))
                : p.box.name.endsWith("_c") ? c.light.at(0.95) : c.light.at(edge ? 0.35 : 0.62);
        });
    }
}
