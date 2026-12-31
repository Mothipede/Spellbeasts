package kit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A blocky model with its animations, read from one text file in art/models.
 *
 * <p>In the file, everything is in pixels (16 to a block) with y pointing up, the ground at y = 0, the creature looking
 * towards -z and its left side at +x. Pivots and boxes are absolute, as if no part were rotated. Rotations are the game's
 * own numbers, in degrees: rx+ tips a nose down and swings a foot back, ry+ turns the face to the creature's right, rz+ swings
 * a foot to its right.
 */
public final class Model {
    /** The faces of a box as the game lays them out. LEFT is the creature's left (+x). */
    public enum Face { TOP, BOTTOM, RIGHT, FRONT, LEFT, BACK }

    public static final class Box {
        public String name;
        public Part part;
        public double x, y, z;     // min corner, absolute, y up
        public int w, h, d;
        public double grow;
        public int u = -1, v = -1;
        public boolean mirror;
        public Box shares;         // uses another box's texture area

        public int footW() { return 2 * (w + d); }
        public int footH() { return h + d; }
        public boolean plane() { return w == 0 || h == 0 || d == 0; }
        /** Corner as the game wants it: y down, relative to the pivot. */
        public double lx() { return x - part.px; }
        public double ly() { return part.py - (y + h); }
        public double lz() { return z - part.pz; }

        public int[] faceRect(Face f) {
            return switch (f) {
                case TOP -> new int[] {u + d, v, w, d};
                case BOTTOM -> new int[] {u + d + w, v, w, d};
                case RIGHT -> new int[] {u, v + d, d, h};
                case FRONT -> new int[] {u + d, v + d, w, h};
                case LEFT -> new int[] {u + d + w, v + d, d, h};
                case BACK -> new int[] {u + d + w + d, v + d, w, h};
            };
        }
    }

    public static final class Part {
        public String name;
        public Part parent;
        public double px, py, pz, rx, ry, rz;
        public final List<Box> boxes = new ArrayList<>();
        public final List<Part> children = new ArrayList<>();
        /** Rest offset from the parent's pivot in the game's axes (y down). A root part is relative to y = 24. */
        public double ox() { return parent == null ? px : px - parent.px; }
        public double oy() { return parent == null ? 24 - py : parent.py - py; }
        public double oz() { return parent == null ? pz : pz - parent.pz; }
    }

    public String id, className, pkg;
    public int texW, texH;
    /** Whether shape and first movements come from another model file, named after "uses" in the first line of this one. */
    public boolean borrowed;
    public final List<Part> roots = new ArrayList<>();
    public final Map<String, Part> parts = new LinkedHashMap<>();
    public final Map<String, Box> boxes = new LinkedHashMap<>();
    public final Map<String, Anim> anims = new LinkedHashMap<>();

