package dev.spellbeasts.test;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** Screenshots with labels, saved side by side as one picture: {@code build/pictures/<name>.png}. */
public final class Sheet {
    private static final int COLUMNS = 4;
    private static final int LABEL = 18;

    private final ClientGameTestContext context;
    private final String name;
    private final int width;
    private final int height;
    private final List<String> labels = new ArrayList<>();
    private final List<BufferedImage> images = new ArrayList<>();

    public Sheet(ClientGameTestContext context, String name, int width, int height) {
        this.context = context;
        this.name = name;
        this.width = width;
        this.height = height;
    }

    /** Adds what is on the screen right now. */
    public void shoot(String label) {
        Path file = context.takeScreenshot(TestScreenshotOptions.of(name + "_" + images.size()).withSize(width, height));
        try {
            images.add(ImageIO.read(file.toFile()));
            labels.add(label);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void save() {
        int rows = (images.size() + COLUMNS - 1) / COLUMNS;
        BufferedImage sheet = new BufferedImage(COLUMNS * width, rows * (height + LABEL), BufferedImage.TYPE_INT_RGB);
        Graphics2D pen = sheet.createGraphics();
        pen.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        pen.setColor(Color.WHITE);
        for (int i = 0; i < images.size(); i++) {
            int x = i % COLUMNS * width;
            int y = i / COLUMNS * (height + LABEL);
            pen.drawString(labels.get(i), x + 6, y + 14);
            pen.drawImage(images.get(i), x, y + LABEL, null);
        }
        pen.dispose();
        try {
            Path folder = Files.createDirectories(Path.of(System.getProperty("spellbeasts.pictures")));
            ImageIO.write(sheet, "png", folder.resolve(name + ".png").toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
