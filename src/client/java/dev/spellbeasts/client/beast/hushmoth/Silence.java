package dev.spellbeasts.client.beast.hushmoth;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.hushmoth.Hushmoth;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import java.util.EnumSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The world falls silent while a Hushmoth is behind you, and the edge of the screen pales, so the fight can be played without
 * sound.
 *
 * <p>The quiet is only a factor on top of the player's volume settings. It is worked out again several times a second from what
 * is there, and is 1 whenever nothing is, so nothing has to be put back when the moth or the player is suddenly gone.
 */
public final class Silence {
    /** What falls silent. Creatures stay as loud as they are, and so do your own steps, which is what makes it eerie. */
    private static final Set<SoundSource> HUSHED = EnumSet.of(SoundSource.MUSIC, SoundSource.RECORDS, SoundSource.WEATHER,
            SoundSource.BLOCKS, SoundSource.AMBIENT);
    private static final float FULL = 0.15F;
    private static final double FULL_WITHIN = 3;
    private static final double STARTS_AT = 16;
    /** Cosine of the angle from the middle of the view past which a moth counts as behind you, 60 degrees. */
    private static final double BEHIND = 0.5;
    private static final int LOOK_EVERY = 5;
    private static final int SUBTITLE_EVERY = 40;
    private static final Identifier EDGE = Spellbeasts.id("textures/misc/silence.png");

    /** The factor on the volume right now, and the one it is moving towards. */
    private static float volume = 1;
    private static float wanted = 1;
    /** The moth that makes the silence, or null. */
    private static @Nullable Hushmoth moth;
    private static int ticks;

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
        ticks++;
        if (player == null || !player.isAlive() || player.isSpectator()) {
            moth = null;
            wanted = 1;
        } else if (ticks % LOOK_EVERY == 0) {
            listen(player);
        }
        // Outside a world there is nothing to fade in, only a menu that would start too quiet.
        float next = player == null ? 1 : Mth.approach(volume, wanted, wanted < volume ? 0.04F : 0.08F);
        if (next != volume) {
            volume = next;
            // The same thing the game does when a volume slider moves.
            client.getSoundManager().refreshCategoryVolume(SoundSource.MASTER);
        }
        if (moth != null && wanted < 0.8F && ticks % SUBTITLE_EVERY == 0) {
            client.getSoundManager().play(new SimpleSoundInstance(HushmothModule.SILENCE, SoundSource.HOSTILE, 1, 1,
                    SoundInstance.createUnseededRandom(), moth.getX(), moth.getY(), moth.getZ()));
        }
    }

    /** Finds the nearest moth behind the player. */
    private static void listen(LocalPlayer player) {
        moth = null;
        double nearest = STARTS_AT;
        for (Hushmoth other : player.level().getEntitiesOfClass(Hushmoth.class, player.getBoundingBox().inflate(STARTS_AT))) {
            double distance = other.distanceTo(player);
            boolean behind = other.position().subtract(player.position()).normalize().dot(player.getLookAngle()) < BEHIND;
            if (distance < nearest && behind && other.isAlive() && !other.isDust()) {
                nearest = distance;
                moth = other;
            }
        }
        wanted = moth == null ? 1 : (float) Mth.clampedMap(nearest, FULL_WITHIN, STARTS_AT, FULL, 1);
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        float strength = (1 - volume) / (1 - FULL) * 0.6F + heartbeat() * 0.4F;
        if (strength > 0.01F) {
            int width = graphics.guiWidth();
            int height = graphics.guiHeight();
            graphics.blit(GuiPipeline.TEXTURED, EDGE, 0, 0, 0, 0, width, height, width, height, ARGB.white(strength));
        }
    }

    /** 1 at each of the two heartbeats before the kiss, fading in between. The edge shows them to those who can't hear them. */
    private static float heartbeat() {
        Attack attack = moth == null ? null : moth.shownAttack();
        if (attack == null || !attack.name().equals("dust_kiss")) {
            return 0;
        }
        float tick = moth.actionAnimation.getTimeInMillis(moth.tickCount) / 50F;
        float sinceBeat = tick >= 12 ? tick - 12 : tick - 2;
        return sinceBeat < 0 ? 0 : Math.max(0, 1 - sinceBeat / 8);
    }

    private Silence() {
    }
}
