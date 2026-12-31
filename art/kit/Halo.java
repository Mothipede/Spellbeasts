package kit;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/**
 * The halo of a super rare spell boss: a thin golden ring over its head or behind it, and pieces that stand out from it like rays.
 * One line in a model file makes all of it: {@code halo <part> <kind> <pieces> <x y z of its middle> <tilt> <radius>}. The game shows it on
 * a rare beast only, because its part is called rare_1, and turns the part halo.
 */
final class Halo {
    static final String BOXES = "halo_";
    /** The ring has so many sides. */
    private static final int SIDES = 12;

    /** One box of a piece: where it begins, sideways and outwards, how far it is turned to the side, and its size. */
    private record Bit(String kind, double side, double lift, double from, double turn, int w, int h, int d) {
        private Bit(String kind, double lift, double from, int w, int h, int d) { this(kind, 0, lift, from, 0, w, h, d); }
    }

    private static List<Bit> bits(String kind) {
        return switch (kind) {
            case "sword" -> List.of(new Bit("knob", 0, 1, 2, 2, 1), new Bit("grip", 0, 2, 1, 1, 2), new Bit("guard", 0, 4, 4, 2, 1),
                new Bit("blade", 0, 5, 2, 1, 5), new Bit("tip", 0, 10, 1, 1, 2));
            // The way everybody draws lightning: out, back across, and out again to a point.
            case "bolt" -> List.of(new Bit("bolt", -1.5, 0, 1, -34, 2, 1, 5), new Bit("bend", 1.6, 0.1, 4.6, 62, 1, 1, 4), new Bit("bolt", -1.6, 0.2, 5.8, -30, 1, 1, 5),
                new Bit("tip", 0.6, 0.3, 9.6, -12, 1, 1, 3));
            // One long crystal, and a shorter one that grows out on each side of its foot.
            case "shard" -> List.of(new Bit("shard", 0, 1, 3, 3, 8), new Bit("point", 0, 9, 2, 2, 3), new Bit("tip", 0, 12, 1, 1, 2),
                new Bit("spur", 1.2, 0.1, 1, -30, 2, 2, 5), new Bit("tip", 4, 0.1, 5.4, -30, 1, 1, 2), new Bit("spur", -1.2, -0.1, 1, 30, 2, 2, 3), new Bit("tip", -2.9, -0.1, 3.6, 30, 1, 1, 2));
            // One of its own antennae: a stem, and straight teeth across it that are longest in the middle.
            case "antenna" -> List.of(new Bit("stem", 0.15, 0, 1, 1, 14), new Bit("barb", 0, 2, 3, 1, 1), new Bit("barb", 0, 4, 5, 1, 1), new Bit("barb", 0, 6, 7, 1, 1), new Bit("barb", 0, 8, 7, 1, 1),
                new Bit("barb", 0, 10, 5, 1, 1), new Bit("barb", 0, 12, 3, 1, 1));
            // A broad tongue that leans over at its end, and a small one beside it.
            case "flame" -> List.of(new Bit("heart", 0, 1, 6, 2, 3), new Bit("base", 0.6, 0.1, 4, 0, 5, 2, 2), new Bit("lick", 1.1, 0, 6, 0, 3, 2, 3), new Bit("lick", 1.4, 0.1, 8.6, 24, 2, 1, 3),
                new Bit("spark", 0, 0, 11.4, 30, 1, 1, 3), new Bit("lick", -2.6, 0.1, 3.6, 14, 2, 1, 3), new Bit("spark", -3.5, 0, 6.6, 0, 1, 1, 2));
            case "scute" -> List.of(new Bit("rim", 0, 1, 4, 2, 1), new Bit("plate", 0, 2, 6, 2, 2), new Bit("plate", 0.1, 4, 7, 2, 3), new Bit("plate", 0, 7, 5, 2, 2), new Bit("rim", 0, 9, 3, 2, 1),
                new Bit("tip", 0, 10, 1, 1, 2));
            default -> throw new IllegalArgumentException("no such halo: " + kind);
        };
    }

