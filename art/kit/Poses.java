package kit;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Large pictures of creatures in a pose, for {@code art/bestiary/paint.py} to draw after: the colours, the faces and how far away each
 * place is. Run it with a list of poses, {@code art/bestiary/poses.txt}, and the folder to write to.
 */
public final class Poses {
    private static final int SIZE = 940;
    private static final int RIM = 10;

    private Poses() { }

    public static void main(String[] args) throws Exception {
        List<String> lines = Files.readAllLines(Path.of(args[0])).stream().filter(line -> !line.isBlank() && !line.startsWith("#")).toList();
        new File(args[1]).mkdirs();
        for (String line : lines) {
            String[] word = line.split("\\s+");
            Creature creature = (Creature) Class.forName("beasts." + word[1]).getDeclaredConstructor().newInstance();
            // The usual look comes first. A rare one is drawn in the same pose.
            List<Creature.Look> looks = creature.looks();
            Creature.Look usual = looks.get(word.length > 6 ? Integer.parseInt(word[6]) : 0);
            draw(creature, usual, word, args[1] + "/" + word[0]);
            Creature.Look rare = looks.stream().filter(look -> look.name().startsWith("rare")).findFirst().orElse(null);
            if (rare != null) draw(creature, rare, word, args[1] + "/" + word[0] + "_rare");
        }
    }

    private static void draw(Creature creature, Creature.Look look, String[] pose, String file) throws IOException {
        Model model = Model.load(Mods.model(creature.id()));
        Tex tex = new Tex(model);
        creature.paint(tex, look, 0);
        tex.finish();
        Map<Model.Part, Xf> at = model.transforms(model.anims.get(pose[2]).at(Double.parseDouble(pose[3])));
        List<String> hidden = creature.hidden(look);
        List<Model.Box> boxes = model.boxes.values().stream().filter(box -> !Creature.hides(hidden, box))
                .filter(box -> pose.length < 8 || Creature.hides(List.of(pose[7].split(",")), box)).toList();

        double turn = Math.toRadians(Double.parseDouble(pose[4])), tip = Math.toRadians(Double.parseDouble(pose[5]));
        double[][] view = {{-Math.cos(turn), 0, Math.sin(turn)},
            {Math.sin(turn) * Math.sin(tip), Math.cos(tip), Math.cos(turn) * Math.sin(tip)},
            {Math.sin(turn) * Math.cos(tip), -Math.sin(tip), Math.cos(turn) * Math.cos(tip)}};
        double[] low = {1e9, 1e9}, high = {-1e9, -1e9};
        for (Model.Box box : boxes) for (Model.Face face : Model.Face.values()) for (double[] corner : Model.corners(box, face)) {
            double[] p = seen(at.get(box.part).point(corner), view);
            for (int i = 0; i < 2; i++) {
                low[i] = Math.min(low[i], p[i]);
                high[i] = Math.max(high[i], p[i]);
            }
        }
        double scale = SIZE / Math.max(high[0] - low[0], high[1] - low[1]);
        int w = (int) ((high[0] - low[0]) * scale) + 2 * RIM, h = (int) ((high[1] - low[1]) * scale) + 2 * RIM;
        double[] nearest = new double[w * h];
        Arrays.fill(nearest, 1e9);
        BufferedImage colour = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        // Red holds the side of the box, and 128 more where it glows. Green holds the box, and blue how much light falls on it.
        BufferedImage faces = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        BufferedImage depth = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);

        for (int n = 0; n < boxes.size(); n++) for (Model.Face face : Model.Face.values()) {
            Model.Box box = boxes.get(n);
            int[] rect = box.faceRect(face);
            if (rect[2] <= 0 || rect[3] <= 0) continue;
            double[][] corner = Model.corners(box, face);
            for (int i = 0; i < 4; i++) corner[i] = seen(at.get(box.part).point(corner[i]), view);
            double[] across = minus(corner[1], corner[0]), down = minus(corner[3], corner[0]);
            int light = light(across, down);
            int columns = (int) (length(across) * scale * 1.5) + 1, rows = (int) (length(down) * scale * 1.5) + 1;
            for (int row = 0; row < rows; row++) for (int column = 0; column < columns; column++) {
                double s = (column + 0.5) / columns, t = (row + 0.5) / rows;
                int texel = (rect[1] + (int) (t * rect[3])) * tex.w + rect[0] + (int) (s * rect[2]);
                // White cloth has a sheen, which is not a light.
                boolean glows = tex.glow[texel] >>> 24 > 0x50;
                int argb = glows ? tex.glow[texel] : tex.base[texel];
                if (argb >>> 24 < 26) continue;
                int x = (int) ((corner[0][0] + across[0] * s + down[0] * t - low[0]) * scale) + RIM;
                int y = (int) ((high[1] - corner[0][1] - across[1] * s - down[1] * t) * scale) + RIM;
                double away = corner[0][2] + across[2] * s + down[2] * t;
                if (away >= nearest[y * w + x]) continue;
                nearest[y * w + x] = away;
                colour.setRGB(x, y, argb | 0xFF000000);
                faces.setRGB(x, y, (glows ? 0x800000 : 0) | face.ordinal() << 16 | (n + 1 & 255) << 8 | light);
                depth.setRGB(x, y, (int) ((away + 20) * 400000) & 0xFFFFFF);
            }
        }
        ImageIO.write(colour, "png", new File(file + "_colour.png"));
        ImageIO.write(faces, "png", new File(file + "_faces.png"));
        ImageIO.write(depth, "png", new File(file + "_depth.png"));
    }

    private static int light(double[] across, double[] down) {
        double x = across[1] * down[2] - across[2] * down[1], y = across[2] * down[0] - across[0] * down[2], z = across[0] * down[1] - across[1] * down[0];
        double length = Math.max(1e-9, Math.sqrt(x * x + y * y + z * z)) * (z > 0 ? -1 : 1);
        return (int) Math.clamp(128 + 100 * (0.75 * y - 0.5 * x - 0.15 * z) / length, 0, 255);
    }

    private static double[] seen(double[] p, double[][] view) {
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) for (int k = 0; k < 3; k++) out[i] += p[k] * view[i][k];
        return out;
    }

    private static double[] minus(double[] a, double[] b) {
        return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static double length(double[] a) {
        return Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
    }
}
