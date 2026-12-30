import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Paints the outline in the empty map slot of the enchanting table, as pale as the outlines the game has for its own slots. The rest
 * of the screen is made of the game's own pictures. Run it from the project folder with {@code java art/screen/MapTable.java}.
 */
public final class MapTable {
    private static final int SHADE = 0xFF555555;

    public static void main(String[] args) throws IOException {
        String[] rows = {
                "................", "................", "..###......###..", "..#..######..#..", "..#..........#..", "..#..#.......#..",
                "..#...#......#..", "..#....##....#..", "..#......#...#..", "..#.......#..#..", "..#..........#..", "..#..........#..",
                "..#..######..#..", "..###......###..", "................", "................"};
        BufferedImage outline = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (rows[y].charAt(x) == '#') {
                    outline.setRGB(x, y, SHADE);
                }
            }
        }
        ImageIO.write(outline, "png", new File("base/src/main/resources/assets/spellbeasts/textures/gui/sprites/container/slot/map.png"));
    }
}
