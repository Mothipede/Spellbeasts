package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Black horse with a bare bone nose. Mane, tail and fetlocks are soul fire and exist only in the glow layer, so they go out when it dies.
 * They are low while it walks about. Before an attack they flare up, white at the root, and the same fire shows between its ribs.
 * A rare one burns all the time, along its croup too, and still wears a saddle.
 *
 * <p>The second skin is a horse of soul sand: brown, with the hollows of that sand in its flanks, and the bluer fire that burns on it.
 */
public final class Gravemare implements Creature {
    /** The colours of one of the two skins. */
    private record Skin(Ramp hide, Ramp hollow, Ramp hoof, Ramp bone, Ramp fire, Ramp leather) { }

    private static final Skin BLACK = new Skin(
        Ramp.blend(6, "#1D1D22", "#383A42", "#5C5F6A"), Ramp.of("#111114", "#1B1B1F"), Ramp.of("#121214", "#1E1E22", "#2E2F35"),
        Ramp.of("#5E5A50", "#8D8875", "#B9B4A2", "#D6D2C2"), Ramp.of("#1B6F78", "#2FA3A6", "#52D6D0", "#A6F5EC", "#E9FFFB"),
        Ramp.of("#24160F", "#3B2418", "#573723", "#744D32"));
    private static final Skin SAND = new Skin(
        Ramp.blend(6, "#2C211B", "#524136", "#7C6858"), Ramp.of("#1A120F", "#2A1F1A"), Ramp.of("#17110E", "#241B17", "#352923"),
        Ramp.of("#6B5D4C", "#9A8A70", "#C6B698", "#E2D6BC"), Ramp.of("#175C94", "#1F8FC4", "#3FC4E8", "#9BEBFA", "#EAFDFF"),
        Ramp.of("#1C1A1C", "#2E2A2C", "#443D3E", "#5C5252"));
    private static final Ramp IRON = Ramp.of("#3E3A3A", "#5E5A5A", "#85817E", "#A8A49E");

    /** Everything that only a rare one carries. */
    private static final List<String> RARE = List.of("saddle", "pommel", "cantle", "girth", "flap_*", "strap_*", "iron_*", "croup_fire*", "burning_*");

    @Override public String id() { return "gravemare"; }

    /** Each skin of the ordinary and of the rare one, first at rest and then with its fire up. */
    @Override public List<Look> looks() {
        List<Look> looks = new ArrayList<>();
        for (String skin : new String[] {"", "_rare", "_b", "_rare_b"}) {
            String name = skin.isEmpty() ? "usual" : skin.substring(1);
            looks.add(new Look(name, "gravemare" + skin, "gravemare" + skin + "_glow", 4));
            looks.add(new Look(name + "_flare", "gravemare" + skin, "gravemare" + skin + "_flare_glow", 4));
        }
        return looks;
    }

    @Override public List<String> hidden(Look look) { return look.name().startsWith("rare") ? List.of() : RARE; }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean sand = look.base().endsWith("_b"), rare = look.name().startsWith("rare"), flares = look.name().endsWith("_flare");
        Skin skin = sand ? SAND : BLACK;
        if (rare) skin = new Skin(sand ? Ramp.blend(6, "#0E0906", "#1E1510", "#3A2B22") : Ramp.blend(6, "#060608", "#101014", "#24252C"), skin.hollow, skin.hoof, skin.bone, skin.fire, skin.leather);
        hide(t, skin);
        
