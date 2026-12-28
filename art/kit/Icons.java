package kit;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Turns the letter drawings of {@code art/items.icons} into item and block textures and one preview sheet. */
final class Icons {
    private static final int SIZE = 16;

    /** The rows of a drawing and the colours its letters had there. */
    private record Drawing(List<String> rows, Map<Character, Integer> pens) { }

    private Icons() { }

    /** Writes every drawing into the item or block folder and returns the preview. */
    static BufferedImage make(Path source, Path textures) throws IOException {
        Map<Character, Integer> pens = new HashMap<>();
        Map<String, Drawing> icons = new LinkedHashMap<>();
        List<BufferedImage> tiles = new ArrayList<>();
        List<String> captions = new ArrayList<>(), lines = Files.readAllLines(source);
        for (int i = 0; i < lines.size(); i++) {
            String[] w = lines.get(i).trim().split("\\s+");
            switch (w[0]) {
                case "pens" -> mix(pens, w, 1);
                case "icon", "block" -> {
                    Drawing drawing;
                    if (w.length > 2) {
                        Drawing other = icons.get(w[3]);
                        drawing = new Drawing(other.rows, mix(new HashMap<>(other.pens), w, 4));
                    } else {
                        drawing = new Drawing(lines.subList(i + 1, i + 1 + SIZE), Map.copyOf(pens));
                        i += SIZE;
                    }
                    icons.put(w[1], drawing);
                    Main.save(image(w[1], drawing), textures.resolve(w[0].equals("icon") ? "item" : "block").resolve(w[1] + ".png"));
                }
                case "show" -> {
                    BufferedImage stack = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
                    for (int k = 1; k < w.length; k++) {
                        String[] layer = w[k].split("\\*");
                        stack.getGraphics().drawImage(tint(image(layer[0], icons.get(layer[0])), layer.length > 1 ? Ramp.hex(layer[1]) : -1), 0, 0, null);
                    }
                    tiles.add(slot(stack));
                    captions.add(w[1].split("\\*")[0]);
                }
                case "", "#" -> { }
                default -> throw new IllegalArgumentException(source + " line " + (i + 1) + ": " + lines.get(i));
            }
        }
        return Render.grid(7, tiles, captions);
    }

    private static Map<Character, Integer> mix(Map<Character, Integer> pens, String[] words, int from) {
        for (int i = from; i < words.length; i += 2) pens.put(words[i].charAt(0), Ramp.hex(words[i + 1]));
        return pens;
    }

    private static BufferedImage image(String name, Drawing d) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < SIZE; y++) {
            String row = d.rows.get(y);
            if (row.length() != SIZE) throw new IllegalArgumentException(name + ": row " + y + " has " + row.length() + " letters");
            for (int x = 0; x < SIZE; x++) {
                if (row.charAt(x) == '.') continue;
                Integer colour = d.pens.get(row.charAt(x));
                if (colour == null) throw new IllegalArgumentException(name + ": no pen " + row.charAt(x));
                img.setRGB(x, y, colour);
            }
        }
        return img;
    }

    /** Multiplies each pixel with a colour, as the game does with a tinted layer. */
    private static BufferedImage tint(BufferedImage img, int colour) {
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
            int p = img.getRGB(x, y), out = p & 0xFF000000;
            for (int s = 0; s < 24; s += 8) out |= (p >> s & 255) * (colour >> s & 255) / 255 << s;
            img.setRGB(x, y, out);
        }
        return img;
    }

    /** The icon large on the grey of an inventory slot, and at the size of a player's hotbar on grass and on black. */
    private static BufferedImage slot(BufferedImage icon) {
        return Render.canvas(200, 170, g -> {
            g.setColor(new Color(0x8B8B8B));
            g.fillRect(0, 0, 200, 170);
            g.setColor(new Color(0x6B9A48));
            g.fillRect(150, 0, 50, 85);
            g.setColor(new Color(0x15151A));
            g.fillRect(150, 85, 50, 85);
            g.drawImage(icon, 11, 22, 128, 128, null);
            g.drawImage(icon, 159, 30, 32, 32, null);
            g.drawImage(icon, 159, 112, 32, 32, null);
        });
    }
}
