import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Paints the pale edge that the screen gets while a Hushmoth is behind you: moth dust that has settled on it, thick in the
 * corners. Run it from the project folder with {@code java art/screen/SilenceEdge.java}.
 */
public final class SilenceEdge {
    private static final int SIZE = 256;
    private static final int[] DUST = {0x8F8A96, 0xA9A3B3, 0xC9C3D1, 0xDAD5DF};

    public static void main(String[] args) throws Exception {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                double across = Math.abs(x - 127.5) / 127.5;
                double down = Math.abs(y - 127.5) / 127.5;
                // A rounded frame: 0 in the middle, 1 at the edge.
                double edge = Math.pow(Math.pow(across, 5) + Math.pow(down, 5), 0.2);
                double haze = Math.clamp((edge - 0.62) / 0.42, 0, 1);
                double grain = grain(x / 2, y / 2) * 0.6 + grain(x / 5 + 90, y / 5) * 0.4;
                // The dust breaks up into flecks towards the middle and is dense outside.
                double alpha = haze * haze * (0.55 + 0.45 * grain) + (haze > 0 && grain > 0.9 - haze * 0.35 ? 0.12 : 0);
                int colour = DUST[(int) Math.min(3, haze * 2 + grain * 1.9)];
                // Twenty steps of alpha are enough, and keep the file small.
                image.setRGB(x, y, (int) (Math.clamp(alpha, 0, 0.92) * 20) * 12 << 24 | colour);
            }
        }
        File file = new File("src/main/resources/assets/spellbeasts/textures/misc/silence.png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
    }

    /** Always the same random number from 0 to 1 for a place. */
    private static double grain(int x, int y) {
        int n = x * 374761393 + y * 668265263;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535.0;
    }
}
