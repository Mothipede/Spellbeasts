package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

/**
 * Loads every sound file of the mod with the game's own decoder, because an encoder of our own made them (art/voices). Nobody
 * hears a test, so it also measures what would be heard at once: nothing clips, and nothing clicks at its start or end.
 * {@code gradlew runClientGameTest -Pbeast=sounds} runs only this.
 */
public final class SoundFilesTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (only.isEmpty() || only.equals("sounds")) {
            context.runOnClient(SoundFilesTest::checkAll);
        }
    }

    private static void checkAll(Minecraft client) {
        Map<Identifier, Resource> files = Sound.SOUND_LISTER.listMatchingResources(client.getResourceManager());
        files.keySet().removeIf(file -> !file.getNamespace().equals(Spellbeasts.MOD_ID));
        List<String> wrong = new ArrayList<>();
        files.forEach((file, resource) -> {
            try (InputStream in = new BufferedInputStream(resource.open()); JOrbisAudioStream sound = new JOrbisAudioStream(in)) {
                FloatArrayList samples = new FloatArrayList();
                while (sound.readChunk(samples::add)) {
                    // Every round adds the next piece.
                }
                String problem = problem(samples.toFloatArray(), sound.getFormat().getChannels(), sound.getFormat().getSampleRate());
                if (!problem.isEmpty()) {
                    wrong.add(file.getPath() + ": " + problem);
                }
            } catch (IOException | RuntimeException e) {
                wrong.add(file.getPath() + ": " + e);
            }
        });
        if (files.size() < 200 || !wrong.isEmpty()) {
            throw new AssertionError(files.size() + " sound files, wrong: " + wrong);
        }
        Spellbeasts.LOGGER.info("The game decoded all {} sound files", files.size());
    }

    private static String problem(float[] samples, int channels, float rate) {
        if (channels != 1) {
            return "not mono, so it would sound the same from everywhere";
        }
        if (samples.length < rate * 0.1 || samples.length > rate * 6) {
            return samples.length / rate + " seconds";
        }
        float peak = 0;
        for (float sample : samples) {
            peak = Math.max(peak, Math.abs(sample));
        }
        if (peak < 0.1 || peak > 0.99) {
            return "peak " + peak;
        }
        float edge = Math.max(Math.abs(samples[0]), Math.abs(samples[samples.length - 1]));
        return edge > 0.02 ? "clicks, " + edge : "";
    }
}