        skull(t, skin);
        fire(t, skin.fire, frame, flares || rare);
        croup(t, skin.fire, frame, flares || rare);
        tack(t, skin);
        if (rare || flares) burn(t, skin.fire, frame, rare ? 1 : 0.75);
    }

    /** Short tight hide: broad planes of light, ribs standing out, darker legs and dull hooves. */
    private static void hide(Tex t, Skin s) {
        t.fill("*", p -> p.box.plane() ? 0 : s.hide.at(p.tone() + 0.1 + 0.012 * (p.y - 14) + 0.08 * Pattern.coat(p, 0.3, 7)));
        // Each rib is a lit edge with a hollow behind it; they lean back and fade out towards the spine.
        t.fill("ribs:left+right", p -> {
            int lean = Math.floorMod(p.back - p.fy / 3, 3);
            return p.fy == 0 || p.fy == 6 ? Tex.KEEP : lean == 0 ? s.hide.at(0.95 - 0.06 * p.fy) : lean == 1 ? s.hide.at(0.05) : Tex.KEEP;
        });
        t.fill("chest:left+right", p -> p.back + p.fy / 3 == 6 && p.fy > 1 && p.fy < 8 ? s.hide.at(0.1) : Tex.KEEP);
        t.fill("hoof_l,hoof_back_l", p -> p.side() && p.fy == 0 ? s.bone.at(0.1) : s.hoof.at(p.tone()));
    }

    /** The dents that soul sand is full of, each two pixels wide with a lit lower edge. Fewer towards the legs. */
    private static void hollows(Tex t, Skin s) {
        t.fill("chest,rump,neck,thigh_l,arm_l,withers,croup,skull", p -> {
            int col = Math.floorDiv(p.u, 5), row = Math.floorDiv(p.v + (col & 1) * 2, 4), x = Math.floorMod(p.u, 5), y = Math.floorMod(p.v + (col & 1) * 2, 4);
            if (Pattern.hash(col, row, 41) > 0.42 || x > 1 && Pattern.hash(col, row, 5) > 0.5 || x > 2 || y > 1) return Tex.KEEP;
            return y == 0 ? s.hollow.at(0.2) : x == 0 ? s.hollow.at(0.9) : s.hide.at(0.85);
        });
    }

    /** The hide ends in a torn line in front of the eyes. Ahead of it there is bone, with a deep nostril and a horse's flat teeth. */
    private static void skull(Tex t, Skin s) {
        t.fill("snout,nose_ridge,jaw,cheekbone", p -> s.bone.at(p.tone() + 0.16 + 0.08 * Pattern.patches(p.x, p.y, p.z, 3, 4)));
        t.fill("skull:left+right", p -> p.back < (p.fy % 2 == 0 ? 1 : 2) && p.fy > 0 ? s.bone.at(p.tone() + 0.1) : Tex.KEEP);
        t.pens("k", "#141417", "d", "#5E5A50", "b", "#8D8875", "t", "#D6D2C2");
        t.flanks("skull", 0, 0, "", "", "..kk", "..kk");
        t.flanks("snout", 0, 0, ".kk", ".k", "", "tdtdt");
        t.stamp("snout", Face.FRONT, 0, 0, "k..k", "k..k", "....", "tddt");
        t.fill("ear_l:front", p -> p.fy > 0 ? s.hide.at(0) : Tex.KEEP);
        t.fill("eye_l", p -> Ramp.hex("#141417"));
        t.light("eye_l", p -> s.fire.at(0.62));
    }

    /** Hair of fire: locks that leave the crest and stream back, four moments of the same flow. Short at rest, and all there is in a flare. */
    private static void fire(Tex t, Ramp ramp, int frame, boolean flares) {
        t.light("mane_a:left,mane_b:left,mane_c:left,fan_a_l:left,fan_b_l:left,tail_fire:left,tail_fire_l:left,forelock:left", p -> {
            double full = flares ? 1 : p.box.name.startsWith("tail") ? 0.7 : p.box.name.equals("forelock") ? 0.75 : 0.45;
            double length = p.fw * full * (0.62 + 0.38 * Pattern.hash(p.fy / 3, frame, p.box.name.length()));
            int across = Math.floorMod(p.fy + (p.back + frame) / 4, 3);
            double end = length - (across == 1 ? 0 : across == 0 ? length * 0.3 : length * 0.5);
            return p.back >= end ? 0 : ramp.at((flares ? 1.02 : 0.88) * (1 - p.back / length) + (across == 1 ? 0.12 : 0));
        });
        t.light("fetlock_l:left", p -> tongues(p, ramp, frame, flares));
    }

    /** What only a rare one has: flames that stand up from its croup, and more of them behind its hooves. */
    private static void croup(Tex t, Ramp ramp, int frame, boolean flares) {
        t.light("croup_fire:left,croup_fire_l:left,burning_l:left", p -> tongues(p, ramp, frame, flares));
    }

    /** Fire that burns upwards in tongues two pixels wide, lower towards the back. At a hoof it is blown back and off the ground. */
    private static int tongues(Tex.Px p, Ramp ramp, int frame, boolean flares) {
        // At rest it fills half of the sheet.
        double part = flares ? 1 : 0.5, along = (p.back + 0.5) / p.fw / part;
        boolean isAtHoof = !p.box.name.startsWith("croup");
        if (isAtHoof && along > 1) return 0;
        double height = p.fh * part * (0.55 + 0.45 * Pattern.hash(p.back / 2, frame, p.box.name.length())) * (isAtHoof ? 1.1 - 0.35 * along : 1 - 0.3 * part * along);
        height -= p.back % 2 == 0 ? 0 : height * 0.3;
        double low = isAtHoof ? p.fh * part * 0.62 * along * along : 0;
        int up = p.fh - 1 - p.fy;
        return up >= height || up < Math.floor(low) ? 0 : ramp.at((flares ? 1.05 : 0.92) * (1 - up / height) * (isAtHoof ? 1 - 0.3 * along : 1) + 0.1);
    }

    /** Old leather and iron. */
    private static void tack(Tex t, Skin s) {
        t.fill("saddle,pommel,cantle,girth,flap_l,strap_l", p -> s.leather.at(p.tone() + 0.1 + 0.25 * (Pattern.hash(p.u, p.v, 17) - 0.5)));
        t.fill("saddle:top", p -> p.fy == 0 || p.fy == p.fh - 1 ? s.leather.at(0.95) : Tex.KEEP);
        t.fill("iron_l", p -> IRON.at(p.tone() + 0.1));
        t.fill("iron_l:left+right", p -> p.fx == 1 && p.fy == 0 ? Ramp.hex("#141417") : Tex.KEEP);
    }

    /** The fire inside it: it flickers in every hollow between the ribs and in its nostrils. */
    private static void burn(Tex t, Ramp ramp, int frame, double heat) {
        t.light("ribs:left+right", p -> Math.floorMod(p.back - p.fy / 3, 3) == 1 && p.fy > 0 && p.fy < 6
            ? ramp.at(heat * (0.35 + 0.1 * p.fy) + 0.25 * Pattern.hash(p.back, p.fy, frame)) : 0);
        t.light("chest:left+right", p -> p.back + p.fy / 3 == 6 && p.fy > 1 && p.fy < 8 ? ramp.at(heat * 0.6 + 0.3 * Pattern.hash(p.back, p.fy, frame)) : 0);
        t.light("snout:left+right", p -> p.back >= 1 && p.back <= 2 && p.fy == 0 || p.back == 1 && p.fy == 1 ? ramp.at(heat * 0.7) : 0);
        t.light("snout:front", p -> (p.fx == 0 || p.fx == 3) && p.fy < 2 ? ramp.at(heat * 0.7) : 0);
    }
}
