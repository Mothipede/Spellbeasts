import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Paints the pale edge that the screen gets while a Hushmoth is behind you: moth dust that has settled on it, thick in the
 * corners. Run it from the project folder with {@code java art/screen/SilenceEdge.java}.
 */
public final class SilenceEdge {
    private static final int SIZE = 256;
    private static final int[] DUST = {0xA9A3B3, 0xC9C3D1, 0xDAD5DF};

    public static void main(String[] args) throws Exception {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                double across = Math.abs(x - 127.5) / 127.5;
                double down = Math.abs(y - 127.5) / 127.5;
                // A rounded frame: 0 in the middle, 1 at the edge. Drifts of dust make its inner border uneven.
                double edge = Math.pow(Math.pow(across, 4) + Math.pow(down, 4), 0.25);
                double drift = smooth(x, y, 32) * 0.6 + smooth(x + 500, y, 12) * 0.4;
                double haze = Math.clamp((edge - 0.66 + drift * 0.16) / 0.5, 0, 1);
                double alpha = Math.pow(haze, 1.7) * (0.75 + 0.25 * drift);
                // Single flecks that have come loose.
                boolean fleck = haze > 0.03 && grain(x, y) > 0.993;
                alpha = Math.clamp(fleck ? alpha + 0.25 : alpha, 0, 0.85);
                int colour = DUST[fleck ? 2 : drift + grain(x, y) * 0.3 > 0.65 ? 1 : 0];
                image.setRGB(x, y, (int) (alpha * 255) << 24 | colour);
            }
        }
        File file = new File("base/src/main/resources/assets/spellbeasts/textures/misc/silence.png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
    }

    /** Soft clouds of about this size in pixels, from 0 to 1. */
    private static double smooth(int x, int y, int size) {
        double right = ease((double) (x % size) / size);
        double low = ease((double) (y % size) / size);
        int column = x / size;
        int row = y / size;
        double top = grain(column, row) * (1 - right) + grain(column + 1, row) * right;
        double bottom = grain(column, row + 1) * (1 - right) + grain(column + 1, row + 1) * right;
        return top * (1 - low) + bottom * low;
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    /** Always the same random number from 0 to 1 for a place. */
    private static double grain(int x, int y) {
        int n = x * 374761393 + y * 668265263;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535.0;
    }
}