    /** Hangs it on this part. */
    static void add(Model.Part head, String kind, int pieces, double x, double y, double z, double tilt, int radius, Consumer<Model.Part> parts, Consumer<Model.Box> boxes) {
        Model.Part halo = part(part(head, "rare_1", x, y, z, tilt, 0, parts), "halo", x, y, z, 0, 0, parts);
        int wide = (int) Math.ceil(2 * Math.tan(Math.PI / SIDES) * (radius + 1));
        Model.Box ring = null;
        for (int i = 0; i < SIDES; i++) {
            Model.Part side = part(halo, "halo_side_" + i, x, y, z, 0, 360.0 * i / SIDES, parts);
            Model.Box b = box(side, BOXES + "ring_" + i, new Bit("ring", 0, -1, wide, 1, 1), radius, ring, boxes);
            // So that no two of them share a plane where they meet.
            b.grow = i % 2 * 0.06;
            ring = ring == null ? b : ring;
        }
        IntFunction<String> name = i -> "halo_piece_" + i;
        Model.Box[] first = new Model.Box[bits(kind).size()];
        for (int i = 0; i < pieces; i++) {
            Model.Part piece = part(halo, name.apply(i), x, y, z, 0, 360.0 * i / pieces, parts);
            for (int j = 0; j < first.length; j++) {
                Bit bit = bits(kind).get(j);
                Model.Part on = bit.turn == 0 ? piece : part(piece, name.apply(i) + "_" + j, x + bit.side, y, z - radius - 1 - bit.from, 0, bit.turn, parts);
                Model.Box b = box(on, BOXES + bit.kind + "_" + i + "_" + j, bit, radius, first[j], boxes);
                first[j] = first[j] == null ? b : first[j];
            }
        }
    }

    private static Model.Part part(Model.Part parent, String name, double x, double y, double z, double rx, double ry, Consumer<Model.Part> parts) {
        Model.Part p = new Model.Part();
        p.name = name;
        p.parent = parent;
        p.px = x; p.py = y; p.pz = z;
        p.rx = rx; p.ry = ry;
        parts.accept(p);
        return p;
    }

    private static Model.Box box(Model.Part part, String name, Bit bit, int radius, Model.Box like, Consumer<Model.Box> boxes) {
        Model.Box b = new Model.Box();
        b.name = name;
        b.part = part;
        // A turned one has its pivot where it begins.
        b.x = part.px + (bit.turn == 0 ? bit.side : 0) - bit.w / 2.0; b.y = part.py + bit.lift - bit.h / 2.0; b.z = part.pz - bit.d - (bit.turn == 0 ? radius + 1 + bit.from : 0);
        b.w = bit.w; b.h = bit.h; b.d = bit.d;
        b.shares = like;
        boxes.accept(b);
        return b;
    }

    /** Gold and a glowing white gold, nothing else on any of them: what it is shows in its shape. All of it shines. */
    static void paint(Tex t) {
        int amber = Ramp.hex("#CE8A1A"), gold = Ramp.hex("#F0AE2C"), pale = Ramp.hex("#FFE28A"), white = Ramp.hex("#FFFDF2");
        Tex.Paint paint = p -> switch (p.box.name.split("_")[1]) {
            case "ring" -> p.fx % 4 == 0 && p.fh == 1 ? pale : gold;
            case "grip", "stem", "bend" -> gold;
            case "knob", "guard", "rim" -> p.fx == 0 || p.fx == p.fw - 1 ? amber : gold;
            case "blade" -> p.fw == 2 && p.fx == 0 ? white : pale;
            case "bolt" -> p.fw == 2 && p.fx == 0 ? gold : white;
            case "heart" -> p.fx > 1 && p.fx < p.fw - 2 ? white : pale;
            case "base" -> p.fx > 0 && p.fx < p.fw - 1 ? pale : gold;
            case "lick" -> p.fw > 2 && p.fx == 1 ? white : p.fw == 2 && p.fx == 0 ? gold : pale;
            case "spur" -> p.fx == 0 ? pale : gold;
            // A plate of a shell, with rings that get paler towards the middle.
            case "plate" -> p.fx == 0 || p.fx == p.fw - 1 ? amber : p.fx == 1 || p.fx == p.fw - 2 ? gold : p.fx == p.fw / 2 ? white : pale;
            case "barb" -> Math.abs(p.fx - p.fw / 2) < 2 ? pale : white;
            case "shard" -> p.fx == 0 ? white : p.fx == p.fw - 1 ? amber : p.fy % 5 == 4 ? pale : gold;
            case "point" -> p.fw == 1 ? gold : p.fx == 0 ? white : pale;
            default -> white;
        };
        t.fill(BOXES + "*", paint);
        t.light(BOXES + "*", paint);
    }
}
