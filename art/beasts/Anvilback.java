package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Tortoise with plates of metal, polished where the weather and other shells have rubbed them, and rusted where nothing has. The
 * first skin is iron, the second bronze with verdigris. A rare one has been in the fire: its glow file is what glimmers in it all
 * the time, and the file ending in {@code _hot} what flares up on top while it attacks.
 */
public final class Anvilback implements Creature {
    /**
     * What tells the two skins apart.
     *
     * @param metal the plates
     * @param worn  the same metal where it is rubbed bare: crown, plough and edges
     * @param rust  what has grown on it
     * @param hide  its skin
     * @param belly the soft side
     * @param burnt the plates of a rare one
     * @param ashen its skin
     * @param heat  the fire in it
     * @param eye   the light of the eyes, of an ordinary and of a rare one
     */
    private record Skin(Ramp metal, Ramp worn, Ramp rust, Ramp hide, Ramp belly, Ramp burnt, Ramp ashen, Ramp heat, String eye, String rareEye) { }

    private static final Skin IRON = new Skin(
        Ramp.of("#26292C", "#33383B", "#3E4347", "#4A5054", "#575E62", "#656D72", "#737C80", "#8E979B"),
        Ramp.of("#575E62", "#737C80", "#8E979B", "#A9B1B4", "#C3C9CB"),
        Ramp.blend(5, "#3E3A36", "#5C5650", "#7A736A"),
        Ramp.blend(6, "#4E3F28", "#86704A", "#B89C6C"),
        Ramp.of("#8F7445", "#B4945C", "#D0B077", "#E8C98F", "#F5DEB0"),
        Ramp.of("#0D0C0D", "#171517", "#222022", "#2F2C2D", "#403B3A", "#544D4A"),
        Ramp.of("#1B1716", "#2A2422", "#3A322E", "#4B413B", "#5E5249"),
        Ramp.of("#5E1A0C", "#A8330F", "#E8651A", "#FFA63A", "#FFE08A"),
        "#F2B84B", "#FFD070");

    private static final Skin BRONZE = new Skin(
        Ramp.of("#2A1D12", "#3C2A18", "#503820", "#674A2A", "#7E5C35", "#967042", "#AD8650", "#C9A46A"),
        Ramp.of("#7E5C35", "#A67C45", "#C79A58", "#E0BA78", "#F2D9A0"),
        Ramp.blend(5, "#3A2716", "#5C4226", "#7C5C37"),
        Ramp.blend(6, "#43301F", "#735639", "#A17E57"),
        Ramp.of("#7A6A55", "#9A876D", "#B8A588", "#D2C1A5", "#E8DCC6"),
        Ramp.blend(6, "#0C0908", "#1B1411", "#3A2B22"),
        Ramp.of("#17120F", "#241C17", "#332822", "#44362E", "#58473D"),
        Ramp.of("#7A3208", "#CF6A12", "#FFA42A", "#FFD868", "#FFF6CE"),
        "#E8D25A", "#FFF0B0");

    private static final Ramp HORN = Ramp.of("#2B2822", "#453F34", "#635A48", "#857A61");
    private static final Ramp WOOD = Ramp.of("#2E2015", "#453020", "#5E432C", "#795A3B");

    /** The boxes that only a rare one has. */
    static final List<String> RARE = List.of("spike_*", "point_*", "helm*", "hammer", "shaft", "wrap");

    @Override public String id() { return "anvilback"; }