    public static Model load(Path file) throws IOException {
        Model model = new Model();
        Deque<Integer> indents = new ArrayDeque<>();
        Deque<Part> stack = new ArrayDeque<>();
        Map<String, Legs.Leg> legs = new HashMap<>();
        Map<Anim, List<Legs.Order>> feet = new LinkedHashMap<>();
        Map<Anim, List<Steady.Order>> held = new LinkedHashMap<>();
        Anim anim = null;
        List<String> lines = Files.readAllLines(file);
        int lineNo = 0;
        if (lines.getFirst().startsWith("uses ")) {
            // The other file is read first; its lines get numbers up to 0, so the first own line is still line 1.
            List<String> other = Files.readAllLines(file.resolveSibling(lines.getFirst().substring(5).trim() + ".model"));
            lineNo = -other.size();
            lines.addAll(0, other);
            model.borrowed = true;
        }
        for (String raw : lines) {
            // Looks belong to the painter of the other creature, so borrowed movements lose theirs.
            if (++lineNo == 1) model.anims.values().forEach(a -> { a.borrowed = true; a.look = null; });
            String line = raw.contains("#") ? raw.substring(0, raw.indexOf('#')) : raw;
            if (line.isBlank()) continue;
            int indent = line.length() - line.stripLeading().length();
            String[] t = line.trim().split("\\s+");
            try {
                switch (t[0]) {
                    case "uses" -> { }
                    case "model" -> model.id = t[1];
                    case "class" -> { model.className = t[1]; model.pkg = t[2]; }
                    case "texture" -> { model.texW = Integer.parseInt(t[1]); model.texH = Integer.parseInt(t[2]); }
                    case "part" -> {
                        while (!indents.isEmpty() && indents.peek() >= indent) { indents.pop(); stack.pop(); }
                        Part p = new Part();
                        p.name = t[1];
                        p.px = num(t[2]); p.py = num(t[3]); p.pz = num(t[4]);
                        if (t.length > 5) { p.rx = num(t[5]); p.ry = num(t[6]); p.rz = num(t[7]); }
                        p.parent = stack.peek();
                        model.add(p);
                        stack.push(p);
                        indents.push(indent);
                    }
                    case "box" -> {
                        while (!indents.isEmpty() && indents.peek() >= indent) { indents.pop(); stack.pop(); }
                        Box b = new Box();
                        b.name = t[1];
                        b.part = stack.peek();
                        b.x = num(t[2]); b.y = num(t[3]); b.z = num(t[4]);
                        b.w = Integer.parseInt(t[5]); b.h = Integer.parseInt(t[6]); b.d = Integer.parseInt(t[7]);
                        for (int i = 8; i < t.length; i++) {
                            if (t[i].startsWith("grow=")) b.grow = num(t[i].substring(5));
                            else if (t[i].startsWith("like=")) b.shares = need(model.boxes, t[i].substring(5));
                            else if (t[i].equals("flip")) b.mirror = true;
                            else throw new IllegalArgumentException("unknown option " + t[i]);
                        }
                        if (b.shares != null && b.shares.shares != null) b.shares = b.shares.shares;
                        model.add(b);
                    }
                    case "halo" -> Halo.add(need(model.parts, t[1]), t[2], Integer.parseInt(t[3]), num(t[4]), num(t[5]), num(t[6]), num(t[7]), Integer.parseInt(t[8]), model::add, model::add);
                    case "mirror" -> {
                        Part s = need(model.parts, t[1]);
                        model.mirror(s, s.parent);
                    }
                    case "anim" -> {
                        anim = new Anim();
                        anim.name = t[1];
                        anim.length = num(t[2]);
                        for (int i = 3; i < t.length; i++) {
                            if (t[i].equals("loop")) anim.loop = true;
                            else if (t[i].startsWith("marks=")) anim.marks = Arrays.stream(t[i].substring(6).split(",")).mapToInt(Integer::parseInt).toArray();
                            else if (t[i].startsWith("look=")) anim.look = t[i].substring(5);
                            else if (t[i].startsWith("over=")) anim.over = t[i].substring(5);
                            else throw new IllegalArgumentException("unknown option " + t[i]);
                        }
                        model.anims.put(anim.name, anim);
                    }
                    case "leg" -> legs.put(t[1], Legs.leg(model, t));
                    case "foot" -> {
                        for (String name : t[1].split(",")) feet.computeIfAbsent(anim, a -> new ArrayList<>()).add(new Legs.Order(need(legs, name), Arrays.copyOfRange(t, 2, t.length)));
                    }
                    default -> {
                        if (anim == null) throw new IllegalArgumentException("unknown word " + t[0]);
                        for (String name : t[0].split(",")) {
                            Part p = need(model.parts, name);
                            if (t[1].equals("hold")) held.computeIfAbsent(anim, a -> new ArrayList<>()).add(new Steady.Order(p, t));
                            else anim.addLine(name, t);
                        }
                    }
                }
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(file.getFileName() + " line " + lineNo + ": " + e.getMessage() + "\n  " + raw.trim(), e);
            }
        }
        held.forEach((a, orders) -> Steady.solve(model, a, orders));
        feet.forEach((a, orders) -> Legs.solve(model, a, orders));
        model.pack();
        return model;
    }

    static double num(String s) { return Double.parseDouble(s); }

    static <T> T need(Map<String, T> map, String name) {
        T t = map.get(name);
        if (t == null) throw new IllegalArgumentException("no such name: " + name);
        return t;
    }

    private void add(Part p) {
        if (parts.putIfAbsent(p.name, p) != null) throw new IllegalArgumentException("two parts called " + p.name);
        (p.parent == null ? roots : p.parent.children).add(p);
    }

    private void add(Box b) {
        if (b.part == null) throw new IllegalArgumentException("box outside a part");
        if (boxes.putIfAbsent(b.name, b) != null) throw new IllegalArgumentException("two boxes called " + b.name);
        b.part.boxes.add(b);
    }

    private static String other(String name) {
        if (name.endsWith("_l")) return name.substring(0, name.length() - 2) + "_r";
        if (name.contains("_l_")) return name.replace("_l_", "_r_");
        // The game shows such parts only on a rare beast, and knows them by their numbers.
        if (name.matches("rare_\\d+")) return "rare_" + (Integer.parseInt(name.substring(5)) + 12);
        throw new IllegalArgumentException(name + " must contain _l to be mirrored");
    }

