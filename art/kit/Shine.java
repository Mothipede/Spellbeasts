package kit;

import java.awt.image.BufferedImage;

/** The soft light round a small lamp, white, so that the game can give it any colour: strongest in the middle and gone at the rim. */
final class Shine {
    private static final int SIZE = 32;
    /** So many steps from light to dark, like everything else here that is made of pixels. */
    private static final int STEPS = 12;

    private Shine() { }

    static void all() {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < SIZE; x++) for (int y = 0; y < SIZE; y++) {
            double near = Math.max(0, 1 - Math.hypot(x + 0.5 - SIZE / 2.0, y + 0.5 - SIZE / 2.0) / (SIZE / 2.0));
            int alpha = (int) (Math.round(near * near * STEPS) * 255 / STEPS);
            img.setRGB(x, y, alpha << 24 | 0xFFFFFF);
        }
        Main.save(img, Mods.asset("textures/entity/shine.png"));
    }
}
