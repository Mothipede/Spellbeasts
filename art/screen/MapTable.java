import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Paints the screen on which an enchanting table makes maps, its button and the outline in its empty map slot. The places are those
 * of {@code MapTableMenu} and {@code MapTableScreen}. Run it from the project folder with {@code java art/screen/MapTable.java}.
 */
public final class MapTable {
    private static final String TEXTURES = "base/src/main/resources/assets/spellbeasts/textures/gui/";
    private static final int LINE = 0xFF000000;
    private static final int LIGHT = 0xFFFFFFFF;
    private static final int FACE = 0xFFC6C6C6;
    private static final int SHADE = 0xFF555555;
    private static final int SLOT = 0xFF8B8B8B;
    private static final int SLOT_SHADE = 0xFF373737;

    private final BufferedImage image;

    private MapTable(int width, int height) {
        image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }

    public static void main(String[] args) throws IOException {
        MapTable screen = new MapTable(256, 256);
        screen.window(176, 166);
        for (int i = 0; i < 3; i++) {
            screen.slot(7 + 18 * i, 47, 18, 18);
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                screen.slot(7 + 18 * column, 83 + 18 * row, 18, 18);
            }
        }
        for (int column = 0; column < 9; column++) {
            screen.slot(7 + 18 * column, 141, 18, 18);
        }
        // Behind the items that stand for the places.
        screen.slot(65, 13, 104, 36);
        screen.save("container/map_table.png");

        button("button", 0xFFE3D2A2, 0xFFF6EBC8, 0xFFB79B62);
        button("button_highlighted", 0xFFF3E4B4, 0xFFFFFBE6, 0xFFC9AC6C);
        button("button_disabled", 0xFF9A9284, 0xFFA9A193, 0xFF7E776B);

        // The outline of a folded map, as pale as the outlines the game has for its own slots.
        MapTable outline = new MapTable(16, 16);
        String[] rows = {
                "................", "................", "..###......###..", "..#..######..#..", "..#..........#..", "..#..#.......#..",
                "..#...#......#..", "..#....##....#..", "..#......#...#..", "..#.......#..#..", "..#..........#..", "..#..........#..",
                "..#..######..#..", "..###......###..", "................", "................"};
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (rows[y].charAt(x) == '#') {
                    outline.fill(x, y, 1, 1, SHADE);
                }
            }
        }
        outline.save("sprites/container/slot/map.png");
    }

    /** A strip of parchment. */
    private static void button(String name, int face, int light, int shade) throws IOException {
        MapTable button = new MapTable(102, 19);
        button.fill(0, 0, 102, 19, 0xFF3B2C18);
        button.fill(1, 1, 100, 17, face);
        button.fill(1, 1, 100, 1, light);
        button.fill(1, 1, 1, 17, light);
        button.fill(1, 17, 100, 1, shade);
        button.fill(100, 1, 1, 17, shade);
        button.save("sprites/container/map_table/" + name + ".png");
    }

    /** The grey window with round corners that all of the game's containers have. */
    private void window(int width, int height) {
        fill(2, 0, width - 5, 1, LINE);
        fill(0, 2, 1, height - 5, LINE);
        fill(3, height - 1, width - 5, 1, LINE);
        fill(width - 1, 3, 1, height - 5, LINE);
        fill(1, 1, width - 2, height - 2, FACE);
        fill(1, 1, width - 4, 2, LIGHT);
        fill(1, 1, 2, height - 4, LIGHT);
        fill(3, height - 3, width - 4, 2, SHADE);
        fill(width - 3, 3, 2, height - 4, SHADE);
        fill(3, 3, 1, 1, LIGHT);
        fill(width - 4, height - 4, 1, 1, SHADE);
        fill(1, 1, 1, 1, LINE);
        fill(width - 2, height - 2, 1, 1, LINE);
        // The two other corners are cut off.
        fill(width - 3, 1, 1, 1, LINE);
        fill(width - 2, 2, 1, 1, LINE);
        fill(width - 2, 1, 1, 1, 0);
        fill(1, height - 3, 1, 1, LINE);
        fill(2, height - 2, 1, 1, LINE);
        fill(1, height - 2, 1, 1, 0);
        fill(width - 3, 2, 1, 1, FACE);
        fill(2, height - 3, 1, 1, FACE);
    }

    /** A sunken field. */
    private void slot(int x, int y, int width, int height) {
        fill(x, y, width, height, SLOT);
        fill(x, y, width - 1, 1, SLOT_SHADE);
        fill(x, y, 1, height - 1, SLOT_SHADE);
        fill(x + 1, y + height - 1, width - 1, 1, LIGHT);
        fill(x + width - 1, y + 1, 1, height - 1, LIGHT);
    }

    private void fill(int left, int top, int width, int height, int colour) {
        for (int y = top; y < top + height; y++) {
            for (int x = left; x < left + width; x++) {
                image.setRGB(x, y, colour);
            }
        }
    }

    private void save(String path) throws IOException {
        File file = new File(TEXTURES + path);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
    }
}
