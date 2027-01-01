package dev.spellbeasts.test;

import dev.spellbeasts.client.SoundLayers;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.util.RandomSource;

/**
 * Writes down every sound the game plays while a clip is filmed, because the machine that films has no sound card. {@code
 * art/sounds/listen.py film} then puts the same files at the same moments under the pictures.
 */
public final class SoundLog {
    private final List<String> lines = new ArrayList<>();
    private final SoundEventListener listener;
    private final RandomSource random = RandomSource.create();
    /** The tick of the clip. */
    private volatile int now;

    public SoundLog(ClientGameTestContext context) {
        listener = context.computeOnClient(client -> {
            SoundEventListener writes = (sound, event, range, isLoaded) -> write(client.player, sound, range);
            client.getSoundManager().addListener(writes);
            return writes;
        });
    }

    public void tick(int now) {
        this.now = now;
    }

    private void write(LocalPlayer ears, SoundInstance sound, float range) {
        if (ears == null || sound.isLooping()) {
            return;
        }
        Sound file = sound.getSound();
        lines.add(String.format(Locale.ROOT, "%d %s %s %.3f %.3f %.3f %.3f %.1f %.2f %.2f %.2f %.2f %.2f %.2f %.1f",
                now, sound instanceof SoundLayers.Part ? "layer" : sound.getIdentifier(), file.getLocation(), sound.getPitch(), sound.getVolume(),
                sound.getPitch() / file.getPitch().sample(random), sound.getVolume() / file.getVolume().sample(random), range, sound.getX(), sound.getY(), sound.getZ(), ears.getX(), ears.getEyeY(), ears.getZ(), ears.getYRot()));
    }

    /** Stops and leaves the list next to the pictures. */
    public void save(ClientGameTestContext context, String name) {
        context.runOnClient(client -> client.getSoundManager().removeListener(listener));
        try {
            Path folder = Path.of(System.getProperty("spellbeasts.pictures", "."));
            Files.createDirectories(folder);
            Files.write(folder.resolve(name + ".sounds"), lines);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
