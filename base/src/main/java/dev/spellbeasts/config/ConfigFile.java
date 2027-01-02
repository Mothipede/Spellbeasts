package dev.spellbeasts.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.spellbeasts.Spellbeasts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Reads settings from a file in {@code config}. Missing or broken values fall back to safe defaults. */
public final class ConfigFile {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** A class with one public field for each setting. */
    public interface Settings {
        /** Brings what makes no sense back to what does. */
        void clamp();
    }

    /**
     * @param name     of the file, without {@code .json}
     * @param defaults what counts if there is no file or it can't be read
     */
    public static <T extends Settings> T load(String name, Class<T> type, T defaults) {
        Path file = FabricLoader.getInstance().getConfigDir().resolve(name + ".json");
        T settings = null;
        if (Files.exists(file)) {
            try {
                settings = GSON.fromJson(Files.readString(file), type);
            } catch (IOException | JsonParseException e) {
                // The broken file is left alone, so that the owner can repair it.
                Spellbeasts.LOGGER.error("Could not read {}, using the default settings", file, e);
                return defaults;
            }
        }
        if (settings == null) {
            settings = defaults;
        }
        settings.clamp();
        try {
            // Written back so that new settings show up in old files.
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(settings));
        } catch (IOException e) {
            Spellbeasts.LOGGER.warn("Could not write {}", file, e);
        }
        return settings;
    }

    private ConfigFile() {
    }
}
