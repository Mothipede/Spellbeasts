package kit;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Draws a textured model the way the game does (same face light, nearest pixel, glow at full brightness), without the game. */
public final class Render {
    /** The game's two sky lights for entities. */
    private static final double[][] LIGHTS = {unit(0.2, 1, -0.7), unit(-0.2, 1, 0.7)};
    private static final double[] DAY = {1, 1, 1}, NIGHT = {0.25, 0.27, 0.38};

    /** Where the pictures are taken: the sky, three colours of the ground from light to dark, and how much light there is, 1 by day. */
    public record Place(int sky, int light, int middle, int dark, double day) { }

    public static final Place MEADOW = new Place(0xFFB4CCE8, 0xFF7FA852, 0xFF6F9A48, 0xFF628C40, 1);
    /** Of all pictures made from now on. */
    public static Place place = MEADOW;

    /** A camera that circles a point; yaw 0 looks the creature in the face, positive yaw goes round to its left. */
    public record Camera(double yaw, double pitch, double distance, double focal, double[] target) { }

    /** How large the next model is drawn, 1 for as large as it is made. */
    public double size = 1;
    private final int width, height, samples;
    private final double[] red, green, blue, depth;
    private final Camera cam;
    private final double[] eye, right, up, forward, ambient;

    /** Sets up a picture of the given size with ground and sky; samples 2 smooths edges, 1 is what the game shows. */
    public Render(int width, int height, int samples, Camera cam, boolean night, double shadow) {
        this.width = width * samples;
        this.height = height * samples;
        this.samples = samples;
        this.cam = cam;
        ambient = night ? NIGHT : new double[] {place.day, place.day, place.day};
        int n = this.width * this.height;
        red = new double[n]; green = new double[n]; blue = new double[n]; depth = new double[n];
        double y = Math.toRadians(cam.yaw), p = Math.toRadians(cam.pitch);
        forward = new double[] {Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)};
        right = new double[] {-Math.cos(y), 0, Math.sin(y)};
        up = new double[] {Math.sin(y) * Math.sin(p), Math.cos(p), Math.cos(y) * Math.sin(p)};
        eye = new double[3];
        for (int i = 0; i < 3; i++) eye[i] = cam.target[i] - forward[i] * cam.distance;
        background(shadow);
    }

    private static double[] unit(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return new double[] {x / l, y / l, z / l};
    }

    /** Sky, a lawn at block scale, and the round shadow under the creature. */
    private void background(double shadow) {
        for (int j = 0; j < height; j++) for (int i = 0; i < width; i++) {
            double sx = (i + 0.5 - width / 2.0) / (cam.focal * samples), sy = (height / 2.0 - j - 0.5) / (cam.focal * samples);
            double[] d = new double[3];
            for (int k = 0; k < 3; k++) d[k] = forward[k] + right[k] * sx + up[k] * sy;
            int at = j * width + i;
            depth[at] = 1e9;
            int c = place.sky;
            double k = 1;
            if (d[1] < -1e-6) {
                double t = -eye[1] / d[1], x = eye[0] + d[0] * t, z = eye[2] + d[2] * t;
                if (t < 60) {
                    depth[at] = t;
                    c = lawn((int) Math.floor(x * 16), (int) Math.floor(z * 16));
                    k = 1 - 0.45 * Math.clamp(1.15 - Math.sqrt(x * x + z * z) / Math.max(0.01, shadow), 0, 1);
                }
            }
            put(at, c, k, ambient);
        }
    }

    private static int lawn(int x, int z) {
        double h = Pattern.hash(Math.floorDiv(x, 2), z, 3) * 0.6 + Pattern.hash(x, Math.floorDiv(z, 2), 5) * 0.4;
        return h > 0.68 ? place.light : h > 0.34 ? place.middle : place.dark;
    }

    private void put(int at, int c, double k, double[] amb) {
        red[at] = (c >> 16 & 255) * k * amb[0];
        green[at] = (c >> 8 & 255) * k * amb[1];
        blue[at] = (c & 255) * k * amb[2];
    }

    /** Draws the model in a pose, standing at the origin. */
    public void model(Tex tex, Map<String, double[]> pose, List<String> hidden) {
        Map<Model.Part, Xf> at = tex.model.transforms(pose);
        for (Model.Box b : tex.model.boxes.values()) {
            if (Creature.hides(hidden, b)) continue;
            Xf xf = at.get(b.part);
            for (Model.Face f : Model.Face.values()) {
                int[] r = b.faceRect(f);
                if (r[2] == 0 || r[3] == 0) continue;
                double[][] c = Model.corners(b, f), w = new double[4][];
                for (int i = 0; i < 4; i++) {
                    w[i] = xf.point(c[i]);
                    for (int k = 0; k < 3; k++) w[i][k] *= size;
                }
                double[] n = Model.normal(b, f);
                quad(w, xf.dir(n[0], n[1], n[2]), (s, t) -> {
                    int u = r[0] + Math.clamp((int) (s * r[2]), 0, r[2] - 1), v = r[1] + Math.clamp((int) (t * r[3]), 0, r[3] - 1);
                    return new int[] {tex.base[v * tex.w + u], tex.glow[v * tex.w + u]};
                });
            }
        }
    }

    /** A plain grey figure 1.8 blocks tall, to judge size by. */
    public void player(double x, double z) {
        double[][] boxes = {{-4, 24, -4, 8, 8, 8}, {-4, 12, -2, 8, 12, 4}, {-8, 12, -2, 4, 12, 4}, {4, 12, -2, 4, 12, 4}, {-4, 0, -2, 4, 12, 4}, {0, 0, -2, 4, 12, 4}};
        Model.Box b = new Model.Box();
        b.part = new Model.Part();
        double s = 1.8 / 32;
        Xf xf = Xf.move(x, 0, z).mul(Xf.scale(s, -s, s));
        for (double[] d : boxes) {
            b.x = d[0]; b.y = d[1]; b.z = d[2]; b.w = (int) d[3]; b.h = (int) d[4]; b.d = (int) d[5];
            for (Model.Face f : Model.Face.values()) {
                double[][] c = Model.corners(b, f), w = new double[4][];
                for (int i = 0; i < 4; i++) w[i] = xf.point(c[i]);
                double[] n = Model.normal(b, f);
                quad(w, xf.dir(n[0], n[1], n[2]), (u, v) -> new int[] {0xFF8C9096, 0});
            }
        }
    }

    /** Looks up base and glow colour at a place on a face, 0 to 1 each way. */
    private interface Sampler { int[] at(double s, double t); }

    private void quad(double[][] w, double[] n, Sampler tex) {
        double[] mid = {(w[0][0] + w[2][0]) / 2 - eye[0], (w[0][1] + w[2][1]) / 2 - eye[1], (w[0][2] + w[2][2]) / 2 - eye[2]};
        double facing = n[0] * mid[0] + n[1] * mid[1] + n[2] * mid[2] > 0 ? -1 : 1, light = 0.4;
        for (double[] l : LIGHTS) light += 0.6 * Math.max(0, facing * (l[0] * n[0] + l[1] * n[1] + l[2] * n[2]));
        double k = Math.min(1, light);
        double[][] s = new double[4][];
        double[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (int i = 0; i < 4; i++) {
            double[] d = {w[i][0] - eye[0], w[i][1] - eye[1], w[i][2] - eye[2]};
            double z = dot(d, forward);
            if (z < 0.05) return;
            s[i] = new double[] {width / 2.0 + dot(d, right) / z * cam.focal * samples, height / 2.0 - dot(d, up) / z * cam.focal * samples, 1 / z};
        }
        triangle(s, uv, 0, 1, 2, k, tex);
        triangle(s, uv, 0, 2, 3, k, tex);
    }

    private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }

    private void triangle(double[][] s, double[][] uv, int a, int b, int c, double k, Sampler tex) {
        double area = (s[b][0] - s[a][0]) * (s[c][1] - s[a][1]) - (s[b][1] - s[a][1]) * (s[c][0] - s[a][0]);
        if (Math.abs(area) < 1e-9) return;
        int x0 = (int) Math.max(0, Math.floor(min(s[a][0], s[b][0], s[c][0]))), x1 = (int) Math.min(width - 1, Math.ceil(-min(-s[a][0], -s[b][0], -s[c][0])));
        int y0 = (int) Math.max(0, Math.floor(min(s[a][1], s[b][1], s[c][1]))), y1 = (int) Math.min(height - 1, Math.ceil(-min(-s[a][1], -s[b][1], -s[c][1])));
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            double px = x + 0.5, py = y + 0.5;
            double wb = ((px - s[a][0]) * (s[c][1] - s[a][1]) - (py - s[a][1]) * (s[c][0] - s[a][0])) / area;
            double wc = ((s[b][0] - s[a][0]) * (py - s[a][1]) - (s[b][1] - s[a][1]) * (px - s[a][0])) / area;
            double wa = 1 - wb - wc;
            if (wa < 0 || wb < 0 || wc < 0) continue;
            double iz = wa * s[a][2] + wb * s[b][2] + wc * s[c][2], z = 1 / iz;
            int at = y * width + x;
            if (z > depth[at] + 1e-7) continue;
            double u = (wa * uv[a][0] * s[a][2] + wb * uv[b][0] * s[b][2] + wc * uv[c][0] * s[c][2]) * z;
            double v = (wa * uv[a][1] * s[a][2] + wb * uv[b][1] * s[b][2] + wc * uv[c][1] * s[c][2]) * z;
            int[] col = tex.at(u, v);
            if (col[0] >>> 24 > 25) { put(at, col[0], k, ambient); depth[at] = z; }
            int g = col[1] >>> 24;
            if (g > 25) {
                double f = g / 255.0, r0 = red[at] * (1 - f), g0 = green[at] * (1 - f), b0 = blue[at] * (1 - f);
                put(at, col[1], f, DAY);
                red[at] += r0; green[at] += g0; blue[at] += b0;
                depth[at] = z;
            }
        }
    }

    private static double min(double a, double b, double c) { return Math.min(a, Math.min(b, c)); }

    /** The finished picture, each pixel blown up by a whole number. */
    public BufferedImage image(int zoom) {
        int w = width / samples, h = height / samples;
        BufferedImage img = new BufferedImage(w * zoom, h * zoom, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h * zoom; y++) for (int x = 0; x < w * zoom; x++) {
            double r = 0, g = 0, b = 0;
            for (int j = 0; j < samples; j++) for (int i = 0; i < samples; i++) {
                int at = (y / zoom * samples + j) * width + x / zoom * samples + i;
                r += red[at]; g += green[at]; b += blue[at];
            }
            int n = samples * samples;
            img.setRGB(x, y, clamp(r / n) << 16 | clamp(g / n) << 8 | clamp(b / n));
        }
        return img;
    }

    private static int clamp(double v) { return (int) Math.clamp(v, 0, 255); }

    /** Puts pictures of one size side by side in rows, each with a caption. */
    public static BufferedImage grid(int columns, List<BufferedImage> tiles, List<String> captions) {
        int w = tiles.stream().mapToInt(BufferedImage::getWidth).max().orElse(1), h = tiles.stream().mapToInt(BufferedImage::getHeight).max().orElse(1);
        int rows = (tiles.size() + columns - 1) / columns;
        return canvas(columns * (w + 4), rows * (h + 4), g -> {
            for (int i = 0; i < tiles.size(); i++) {
                int x = i % columns * (w + 4) + 2, y = i / columns * (h + 4) + 2;
                g.drawImage(tiles.get(i), x, y, null);
                g.setColor(new Color(0, 0, 0, 150));
                g.fillRect(x, y, g.getFontMetrics().stringWidth(captions.get(i)) + 8, 16);
                g.setColor(Color.WHITE);
                g.drawString(captions.get(i), x + 4, y + 12);
            }
        });
    }

    /** A dark sheet to draw on. */
    public static BufferedImage canvas(int w, int h, Consumer<Graphics2D> draw) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x2A2C30));
        g.fillRect(0, 0, w, h);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        draw.accept(g);
        g.dispose();
        return img;
    }
}
