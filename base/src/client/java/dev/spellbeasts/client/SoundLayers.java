package dev.spellbeasts.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.spellbeasts.Spellbeasts;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Lets one sound of ours be made of several. The game plays a single file for each event, but a heavy blow is a body, the
 * ground under it and what falls down afterwards. In {@code sounds.json} an event can have {@code "layers"} next to its
 * {@code "sounds"}; the game itself skips what it doesn't know. See docs/SOUND.md.
 */
public final class SoundLayers {
    /** Stands for the block below the place where the sound is: a slam sounds of sand in the desert and of stone in a cave. */
    private static final String GROUND = "ground";
    /** Every layer is up to this much higher or lower each time, so that no two blows are the same. */
    private static final float VARIES = 0.05F;

    /** @param sound a sound of the game, or null for the ground; @param after ticks */
    private record Layer(@Nullable Identifier sound, float volume, float pitch, int after) {}

    /** A layer that has yet to come. */
    private static final class Waiting {
        private final SoundInstance sound;
        private int ticks;

        private Waiting(SoundInstance sound, int ticks) {
            this.sound = sound;
            this.ticks = ticks;
        }
    }

    private static Map<Identifier, List<Layer>> layers = Map.of();
    private static final List<Waiting> WAITING = new ArrayList<>();

    static void register() {
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Spellbeasts.id("sound_layers"),
                (ResourceManagerReloadListener) SoundLayers::load);
        ClientLifecycleEvents.CLIENT_STARTED.register(client ->
                client.getSoundManager().addListener((sound, event, range, isLoaded) -> {
                    // A layer has none of its own, or a resource pack could make it go on for ever.
                    if (!(sound instanceof Part)) {
                        play(client, sound);
                    }
                }));
        ClientTickEvents.END_CLIENT_TICK.register(SoundLayers::tick);
    }

    private static void load(ResourceManager resources) {
        Map<Identifier, List<Layer>> found = new HashMap<>();
        // Both mods have such a file, and a resource pack may have one as well.
        for (Resource resource : resources.getResourceStack(Spellbeasts.id("sounds.json"))) {
            try (Reader reader = resource.openAsReader()) {
                for (Map.Entry<String, JsonElement> event : GsonHelper.parse(reader).entrySet()) {
                    JsonArray list = GsonHelper.getAsJsonArray(event.getValue().getAsJsonObject(), "layers", new JsonArray());
                    found.put(Spellbeasts.id(event.getKey()), list.asList().stream().map(layer -> read(layer.getAsJsonObject())).toList());
                }
            } catch (IOException | RuntimeException e) {
                Spellbeasts.LOGGER.warn("Can't read the layers of the sounds in {}", resource.sourcePackId(), e);
            }
        }
        layers = found;
    }

    private static Layer read(JsonObject json) {
        String name = GsonHelper.getAsString(json, "name");
        return new Layer(name.equals(GROUND) ? null : Identifier.parse(name), GsonHelper.getAsFloat(json, "volume", 1),
                GsonHelper.getAsFloat(json, "pitch", 1), GsonHelper.getAsInt(json, "after", 0));
    }

    private static void play(Minecraft client, SoundInstance main) {
        for (Layer layer : layers.getOrDefault(main.getIdentifier(), List.of())) {
            Identifier name = layer.sound != null ? layer.sound : ground(client, main);
            if (name == null) {
                continue;
            }
            Part part = new Part(name, main, layer);
            if (layer.after > 0) {
                WAITING.add(new Waiting(part, layer.after));
            } else {
                client.getSoundManager().play(part);
            }
        }
    }

    private static @Nullable Identifier ground(Minecraft client, SoundInstance main) {
        if (client.level == null) {
            return null;
        }
        BlockPos at = BlockPos.containing(main.getX(), main.getY() + 0.2, main.getZ());
        for (int down = 0; down < 4; down++) {
            BlockState state = client.level.getBlockState(at.below(down));
            if (!state.getCollisionShape(client.level, at.below(down)).isEmpty()) {
                return state.getSounds(client.level).breakSound().map(sound -> sound.value().location()).orElse(null);
            }
        }
        return null;
    }

    private static void tick(Minecraft client) {
        if (client.level == null) {
            WAITING.clear();
        } else if (!client.isPaused()) {
            for (Iterator<Waiting> all = WAITING.iterator(); all.hasNext(); ) {
                Waiting next = all.next();
                if (--next.ticks <= 0) {
                    all.remove();
                    client.getSoundManager().play(next.sound);
                }
            }
        }
    }

    /** One layer. It is heard as far as the sound it belongs to, and has no subtitle of its own. */
    public static final class Part extends AbstractSoundInstance {
        private final int range;

        private Part(Identifier name, SoundInstance main, Layer layer) {
            super(name, main.getSource() == null ? SoundSource.HOSTILE : main.getSource(), RandomSource.create());
            // What the code asked for, without what the file says about its own first part.
            Sound first = main.getSound();
            range = first.getAttenuationDistance();
            volume = main.getVolume() / first.getVolume().sample(random) * layer.volume;
            pitch = main.getPitch() / first.getPitch().sample(random) * layer.pitch * Mth.randomBetween(random, 1 - VARIES, 1 + VARIES);
            x = main.getX();
            y = main.getY();
            z = main.getZ();
            relative = main.isRelative();
            attenuation = main.getAttenuation();
        }

        @Override
        public boolean resolveAndSelectSound(SoundManager sounds) {
            if (!super.resolveAndSelectSound(sounds)) {
                return false;
            }
            soundEvent = new WeighedSoundEvents(null);
            sound = new Sound(sound.getLocation(), sound.getVolume(), sound.getPitch(), 1, Sound.Type.FILE, sound.shouldStream(), false, range);
            return true;
        }
    }

    private SoundLayers() {
    }
}
