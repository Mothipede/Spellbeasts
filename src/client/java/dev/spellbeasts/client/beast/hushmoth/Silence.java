package dev.spellbeasts.client.beast.hushmoth;

import dev.spellbeasts.Spellbeasts;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * Lets the world fall silent and the edge of the screen pale when a creature wants that. The edge is there so that the fight
 * can be played without sound.
 *
 * <p>The quiet is only a factor on top of the player's volume settings. It is worked out again several times a second from what
 * is there, and is 1 whenever nothing is, so nothing has to be put back when the creature or the player is suddenly gone.
 */
public final class Silence {
    /** What falls silent. Creatures stay as loud as they are, and so do your own steps, which is what makes it eerie. */
    private static final Set<SoundSource> HUSHED = EnumSet.of(SoundSource.MUSIC, SoundSource.RECORDS, SoundSource.WEATHER,
            SoundSource.BLOCKS, SoundSource.AMBIENT);
    private static final int ASK_EVERY = 5;
    private static final Identifier EDGE = Spellbeasts.id("textures/misc/silence.png");

    private static final List<Source> SOURCES = new ArrayList<>();
    /** The factor on the volume right now, and the one it is moving towards. */
    private static float volume = 1;
    private static float wanted = 1;
    /** How pale the edge is, 0 to 1, in this tick and the one before. */
    private static float edge;
    private static float lastEdge;
    private static int ticks;

    /** Something that brings silence. Only asked while the player is alive and in the world; otherwise there is no silence. */
    public interface Source {
        /** The factor it wants on the volume now, 1 for none. Asked every 5 ticks; the change is faded. The lowest wins. */
        float volume(LocalPlayer player);

        /** How pale it wants the edge of the screen, 0 to 1. Asked every tick and shown as it is. The highest wins. */
        float edge(LocalPlayer player);
    }

    /** Adds a source for good. Call it once, when the game starts. */
    public static void add(Source source) {
        SOURCES.add(source);
    }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(Silence::tick);
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Spellbeasts.id("silence"), Silence::draw);
    }

    /** Called for every volume the game works out. */
    public static float hush(SoundSource source, float loud) {
        return HUSHED.contains(source) ? loud * volume : loud;
    }

    private static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        lastEdge = edge;
        edge = 0;
        if (player == null || !player.isAlive() || player.isSpectator()) {
            wanted = 1;
        } else {
            if (++ticks % ASK_EVERY == 0) {
                wanted = 1;
                for (Source source : SOURCES) {
                    wanted = Math.min(wanted, source.volume(player));
                }
            }
            for (Source source : SOURCES) {
                edge = Math.max(edge, source.edge(player));
            }
        }
        // Outside a world there is nothing to fade in, only a menu that would start too quiet.
        float next = player == null ? 1 : Mth.approach(volume, wanted, wanted < volume ? 0.04F : 0.08F);
        if (next != volume) {
            volume = next;
            // The same thing the game does when a volume slider moves.
            client.getSoundManager().refreshCategoryVolume(SoundSource.MASTER);
        }
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float strength = Mth.lerp(partialTick, lastEdge, edge);
        if (strength > 0.01F) {
            int width = graphics.guiWidth();
            int height = graphics.guiHeight();
            graphics.blit(GuiPipeline.TEXTURED, EDGE, 0, 0, 0, 0, width, height, width, height, ARGB.white(strength));
        }
    }

    private Silence() {
    }
}