    @Override public List<Look> looks() {
        return List.of(new Look("anvilback", "anvilback", "anvilback_glow", 1), new Look("rare", "anvilback_rare", "anvilback_rare_glow", 1),
            new Look("B", "anvilback_b", "anvilback_b_glow", 1), new Look("rare B", "anvilback_rare_b", "anvilback_rare_b_glow", 1),
            new Look("rare, hot", "anvilback_rare", "anvilback_rare_hot", 1), new Look("rare B, hot", "anvilback_rare_b", "anvilback_rare_b_hot", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().startsWith("rare") ? List.of() : RARE; }

    @Override public void paint(Tex t, Look look, int frame) {
        Skin skin = look.name().contains("B") ? BRONZE : IRON;
        t.fill("*", p -> p.box.plane() ? 0 : skin.hide.at(p.tone() + 0.1 * Pattern.scales(p.u, p.v, 3, 3)));
        shell(t, skin);
        rust(t, skin);
        t.fill("belly,belly_front", p -> skin.belly.at(p.tone() + 0.32 + (p.up < -0.5 ? 0.15 : 0) + 0.5 * (Pattern.plate(p.fx, p.fy, p.fw / 2, 8) - 0.45)));
        plough(t, skin.metal, skin.worn);
        head(t, skin);
        // Heavy scales in front of the legs, blunt claws below.
        t.fill("arm_l:front+left,fore_l:front+left,shank_l:left+back,haunch_l:left+back", p -> skin.hide.at(p.tone() + 0.1 + 0.2 * Pattern.scales(p.fx, p.fy, 4, 3)));
        t.fill("foot_l,heel_l", p -> skin.hide.at(p.tone() - 0.12 + 0.12 * Pattern.scales(p.u, p.v, 4, 2)));
        t.fill("claws_l,nails_l", p -> p.face != Face.LEFT && p.face != Face.RIGHT && p.fx % 2 == 1 ? 0 : HORN.at(p.up > 0.5 ? 0.9 : 0.6));
        if (look.name().startsWith("rare")) {
            forge(t, skin);
            fire(t, skin, look.name().endsWith("hot"));
        }
    }

    /** Black metal without any rust. */
    private static void forge(Tex t, Skin skin) {
        t.fill("arm_l,fore_l,foot_l,haunch_l,shank_l,heel_l,neck,nape,skull,brow,jaw,tail*", p -> skin.ashen.at(p.tone() + 0.05 + 0.25 * Pattern.scales(p.fx, p.fy, 4, 3)));
        t.fringe("wattle:left", skin.ashen, true, 0.5);
        t.fill("beak,hook", p -> HORN.at(p.tone() + 0.1));
        t.fill("rim,core", p -> skin.burnt.at(0.4 * p.tone()));
        t.fill("scute_*,skirt_*", p -> {
            int wide = p.fw > 13 ? p.fw / (p.fw > 14 ? 3 : 2) : p.fw;
            return skin.burnt.at(0.1 + 0.3 * p.tone() + 0.55 * Pattern.plate(p.fx, p.fy, wide, p.fh));
        });
        t.fill("spike_*,point_*,hammer", p -> skin.burnt.at(p.tone() + 0.15 + (p.side() && p.fy == 0 ? 0.3 : 0)));
        t.fill("shaft,wrap", p -> p.box.name.equals("wrap") ? skin.ashen.at(p.fy % 2 == 0 ? 0.9 : 0.3) : WOOD.at(p.tone() + 0.2));
        t.fill("belly,belly_front", p -> skin.ashen.at(p.tone() + 0.3 + 0.4 * (Pattern.plate(p.fx, p.fy, p.fw / 2, 8) - 0.45)));
        plough(t, skin.burnt, skin.burnt);
        // A smith's iron cap with a comb, its rivets worn bright.
        t.fill("helm*", p -> skin.metal.at(p.tone() - 0.1 + (p.box.name.equals("helm_rim") && p.side() ? 0.3 : 0) + (p.box.name.equals("helm_crest") && p.fy == 0 ? 0.25 : 0)));
        t.fill("helm:left+right,helm:front", p -> p.fy == 1 && p.fx % 3 == 1 ? skin.metal.at(1) : Tex.KEEP);
    }

    /** The fire inside that shows between the plates, on the worn crown and in its eyes: a glimmer, or all of it at full heat. */
    private static void fire(Tex t, Skin skin, boolean isHot) {
        // Hottest where the metal is thinnest or has just been struck.
        t.fill("*", p -> heat(p, false) > 0 ? skin.heat.at(heat(p, false) - 0.15) : Tex.KEEP);
        t.light("*", p -> heat(p, isHot) > 0 ? skin.heat.at(heat(p, isHot) + (isHot ? 0.1 : -0.35)) : 0);
        String eye = isHot ? "#00000000" : skin.rareEye;
        t.pens("k", "#120E0C", "e", isHot ? skin.rareEye : eye + "/" + eye, "n", "#0A0808");
        t.flanks("skull", 0, 1, "kkk", "eek", "kk");
        t.stamp("skull", Face.FRONT, 0, 1, "k......k", "e......e", "k......k");
        t.stamp("beak", Face.FRONT, 0, 1, ".n.n.");
    }

    /** How hot the shell is here, 0 for cold. At full heat the cracks are wider and more of the crown is alight. */
    private static double heat(Tex.Px p, boolean isHot) {
        String box = p.box.name;
        if (box.equals("crown") && p.up > 0.5) {
            // Round the hammer the crown still glows as if it lay on the forge.
            double far = Math.hypot(p.x - 2.5, p.z - 4) / (isHot ? 14 : 9);
            return Pattern.patches(p.x, 0, p.z, 2.4, 41) + (isHot ? 0.6 : 0.25) > far ? 0.95 - 0.75 * far : 0;
        }
        if (box.equals("hammer")) return isHot && p.fy > 1 ? 0.45 : 0;
        if (box.startsWith("scute") || box.startsWith("belly")) {
            // Cracks, thin and broken.
            double crack = Math.abs(Pattern.field(p.x / 4.5, p.y / 4.5, p.z / 4.5, 52) - 0.5);
            return crack < 0.03 ? 0.75 : isHot && crack < 0.075 ? 0.5 : crack < 0.045 ? 0.35 : 0;
        }
        if (box.equals("rim") || box.equals("core")) return Pattern.patches(p.x, p.y, p.z, 2.5, 17) > (isHot ? 0.35 : 0.5) ? 0.4 : 0;
        if (box.startsWith("point")) {
            // At rest only their ends still glimmer.
            boolean isEnd = box.startsWith("point_1") ? p.x > 14.5 : p.z < -13;
            return isHot ? 0.55 + 0.3 * Pattern.hash(p.u, p.v, 5) : isEnd ? 0.6 + 0.2 * Pattern.hash(p.u, p.v, 5) : 0;
        }
        return isHot && box.startsWith("spike") ? 0.3 : 0;
    }

    /** Scutes with growth rings, bright metal on the crown and horn. */
    private static void shell(Tex t, Skin skin) {
        t.fill("rim,core", p -> skin.metal.at(0.1 + 0.3 * p.tone()));
        t.fill("scute_*,skirt_*", p -> {
            // The two wide pieces at the front and back are drawn as several plates side by side.
            int wide = p.fw > 13 ? p.fw / (p.fw > 14 ? 3 : 2) : p.fw;
            // Bright scratches, slanting, from others of its kind.
            boolean scratched = Pattern.field((p.fx - p.fy) / 1.2, (p.fx + p.fy) / 9.0, p.z / 9, 63) > 0.74;
            return scratched ? skin.worn.at(0.25 + 0.3 * p.tone())
                : skin.metal.at(0.14 + 0.3 * p.tone() + 0.6 * Pattern.plate(p.fx, p.fy, wide, p.fh) + 0.1 * Pattern.hash((int) (p.x + 40) / 6, (int) (p.z + 40) / 9, 7));
        });
        t.fill("crown,horn*", p -> {
            if (p.up > 0.5) {
                boolean edge = p.box.name.equals("crown") && (p.fx == 0 || p.fx == p.fw - 1 || p.fy == p.fh - 1);
                return skin.worn.at(edge ? 0.95 : 0.55 + 0.17 * Pattern.patches(p.x, 0, p.z, 3.2, 21));
            }
            return p.fy == 0 && p.side() ? skin.worn.at(0.55) : skin.metal.at(0.25 + 0.4 * p.tone() + 0.1 * Pattern.patches(p.x, p.y * 2, p.z, 3, 22));
        });
    }

    /** The plough, dark where it leaves the shell and ground bright at its edge. */
    private static void plough(Tex t, Ramp metal, Ramp edge) {
        t.fill("plough,share", p -> metal.at(p.tone() + 0.05 + 0.1 * Pattern.patches(p.x, p.y, p.z, 2.5, 33)));
        t.fill("share", p -> p.face == Face.FRONT ? edge.at(p.fy == p.fh - 1 ? 0.95 : 0.4 + 0.2 * Pattern.hash(p.fx, 0, 8)) : p.back < 2 + 1.6 * Pattern.hash(p.fx, p.fy, 14) ? edge.at(p.tone() + 0.25) : Tex.KEEP);
    }

    /** Rust sits in the corners of the plates and runs down from their upper edge, but never on the crown. */
    private static void rust(Tex t, Skin skin) {
        t.fill("scute_*,skirt_*,rim", p -> {
            double grown = Pattern.field(p.x / 6.5, p.y / 9, p.z / 6.5, 31) + 0.02 - 0.02 * p.fy;
            // Drips, one or two pixels wide.
            boolean drips = Pattern.hash(p.fx, 0, 19) > 0.72 && grown > 0.5 && p.side();
            return p.up < -0.5 || grown < 0.6 && !drips ? Tex.KEEP : skin.rust.at(drips && grown < 0.6 ? 0.3 : 0.25 + 0.4 * p.tone() + 0.25 * Pattern.patches(p.x, p.y, p.z, 1.6, 23));
        });
    }

    /** Eyes under a heavy brow, and a horny beak with a hook. */
    private static void head(Tex t, Skin skin) {
        t.fill("neck,nape", p -> skin.hide.at(p.tone() - 0.1 + (p.face == Face.FRONT || p.back % 2 == 0 ? -0.12 : 0.1)));
        t.fringe("wattle:left", skin.hide, true, 0.5);
        t.fill("brow", p -> skin.hide.at(p.tone() + 0.18 + 0.25 * Pattern.scales(p.fx, p.fy, 3, 3)));
        t.fill("beak,hook", p -> HORN.at(p.tone() + (p.y > 9 ? 0.45 : 0.2) - (p.side() && p.fy == p.fh - 1 ? 0.3 : 0)));
        t.fill("jaw", p -> p.side() && p.fy == 0 ? Ramp.hex("#1D1A14") : skin.hide.at(p.tone() - 0.02));
        t.pens("k", "#17140F", "e", skin.eye + "/" + skin.eye, "n", "#12100C");
        t.flanks("skull", 0, 1, "kkkk", "ekk", "kk");
        t.stamp("skull", Face.FRONT, 0, 1, "kk....kk", "e......e", "k......k");
        t.stamp("beak", Face.FRONT, 0, 1, ".n.n.");
        // An old cut across the brow.
        t.pens("s", "#B3A084");
        t.stamp("brow", Face.TOP, 5, 1, "..s", ".s.", ".s.", "s..");
    }
}
