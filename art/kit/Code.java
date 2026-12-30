package kit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Writes the game's Java for every model. The build runs this by itself, so that code is never kept in the repository: {@code Code <models> <output>}. */
public final class Code {
    private Code() { }

    public static void main(String[] args) throws IOException {
        List<Path> models;
        try (var files = Files.list(Path.of(args[0]))) {
            models = files.filter(f -> f.toString().endsWith(".model")).sorted().toList();
        }
        for (Path file : models) {
            Model m = Model.load(file);
            Path java = Path.of(args[1]).resolve(m.pkg.replace('.', '/'));
            Files.createDirectories(java);
            if (!m.borrowed) Files.writeString(java.resolve(m.className + "Shape.java"), JavaGen.shape(m));
            Files.writeString(java.resolve(m.className + "Animations.java"), JavaGen.animations(m));
        }
    }
}