    private void mirror(Part s, Part parent) {
        Part p = new Part();
        p.name = other(s.name);
        p.parent = parent;
        p.px = -s.px; p.py = s.py; p.pz = s.pz;
        p.rx = s.rx; p.ry = -s.ry; p.rz = -s.rz;
        add(p);
        for (Box b : s.boxes) {
            Box c = new Box();
            c.name = other(b.name);
            c.part = p;
            c.x = -b.x - b.w; c.y = b.y; c.z = b.z;
            c.w = b.w; c.h = b.h; c.d = b.d;
            c.grow = b.grow;
            c.mirror = !b.mirror;
            c.shares = b.shares != null ? b.shares : b;
            add(c);
        }
        for (Part child : new ArrayList<>(s.children)) mirror(child, p);
    }

    /** Gives every box its place on the texture (tallest first, lowest free spot), the same every time. */
    private void pack() {
        List<Box> todo = new ArrayList<>();
        for (Box b : boxes.values()) if (b.shares == null) todo.add(b);
        todo.sort((a, b) -> b.footH() != a.footH() ? b.footH() - a.footH() : b.footW() - a.footW());
        int[] sky = new int[texW];
        for (Box b : todo) {
            int bestX = -1, bestY = Integer.MAX_VALUE;
            for (int x = 0; x + b.footW() <= texW; x++) {
                int y = 0;
                for (int i = x; i < x + b.footW(); i++) y = Math.max(y, sky[i]);
                if (y < bestY) { bestY = y; bestX = x; }
            }
            if (bestX < 0) throw new IllegalStateException(id + ": texture is too narrow for " + b.name);
            b.u = bestX;
            b.v = bestY;
            for (int i = bestX; i < bestX + b.footW(); i++) sky[i] = bestY + b.footH();
        }
        for (Box b : boxes.values()) if (b.shares != null) { b.u = b.shares.u; b.v = b.shares.v; }
        int used = Arrays.stream(sky).max().orElse(0);
        System.out.println(id + ": texture rows used " + used + " of " + texH);
        if (used > texH) throw new IllegalStateException(id + ": texture is too low");
    }

    /** From part space (game axes, pixels) to world space (y up, blocks, facing -z) for each part, in a pose. */
    public Map<Part, Xf> transforms(Map<String, double[]> pose) {
        Map<Part, Xf> out = new LinkedHashMap<>();
        Xf world = Xf.scale(-1 / 16.0, -1 / 16.0, 1 / 16.0).mul(Xf.move(0, -24, 0));
        for (Part p : roots) walk(p, world, pose, out);
        return out;
    }

    private void walk(Part p, Xf parent, Map<String, double[]> pose, Map<Part, Xf> out) {
        double[] a = pose.getOrDefault(p.name, new double[9]);
        Xf t = parent
            .mul(Xf.move(p.ox() + a[3], p.oy() - a[4], p.oz() + a[5]))
            .mul(Xf.rotZYX(Math.toRadians(p.rx + a[0]), Math.toRadians(p.ry + a[1]), Math.toRadians(p.rz + a[2])))
            .mul(Xf.scale(1 + a[6], 1 + a[7], 1 + a[8]));
        out.put(p, t);
        for (Part c : p.children) walk(c, t, pose, out);
    }

    /** Corners of a face in part space, in texture order: top-left, top-right, bottom-right, bottom-left. */
    public static double[][] corners(Box b, Face f) {
        double x0 = b.lx() - b.grow, y0 = b.ly() - b.grow, z0 = b.lz() - b.grow;
        double x1 = b.lx() + b.w + b.grow, y1 = b.ly() + b.h + b.grow, z1 = b.lz() + b.d + b.grow;
        if (b.mirror) { double s = x0; x0 = x1; x1 = s; }
        return switch (f) {
            case TOP -> new double[][] {{x0, y0, z1}, {x1, y0, z1}, {x1, y0, z0}, {x0, y0, z0}};
            case BOTTOM -> new double[][] {{x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}, {x0, y1, z0}};
            case RIGHT -> new double[][] {{x0, y0, z1}, {x0, y0, z0}, {x0, y1, z0}, {x0, y1, z1}};
            case FRONT -> new double[][] {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}};
            case LEFT -> new double[][] {{x1, y0, z0}, {x1, y0, z1}, {x1, y1, z1}, {x1, y1, z0}};
            case BACK -> new double[][] {{x1, y0, z1}, {x0, y0, z1}, {x0, y1, z1}, {x1, y1, z1}};
        };
    }

    public static double[] normal(Box b, Face f) {
        int flip = b.mirror ? -1 : 1;
        return switch (f) {
            case TOP -> new double[] {0, -1, 0};
            case BOTTOM -> new double[] {0, 1, 0};
            case RIGHT -> new double[] {-flip, 0, 0};
            case LEFT -> new double[] {flip, 0, 0};
            case FRONT -> new double[] {0, 0, -1};
            case BACK -> new double[] {0, 0, 1};
        };
    }
}
